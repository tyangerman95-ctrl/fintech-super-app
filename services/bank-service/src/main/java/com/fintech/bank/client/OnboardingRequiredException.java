package com.fintech.bank.client;

import com.fintech.bank.common.DomainException;
import com.fintech.bank.common.ErrorCode;
import org.springframework.http.HttpStatus;

class OnboardingRequiredException extends DomainException {

    OnboardingRequiredException() {
        super(HttpStatus.FORBIDDEN, ErrorCode.ONBOARDING_REQUIRED, "Complete onboarding first: POST /v1/clients");
    }
}
