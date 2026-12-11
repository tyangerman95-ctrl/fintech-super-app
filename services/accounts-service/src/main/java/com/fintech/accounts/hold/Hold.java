package com.fintech.accounts.hold;

import java.util.UUID;

public record Hold(UUID id, UUID accountId, long amount, String currency, HoldStatus status, UUID ledgerTransactionId) {

    public void requireActive() {
        if (status != HoldStatus.ACTIVE) {
            throw new HoldNotActiveException(id, status);
        }
    }

    public Hold captured(UUID transactionId) {
        return new Hold(id, accountId, amount, currency, HoldStatus.CAPTURED, transactionId);
    }

    public Hold released() {
        return new Hold(id, accountId, amount, currency, HoldStatus.RELEASED, null);
    }
}
