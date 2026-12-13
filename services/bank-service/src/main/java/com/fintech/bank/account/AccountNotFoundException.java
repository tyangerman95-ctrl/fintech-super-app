package com.fintech.bank.account;

import com.fintech.bank.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class AccountNotFoundException extends DomainException {

    AccountNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Account " + id + " not found");
    }
}
