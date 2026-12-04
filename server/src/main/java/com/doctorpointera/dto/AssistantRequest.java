package com.doctorpointera.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** The conversation so far (the client keeps it; the server stores nothing). */
public record AssistantRequest(@NotNull @Size(min = 1, max = 12) List<@Valid Turn> messages) {
    public record Turn(@NotNull @Pattern(regexp = "user|assistant") String role,
                       @NotBlank @Size(max = 600) String content) {
    }
}
