package com.doctorpointera.dto;

import com.doctorpointera.model.DoctorAvailability;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Input AND output shape for weekly availability. No id / doctor field => no mass assignment. */
public record AvailabilityDto(@NotNull DayOfWeek dayOfWeek, @NotNull LocalTime startTime, @NotNull LocalTime endTime) {
    public static AvailabilityDto from(DoctorAvailability a) {
        return new AvailabilityDto(a.getDayOfWeek(), a.getStartTime(), a.getEndTime());
    }
}
