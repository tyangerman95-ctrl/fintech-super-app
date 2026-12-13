package com.fintech.bank.client;

import com.fintech.bank.common.DomainException;
import org.springframework.http.HttpStatus;

class ClientAlreadyOnboardedException extends DomainException {

    ClientAlreadyOnboardedException() {
        super(HttpStatus.CONFLICT, "The user has already completed onboarding");
    }
}
