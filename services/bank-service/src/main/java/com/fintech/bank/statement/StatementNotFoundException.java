package com.fintech.bank.statement;

import com.fintech.bank.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

class StatementNotFoundException extends DomainException {

    StatementNotFoundException(UUID accountId) {
        super(HttpStatus.NOT_FOUND, "Account " + accountId + " not found");
    }
}
