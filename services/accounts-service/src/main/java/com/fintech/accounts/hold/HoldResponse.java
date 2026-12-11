package com.fintech.accounts.hold;

import java.util.UUID;

public record HoldResponse(
        UUID id,
        UUID accountId,
        long amount,
        String currency,
        HoldStatus status,
        UUID ledgerTransactionId) {

    static HoldResponse from(Hold hold) {
        return new HoldResponse(hold.id(), hold.accountId(), hold.amount(), hold.currency(), hold.status(),
                hold.ledgerTransactionId());
    }
}
