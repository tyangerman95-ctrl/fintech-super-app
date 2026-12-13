package com.fintech.processing.accounts;

public abstract sealed class AccountsException extends RuntimeException
        permits AccountsRejectedException, AccountsConflictException, AccountsUnavailableException {

    protected AccountsException(String message, Throwable cause) {
        super(message, cause);
    }
}
