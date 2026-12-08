package com.clinic.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

// Summary of the patient's conversation with the AI assistant, shown to the doctor of an appointment
// (POST /api/appointments/{id}/ai-summary). It is generated on request and never saved.
// severity is null only when the patient has not used the AI assistant (messageCount = 0).
public record AiSummaryDto(
        AiSeverity severity,
        List<String> symptoms,
        String summary,
        int messageCount,
        LocalDateTime generatedAt
) {
}
