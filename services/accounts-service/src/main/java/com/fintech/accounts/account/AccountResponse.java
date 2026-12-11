package com.fintech.accounts.account;

import java.util.UUID;

public record AccountResponse(
        UUID id,
        AccountType type,
        String currency,
        long balance,
        long heldAmount,
        long availableBalance) {

    static AccountResponse from(Account account) {
        return new AccountResponse(
                account.id(),
                account.type(),
                account.currency(),
                account.balance(),
                account.heldAmount(),
                account.availableBalance());
    }
}
