package com.fintech.idempotency;

import org.springframework.http.HttpStatus;

public class InvalidIdempotencyKeyException extends IdempotencyException {

    public InvalidIdempotencyKeyException(int maxLength) {
        super(HttpStatus.BAD_REQUEST, IdempotencyErrorCode.IDEMPOTENCY_KEY_INVALID,
                "Header " + IdempotentExecutor.HEADER + " is required and must be at most " + maxLength + " characters");
    }
}
