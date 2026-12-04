package com.doctorpointera;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiSecurityIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    // ------------------------------------------------------------------ helpers

    record Session(Cookie cookie, long userId) {}

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.tn";
    }

    private Session register(String role) throws Exception {
        String email = uniqueEmail(role.toLowerCase());
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"Secret123","fullName":"Test %s","role":"%s"}
                                """.formatted(email, role, role)))
                .andExpect(status().isCreated())
                .andReturn();
        Cookie c = r.getResponse().getCookie("dp_token");
        assertThat(c).isNotNull();
        return new Session(c, json.readTree(r.getResponse().getContentAsString()).get("id").asLong());
    }

    /** Authenticated, state-changing request (cookie + anti-CSRF header). */
    private MockHttpServletRequestBuilder as(Session s, MockHttpServletRequestBuilder b) {
        return b.cookie(s.cookie()).header("X-Requested-With", "XMLHttpRequest").contentType(MediaType.APPLICATION_JSON);
    }

    private long doctorWithSchedule(Session doctor) throws Exception {
        MvcResult r = mvc.perform(as(doctor, put("/api/doctors/me/profile")).content("""
                        {"specialization":"Cardiology","clinicAddress":"1 Rue Test","city":"Tunis",
                         "consultationFee":70,"bio":"bio","slotDurationMinutes":30}
                        """))
                .andExpect(status().isOk()).andReturn();
        StringBuilder days = new StringBuilder("[");
        for (String d : new String[]{"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"}) {
            if (days.length() > 1) days.append(',');
            days.append("{\"dayOfWeek\":\"%s\",\"startTime\":\"09:00\",\"endTime\":\"12:00\"}".formatted(d));
        }
        mvc.perform(as(doctor, put("/api/doctors/me/availability")).content(days.append(']').toString()))
                .andExpect(status().isOk());
        return json.readTree(r.getResponse().getContentAsString()).get("id").asLong();
    }

    private String bookJson(long doctorId, LocalDate date, String time) {
        return """
                {"doctorId":%d,"date":"%s","startTime":"%s","reasonForVisit":"checkup"}
                """.formatted(doctorId, date, time);
    }

    // ------------------------------------------------------------------ authentication

    @Test
    void cannotSelfRegisterAsAdminOrUnknownRole() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"%s","password":"Secret123","fullName":"Evil","role":"ADMIN"}
                        """.formatted(uniqueEmail("admin"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void weakPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"%s","password":"123456","fullName":"Weak","role":"PATIENT"}
                        """.formatted(uniqueEmail("weak"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void duplicateEmailIsConflictAndCaseInsensitive() throws Exception {
        String email = uniqueEmail("dup");
        String body = "{\"email\":\"%s\",\"password\":\"Secret123\",\"fullName\":\"A B\",\"role\":\"PATIENT\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body.formatted(email)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(email.toUpperCase())))
                .andExpect(status().isConflict());
    }

    @Test
    void tokenIsHttpOnlyCookieAndNeverInBody() throws Exception {
        String email = uniqueEmail("cookie");
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"%s","password":"Secret123","fullName":"Cookie Test","role":"PATIENT"}
                        """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();
        String setCookie = r.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).contains("HttpOnly").contains("SameSite=Strict").contains("Path=/api");
    }

    @Test
    void loginWithWrongPasswordIs401AndIsRateLimited() throws Exception {
        Session s = register("PATIENT");
        String email = json.readTree(mvc.perform(get("/api/auth/me").cookie(s.cookie()))
                .andReturn().getResponse().getContentAsString()).get("email").asText();
        String bad = "{\"email\":\"%s\",\"password\":\"WrongPass1\"}".formatted(email);
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }
        // even the right password is refused while locked
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"Secret123\"}".formatted(email)))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void loginWorksWithCorrectPassword() throws Exception {
        String email = uniqueEmail("login");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"%s","password":"Secret123","fullName":"Login Test","role":"PATIENT"}
                """.formatted(email))).andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"Secret123\"}".formatted(email)))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly("dp_token", true))
                .andExpect(jsonPath("$.role").value("PATIENT"));
    }

    @Test
    void forgedOrGarbageTokenIs401NotServerError() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").cookie(new Cookie("dp_token", "eyJhbGciOiJub25lIn0.eyJzdWIiOiIxIn0.")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cookieAuthenticatedWriteWithoutCsrfHeaderIsRefused() throws Exception {
        Session doctor = register("DOCTOR");
        mvc.perform(put("/api/doctors/me/profile").cookie(doctor.cookie()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"specialization":"X","clinicAddress":"Y","city":"Z","consultationFee":1,"slotDurationMinutes":30}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutClearsCookie() throws Exception {
        mvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("dp_token", 0));
    }

    // ------------------------------------------------------------------ data exposure & authorization

    @Test
    void publicDoctorListNeverLeaksAccountData() throws Exception {
        Session doctor = register("DOCTOR");
        doctorWithSchedule(doctor);
        String body = mvc.perform(get("/api/doctors")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("passwordHash").doesNotContain("$2a$").doesNotContain("@test.tn");
    }

    @Test
    void patientCannotUseDoctorEndpoints() throws Exception {
        Session patient = register("PATIENT");
        mvc.perform(get("/api/doctors/me/profile").cookie(patient.cookie())).andExpect(status().isForbidden());
        mvc.perform(get("/api/appointments/doctor").cookie(patient.cookie())).andExpect(status().isForbidden());
        mvc.perform(as(patient, put("/api/doctors/me/availability")).content("[]")).andExpect(status().isForbidden());
    }

    @Test
    void doctorCannotBook() throws Exception {
        Session d1 = register("DOCTOR");
        long id = doctorWithSchedule(d1);
        Session d2 = register("DOCTOR");
        mvc.perform(as(d2, post("/api/appointments")).content(bookJson(id, LocalDate.now().plusDays(1), "09:00")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousCannotBookOrListAppointments() throws Exception {
        mvc.perform(get("/api/appointments/my")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/appointments").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void availabilityRejectsUnknownFieldsAndOverlaps() throws Exception {
        Session doctor = register("DOCTOR");
        doctorWithSchedule(doctor);
        // mass-assignment attempt (id / doctor fields) => 400
        mvc.perform(as(doctor, put("/api/doctors/me/availability")).content("""
                        [{"id":1,"dayOfWeek":"MONDAY","startTime":"09:00","endTime":"10:00"}]
                        """))
                .andExpect(status().isBadRequest());
        mvc.perform(as(doctor, put("/api/doctors/me/availability")).content("""
                        [{"dayOfWeek":"MONDAY","startTime":"09:00","endTime":"11:00"},
                         {"dayOfWeek":"MONDAY","startTime":"10:00","endTime":"12:00"}]
                        """))
                .andExpect(status().isBadRequest());
        mvc.perform(as(doctor, put("/api/doctors/me/availability")).content("""
                        [{"dayOfWeek":"MONDAY","startTime":"12:00","endTime":"09:00"}]
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void badDateParameterIs400() throws Exception {
        mvc.perform(get("/api/doctors/1/slots").param("date", "not-a-date")).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ booking workflow

    @Test
    void fullBookingWorkflowAndOwnershipChecks() throws Exception {
        Session doctor = register("DOCTOR");
        long doctorId = doctorWithSchedule(doctor);
        Session patient = register("PATIENT");
        Session stranger = register("PATIENT");
        LocalDate day = LocalDate.now().plusDays(1);

        // slots are served publicly
        String slots = mvc.perform(get("/api/doctors/{id}/slots", doctorId).param("date", day.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(slots)).hasSize(6);

        // misaligned time (not a real slot) is refused
        mvc.perform(as(patient, post("/api/appointments")).content(bookJson(doctorId, day, "09:10")))
                .andExpect(status().isConflict());

        MvcResult booked = mvc.perform(as(patient, post("/api/appointments")).content(bookJson(doctorId, day, "09:00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.endTime").value("09:30:00"))
                .andReturn();
        long apptId = json.readTree(booked.getResponse().getContentAsString()).get("id").asLong();

        // double booking of the same slot is refused, and the slot disappears
        mvc.perform(as(stranger, post("/api/appointments")).content(bookJson(doctorId, day, "09:00")))
                .andExpect(status().isConflict());
        JsonNode after = json.readTree(mvc.perform(get("/api/doctors/{id}/slots", doctorId).param("date", day.toString()))
                .andReturn().getResponse().getContentAsString());
        assertThat(after).hasSize(5);

        // IDOR: another patient cannot see or touch it
        mvc.perform(as(stranger, put("/api/appointments/{id}/status", apptId)).content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isNotFound());
        // patient cannot confirm their own appointment
        mvc.perform(as(patient, put("/api/appointments/{id}/status", apptId)).content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isForbidden());
        // another doctor cannot manage it
        Session otherDoctor = register("DOCTOR");
        doctorWithSchedule(otherDoctor);
        mvc.perform(as(otherDoctor, put("/api/appointments/{id}/status", apptId)).content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isNotFound());

        // the right doctor confirms; it cannot be completed before it starts
        mvc.perform(as(doctor, put("/api/appointments/{id}/status", apptId)).content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(as(doctor, put("/api/appointments/{id}/status", apptId)).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isBadRequest());

        // doctor sees it in schedule (with patient contact), patient sees it in their list
        mvc.perform(get("/api/appointments/doctor").param("date", day.toString()).cookie(doctor.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].patientName").exists());
        mvc.perform(get("/api/appointments/my").cookie(patient.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].doctorName").exists());
        mvc.perform(get("/api/appointments/my").cookie(stranger.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        // patient cancels; cancelled cannot be re-opened; slot is free again
        mvc.perform(as(patient, put("/api/appointments/{id}/status", apptId)).content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk());
        mvc.perform(as(doctor, put("/api/appointments/{id}/status", apptId)).content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(as(stranger, post("/api/appointments")).content(bookJson(doctorId, day, "09:00")))
                .andExpect(status().isCreated());
    }

    @Test
    void cannotBookInThePastOrTooFarAhead() throws Exception {
        Session doctor = register("DOCTOR");
        long doctorId = doctorWithSchedule(doctor);
        Session patient = register("PATIENT");
        mvc.perform(as(patient, post("/api/appointments")).content(bookJson(doctorId, LocalDate.now().minusDays(1), "09:00")))
                .andExpect(status().isBadRequest());
        mvc.perform(as(patient, post("/api/appointments")).content(bookJson(doctorId, LocalDate.now().plusDays(200), "09:00")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patientCannotDoubleBookThemselvesAtSameTime() throws Exception {
        long d1 = doctorWithSchedule(register("DOCTOR"));
        long d2 = doctorWithSchedule(register("DOCTOR"));
        Session patient = register("PATIENT");
        LocalDate day = LocalDate.now().plusDays(2);
        mvc.perform(as(patient, post("/api/appointments")).content(bookJson(d1, day, "10:00")))
                .andExpect(status().isCreated());
        mvc.perform(as(patient, post("/api/appointments")).content(bookJson(d2, day, "10:00")))
                .andExpect(status().isConflict());
    }

    @Test
    void securityHeadersArePresent() throws Exception {
        mvc.perform(get("/api/doctors"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().exists("Content-Security-Policy"));
    }
}
