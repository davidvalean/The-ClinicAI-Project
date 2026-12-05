package com.clinic.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank(message = "Message must not be empty")
        @Size(max = 1000, message = "Message can have at most 1000 characters")
        String message
) {
}
