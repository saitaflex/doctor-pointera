package com.doctorpointera.dto;

import com.doctorpointera.model.Appointment;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Flat appointment view. Only the two parties of an appointment can ever receive it,
 * so it contains the contact data they need from each other and nothing else.
 */
public record AppointmentResponse(Long id, LocalDate appointmentDate, LocalTime startTime, LocalTime endTime,
                                  String status, String reasonForVisit, String doctorNotes,
                                  Long doctorId, String doctorName, String doctorSpecialization,
                                  String clinicAddress, String city,
                                  Long patientId, String patientName, String patientEmail, String patientPhone) {
    public static AppointmentResponse from(Appointment a) {
        var d = a.getDoctor();
        var p = a.getPatient();
        return new AppointmentResponse(a.getId(), a.getAppointmentDate(), a.getStartTime(), a.getEndTime(),
                a.getStatus().name(), a.getReasonForVisit(), a.getDoctorNotes(),
                d.getId(), d.getUser().getFullName(), d.getSpecialization(), d.getClinicAddress(), d.getCity(),
                p.getId(), p.getFullName(), p.getEmail(), p.getPhone());
    }
}
