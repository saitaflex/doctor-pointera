package com.doctorpointera.dto;

import com.doctorpointera.model.DoctorProfile;

import java.math.BigDecimal;

/** Public doctor card. Deliberately excludes the doctor's e-mail and account data. */
public record DoctorResponse(Long id, String fullName, String specialization, String clinicAddress,
                             String city, BigDecimal consultationFee, String bio, Integer slotDurationMinutes) {
    public static DoctorResponse from(DoctorProfile d) {
        return new DoctorResponse(d.getId(), d.getUser().getFullName(), d.getSpecialization(), d.getClinicAddress(),
                d.getCity(), d.getConsultationFee(), d.getBio(), d.getSlotDurationMinutes());
    }
}
