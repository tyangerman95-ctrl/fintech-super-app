package com.fintech.processing.accounts;

public final class AccountsRejectedException extends AccountsException {

    private final int status;

    public AccountsRejectedException(int status, String detail) {
        super(detail, null);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
