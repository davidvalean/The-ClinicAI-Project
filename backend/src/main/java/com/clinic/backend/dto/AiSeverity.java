package com.clinic.backend.dto;

// How serious the patient's situation looks in the AI summary written for the doctor.
// URGENT is always used when the assistant told the patient to call 112, whatever the model says.
public enum AiSeverity {
    LOW, MEDIUM, HIGH, URGENT
}
