package com.fintech.accounts.account;

import com.fintech.accounts.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class InsufficientFundsException extends DomainException {

    public InsufficientFundsException(UUID accountId) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Insufficient available balance on account " + accountId);
    }
}
