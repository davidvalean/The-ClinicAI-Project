package com.clinic.backend.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// The JSON object the model is asked to return. Parsed by AiService, never sent to the frontend as is.
// Every field may be missing or wrong, so AiService validates it before using it.
@JsonIgnoreProperties(ignoreUnknown = true)
public record AiTriageResult(
        String message,
        Long recommendedSpecialtyId,
        Boolean urgent
) {
}
