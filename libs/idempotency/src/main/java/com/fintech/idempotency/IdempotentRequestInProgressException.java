package com.fintech.idempotency;

import org.springframework.http.HttpStatus;

public class IdempotentRequestInProgressException extends IdempotencyException {

    public IdempotentRequestInProgressException(String key) {
        super(HttpStatus.CONFLICT, IdempotencyErrorCode.REQUEST_IN_PROGRESS,
                "A request with idempotency key " + key + " is still in progress");
    }
}
