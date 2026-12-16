package com.fintech.marketplace.common;

import org.springframework.http.HttpStatus;

public class DependencyRejectedException extends DomainException {

    private final int dependencyStatus;

    public DependencyRejectedException(String dependency, int dependencyStatus, String detail) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.REQUEST_REJECTED,
                dependency + " rejected the request: " + detail);
        this.dependencyStatus = dependencyStatus;
    }

    public int dependencyStatus() {
        return dependencyStatus;
    }
}
