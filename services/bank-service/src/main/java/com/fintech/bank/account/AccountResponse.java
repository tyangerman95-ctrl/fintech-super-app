package com.fintech.bank.account;

import java.time.Instant;
import java.util.UUID;

public record AccountResponse(UUID id, String currency, long balance, long availableBalance, Instant openedAt) {

    static AccountResponse of(BankAccount account, PlatformAccount platform) {
        return new AccountResponse(account.id(), account.currency(), platform.balance(),
                platform.availableBalance(), account.openedAt());
    }
}
