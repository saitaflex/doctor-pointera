package com.doctorpointera.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * What the assistant understood and the real, currently free slots it found.
 * Every doctor, date and time in here comes from the database, never from the model.
 */
public record AssistantResponse(String reply,
                                String language,
                                boolean urgent,
                                Understood understood,
                                List<Proposal> proposals,
                                boolean needsMoreInfo) {

    public record Understood(String specialty, String doctorName, String city, LocalDate dateFrom, LocalDate dateTo,
                             String timeOfDay, LocalTime exactTime, String reason) {
    }

    public record Proposal(DoctorResponse doctor, LocalDate date, LocalTime startTime, LocalTime endTime,
                           String reasonForVisit) {
    }
}
