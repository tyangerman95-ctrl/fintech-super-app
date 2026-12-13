package com.fintech.bank.client;

import com.fintech.bank.common.DomainException;
import org.springframework.http.HttpStatus;

class PhoneAlreadyRegisteredException extends DomainException {

    PhoneAlreadyRegisteredException() {
        super(HttpStatus.CONFLICT, "The phone number belongs to another client");
    }
}
