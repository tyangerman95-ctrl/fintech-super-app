package com.fintech.idempotency;

import org.springframework.http.HttpStatus;

public abstract class IdempotencyException extends RuntimeException {

    private final HttpStatus status;
    private final IdempotencyErrorCode code;

    protected IdempotencyException(HttpStatus status, IdempotencyErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public IdempotencyErrorCode code() {
        return code;
    }
}
