package com.clinic.backend.exception;

// The AI provider could not answer (missing key, timeout, rate limit, invalid reply) (HTTP 503).
public class AiUnavailableException extends RuntimeException {
    public AiUnavailableException(String message) {
        super(message);
    }
}
