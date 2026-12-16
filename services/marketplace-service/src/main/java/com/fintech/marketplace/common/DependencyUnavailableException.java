package com.fintech.marketplace.common;

import org.springframework.http.HttpStatus;

public class DependencyUnavailableException extends DomainException {

    public DependencyUnavailableException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE, message);
        initCause(cause);
    }
}
