package com.fintech.idempotency;

import org.springframework.http.HttpStatus;

public abstract class IdempotencyException extends RuntimeException {

    private final HttpStatus status;

    protected IdempotencyException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
