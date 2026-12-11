package com.fintech.accounts.account;

import com.fintech.accounts.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class AccountNotFoundException extends DomainException {

    public AccountNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "Account " + id + " not found");
    }
}
