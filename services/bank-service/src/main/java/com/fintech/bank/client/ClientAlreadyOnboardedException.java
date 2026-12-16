package com.fintech.bank.client;

import com.fintech.bank.common.DomainException;
import com.fintech.bank.common.ErrorCode;
import org.springframework.http.HttpStatus;

class ClientAlreadyOnboardedException extends DomainException {

    ClientAlreadyOnboardedException() {
        super(HttpStatus.CONFLICT, ErrorCode.CLIENT_ALREADY_ONBOARDED, "The user has already completed onboarding");
    }
}
