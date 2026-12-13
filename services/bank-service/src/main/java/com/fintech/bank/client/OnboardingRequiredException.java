package com.fintech.bank.client;

import com.fintech.bank.common.DomainException;
import org.springframework.http.HttpStatus;

class OnboardingRequiredException extends DomainException {

    OnboardingRequiredException() {
        super(HttpStatus.FORBIDDEN, "Complete onboarding first: POST /v1/clients");
    }
}
