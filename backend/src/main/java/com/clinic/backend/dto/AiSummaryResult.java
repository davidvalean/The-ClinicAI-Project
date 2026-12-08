package com.clinic.backend.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

// The JSON object the model is asked to return for a doctor summary. Parsed by AppointmentAiService,
// never sent to the frontend as is. Every field may be missing or wrong, so it is validated first.
@JsonIgnoreProperties(ignoreUnknown = true)
public record AiSummaryResult(
        String severity,
        List<String> symptoms,
        String summary
) {
}
