package com.fintech.accounts.ledger;

import com.fintech.accounts.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class SameAccountException extends DomainException {

    public SameAccountException(UUID accountId) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Debit and credit account are the same: " + accountId);
    }
}
