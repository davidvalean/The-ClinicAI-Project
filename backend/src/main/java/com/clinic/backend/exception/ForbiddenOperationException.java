package com.clinic.backend.exception;

// The logged-in user is not allowed to act on this resource (HTTP 403).
// Unlike Spring's AccessDeniedException, its message is sent to the client.
public class ForbiddenOperationException extends RuntimeException {
    public ForbiddenOperationException(String message) {
        super(message);
    }
}
