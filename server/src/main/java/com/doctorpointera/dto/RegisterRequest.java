package com.doctorpointera.dto;

import com.doctorpointera.model.Role;
import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,

        /* 8-72 chars (72 = BCrypt input limit), at least one letter and one digit. */
        @NotBlank
        @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "must contain at least one letter and one digit")
        String password,

        @NotBlank @Size(min = 2, max = 100) String fullName,

        @Size(max = 30) @Pattern(regexp = "^[0-9+()\\-\\s]*$", message = "is not a valid phone number") String phone,

        /* Only PATIENT or DOCTOR exist; anything else fails JSON parsing with 400. */
        @NotNull Role role
) {
}
