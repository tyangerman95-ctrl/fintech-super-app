package com.fintech.bank.client;

import com.fintech.bank.common.DomainException;
import com.fintech.bank.common.ErrorCode;
import org.springframework.http.HttpStatus;

class PhoneAlreadyRegisteredException extends DomainException {

    PhoneAlreadyRegisteredException() {
        super(HttpStatus.CONFLICT, ErrorCode.PHONE_ALREADY_REGISTERED, "The phone number belongs to another client");
    }
}
