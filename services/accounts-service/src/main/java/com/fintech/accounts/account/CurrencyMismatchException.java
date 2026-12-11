package com.fintech.accounts.account;

import com.fintech.accounts.common.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class CurrencyMismatchException extends DomainException {

    public CurrencyMismatchException(UUID accountId, String accountCurrency, String requestedCurrency) {
        super(HttpStatus.UNPROCESSABLE_CONTENT,
                "Account " + accountId + " is in " + accountCurrency + ", not " + requestedCurrency);
    }
}
