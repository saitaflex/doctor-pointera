package com.doctorpointera.config;

import com.doctorpointera.model.*;
import com.doctorpointera.repository.DoctorAvailabilityRepository;
import com.doctorpointera.repository.DoctorProfileRepository;
import com.doctorpointera.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;

/** Sample data, ONLY loaded with the "demo" profile (never in production). */
@Slf4j
@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {
    public static final String DEMO_PASSWORD = "Demo1234";

    private final UserRepository users;
    private final DoctorProfileRepository profiles;
    private final DoctorAvailabilityRepository availability;
    private final PasswordEncoder encoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) return;
        String hash = encoder.encode(DEMO_PASSWORD);

        users.save(User.builder().email("patient@demo.tn").passwordHash(hash)
                .fullName("Amira Ben Salah").phone("+216 20 000 000").role(Role.PATIENT).build());

        doctor(hash, "dr.trabelsi@demo.tn", "Sami Trabelsi", "Cardiology", "12 Avenue Habib Bourguiba", "Tunis",
                "80.00", 30, "Cardiologist with 15 years of experience in preventive cardiology.");
        doctor(hash, "dr.gharbi@demo.tn", "Leila Gharbi", "Dermatology", "5 Rue de Marseille", "Tunis",
                "60.00", 20, "Skin, hair and nail care for adults and children.");
        doctor(hash, "dr.mansour@demo.tn", "Karim Mansour", "Pediatrics", "Route de la Corniche", "Sousse",
                "50.00", 30, "Paediatrician, newborn follow-up and vaccinations.");

        log.info("Demo data loaded. Log in with patient@demo.tn or dr.trabelsi@demo.tn / {}", DEMO_PASSWORD);
    }

    private void doctor(String hash, String email, String name, String spec, String address, String city,
                        String fee, int slot, String bio) {
        User u = users.save(User.builder().email(email).passwordHash(hash).fullName(name).role(Role.DOCTOR).build());
        DoctorProfile p = profiles.save(DoctorProfile.builder().user(u).specialization(spec).clinicAddress(address)
                .city(city).consultationFee(new BigDecimal(fee)).slotDurationMinutes(slot).bio(bio).build());
        for (DayOfWeek d : new DayOfWeek[]{DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY}) {
            availability.save(DoctorAvailability.builder().doctor(p).dayOfWeek(d)
                    .startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(12, 0)).build());
            if (d != DayOfWeek.SATURDAY) {
                availability.save(DoctorAvailability.builder().doctor(p).dayOfWeek(d)
                        .startTime(LocalTime.of(14, 0)).endTime(LocalTime.of(17, 0)).build());
            }
        }
    }
}
