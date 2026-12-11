package com.fintech.idempotency;

import org.springframework.http.HttpStatus;

public class IdempotencyKeyReusedException extends IdempotencyException {

    public IdempotencyKeyReusedException(String key) {
        super(HttpStatus.UNPROCESSABLE_CONTENT,
                "Idempotency key " + key + " was already used with a different request");
    }
}
