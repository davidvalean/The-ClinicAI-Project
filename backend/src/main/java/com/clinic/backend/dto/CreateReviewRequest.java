package com.clinic.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// There is no patientId or doctorId here on purpose: the patient is the logged-in user
// and the doctor is taken from the appointment.
public record CreateReviewRequest(
        @NotNull(message = "Appointment is required")
        Long appointmentId,

        @NotNull(message = "Rating is required")
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5")
        Integer rating,

        @Size(max = 1000, message = "Comment must be at most 1000 characters")
        String comment
) {
    // Runs when the JSON is read, before validation: the length limit applies to the trimmed text,
    // and a comment made only of spaces is stored as no comment.
    public CreateReviewRequest {
        if (comment != null) {
            comment = comment.trim();
            if (comment.isEmpty()) {
                comment = null;
            }
        }
    }
}
