package com.clinic.backend.exception;

// A patient sent more AI messages today than the daily limit allows (HTTP 429).
public class DailyLimitExceededException extends RuntimeException {
    public DailyLimitExceededException(String message) {
        super(message);
    }
}
