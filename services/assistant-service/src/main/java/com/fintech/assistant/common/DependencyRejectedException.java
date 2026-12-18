package com.fintech.assistant.common;

import org.springframework.http.HttpStatus;

public class DependencyRejectedException extends DomainException {

    private final String dependencyCode;

    public DependencyRejectedException(String dependency, int dependencyStatus, String dependencyCode) {
        super(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE,
                dependency + " rejected the request with status " + dependencyStatus);
        this.dependencyCode = dependencyCode;
    }

    public boolean hasCode(String code) {
        return code.equals(dependencyCode);
    }
}
