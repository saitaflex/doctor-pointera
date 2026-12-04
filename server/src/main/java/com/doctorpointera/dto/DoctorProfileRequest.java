package com.doctorpointera.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record DoctorProfileRequest(
        @NotBlank @Size(max = 100) String specialization,
        @NotBlank @Size(max = 255) String clinicAddress,
        @NotBlank @Size(max = 100) String city,
        @NotNull @DecimalMin(value = "0.0", inclusive = false) @DecimalMax("100000.00")
        @Digits(integer = 8, fraction = 2) BigDecimal consultationFee,
        @Size(max = 1000) String bio,
        @NotNull @Min(10) @Max(120) Integer slotDurationMinutes
) {
}
