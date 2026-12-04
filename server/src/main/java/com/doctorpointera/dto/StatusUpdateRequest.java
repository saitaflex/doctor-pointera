package com.doctorpointera.dto;

import com.doctorpointera.model.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusUpdateRequest(@NotNull AppointmentStatus status, @Size(max = 2000) String doctorNotes) {
}
