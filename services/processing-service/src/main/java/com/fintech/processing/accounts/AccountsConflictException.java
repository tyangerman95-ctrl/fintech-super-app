package com.fintech.processing.accounts;

public final class AccountsConflictException extends AccountsException {

    public AccountsConflictException(String detail) {
        super(detail, null);
    }
}
