package com.doctorpointera.service;

import com.doctorpointera.dto.AppointmentRequest;
import com.doctorpointera.dto.AppointmentResponse;
import com.doctorpointera.exception.ApiException;
import com.doctorpointera.model.*;
import com.doctorpointera.repository.AppointmentRepository;
import com.doctorpointera.repository.DoctorAvailabilityRepository;
import com.doctorpointera.repository.DoctorProfileRepository;
import com.doctorpointera.repository.UserRepository;
import com.doctorpointera.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AppointmentService {
    /** How far ahead a patient can book. */
    public static final int MAX_DAYS_AHEAD = 90;
    private static final Set<AppointmentStatus> ACTIVE = EnumSet.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED);

    private final AppointmentRepository appointments;
    private final DoctorProfileRepository profiles;
    private final DoctorAvailabilityRepository availability;
    private final UserRepository users;
    private final DoctorService doctorService;
    private final Clock clock;

    /** Free slots of a doctor on a date, as "HH:mm" strings. Past times and booked slots are excluded. */
    @Transactional(readOnly = true)
    public List<LocalTime> availableSlots(Long doctorId, LocalDate date) {
        DoctorProfile doctor = profiles.findById(doctorId).orElseThrow(() -> ApiException.notFound("Doctor not found"));
        return computeSlots(doctor, date);
    }

    @Transactional
    public AppointmentResponse book(AuthUser actor, AppointmentRequest req) {
        if (actor.role() != Role.PATIENT) {
            throw ApiException.forbidden("Only patients can book appointments");
        }
        LocalDate today = LocalDate.now(clock);
        if (req.date().isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw ApiException.badRequest("Appointments can be booked at most " + MAX_DAYS_AHEAD + " days ahead");
        }
        // Lock the doctor row: concurrent bookings for the same doctor are serialised => no double booking.
        DoctorProfile doctor = profiles.findByIdForUpdate(req.doctorId())
                .orElseThrow(() -> ApiException.notFound("Doctor not found"));
        if (doctor.getUser().getId().equals(actor.id())) {
            throw ApiException.badRequest("You cannot book an appointment with yourself");
        }

        LocalTime start = req.startTime().withSecond(0).withNano(0);
        if (!computeSlots(doctor, req.date()).contains(start)) {
            throw ApiException.conflict("This time slot is no longer available");
        }
        LocalTime end = start.plusMinutes(doctor.getSlotDurationMinutes());
        if (appointments.patientHasOverlap(actor.id(), req.date(), start, end, ACTIVE)) {
            throw ApiException.conflict("You already have an appointment at this time");
        }

        User patient = users.getReferenceById(actor.id());
        Appointment saved = appointments.save(Appointment.builder()
                .patient(patient)
                .doctor(doctor)
                .appointmentDate(req.date())
                .startTime(start)
                .endTime(end)
                .status(AppointmentStatus.PENDING)
                .reasonForVisit(req.reasonForVisit() == null || req.reasonForVisit().isBlank()
                        ? null : req.reasonForVisit().trim())
                .build());
        return appointments.findDetailedById(saved.getId()).map(AppointmentResponse::from).orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> mine(AuthUser actor) {
        if (actor.role() == Role.DOCTOR) {
            DoctorProfile p = doctorService.requireProfileOf(actor.id());
            return appointments.findForDoctor(p.getId()).stream().map(AppointmentResponse::from).toList();
        }
        return appointments.findForPatient(actor.id()).stream().map(AppointmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> forDoctor(AuthUser actor, LocalDate date) {
        DoctorProfile p = doctorService.requireProfileOf(actor.id());
        var list = date == null ? appointments.findForDoctor(p.getId()) : appointments.findForDoctorOnDate(p.getId(), date);
        return list.stream().map(AppointmentResponse::from).toList();
    }

    /**
     * Status workflow with ownership checks (prevents IDOR):
     * a patient may only CANCEL their own appointment; a doctor may confirm/complete/cancel only appointments
     * booked with them. Only the doctor may write notes.
     */
    @Transactional
    public AppointmentResponse updateStatus(AuthUser actor, Long appointmentId, AppointmentStatus next, String notes) {
        Appointment a = appointments.findDetailedById(appointmentId)
                .orElseThrow(() -> ApiException.notFound("Appointment not found"));

        boolean isPatient = actor.role() == Role.PATIENT && a.getPatient().getId().equals(actor.id());
        boolean isDoctor = actor.role() == Role.DOCTOR && a.getDoctor().getUser().getId().equals(actor.id());
        if (!isPatient && !isDoctor) {
            // Same answer as "does not exist": do not reveal other people's appointment ids.
            throw ApiException.notFound("Appointment not found");
        }
        if (isPatient && next != AppointmentStatus.CANCELLED) {
            throw ApiException.forbidden("Patients can only cancel appointments");
        }
        if (!a.getStatus().canMoveTo(next)) {
            throw ApiException.badRequest("Cannot change status from " + a.getStatus() + " to " + next);
        }
        if (next == AppointmentStatus.COMPLETED) {
            LocalDateTime startsAt = LocalDateTime.of(a.getAppointmentDate(), a.getStartTime());
            if (startsAt.isAfter(LocalDateTime.now(clock))) {
                throw ApiException.badRequest("An appointment cannot be completed before it starts");
            }
        }
        a.setStatus(next);
        if (isDoctor && notes != null && !notes.isBlank()) {
            a.setDoctorNotes(notes.trim());
        }
        return AppointmentResponse.from(appointments.saveAndFlush(a));
    }

    private List<LocalTime> computeSlots(DoctorProfile doctor, LocalDate date) {
        LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today) || date.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            return List.of();
        }
        LocalTime now = LocalTime.now(clock);
        int duration = doctor.getSlotDurationMinutes();

        List<Appointment> taken = appointments.findForDoctorOnDate(doctor.getId(), date).stream()
                .filter(a -> a.getStatus().isActive()).toList();

        List<LocalTime> slots = new ArrayList<>();
        for (DoctorAvailability w : availability.findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(doctor.getId(), date.getDayOfWeek())) {
            LocalTime s = w.getStartTime();
            // "!s.plusMinutes(d).isBefore(s)" guards against wrapping past midnight.
            while (!s.plusMinutes(duration).isAfter(w.getEndTime()) && !s.plusMinutes(duration).isBefore(s)) {
                LocalTime slotStart = s;
                LocalTime slotEnd = s.plusMinutes(duration);
                boolean past = date.isEqual(today) && !slotStart.isAfter(now);
                boolean overlaps = taken.stream().anyMatch(a ->
                        slotStart.isBefore(a.getEndTime()) && slotEnd.isAfter(a.getStartTime()));
                if (!past && !overlaps) {
                    slots.add(slotStart);
                }
                if (slotEnd.equals(LocalTime.MIDNIGHT)) break;
                s = slotEnd;
            }
        }
        return slots;
    }
}
