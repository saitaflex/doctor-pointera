package com.doctorpointera.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentRequest(
        @NotNull @Positive Long doctorId,
        @NotNull @FutureOrPresent LocalDate date,
        @NotNull LocalTime startTime,
        @Size(max = 500) String reasonForVisit
) {
}
