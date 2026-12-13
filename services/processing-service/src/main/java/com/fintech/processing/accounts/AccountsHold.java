package com.fintech.processing.accounts;

import java.util.UUID;

public record AccountsHold(UUID id, HoldState status, UUID ledgerTransactionId) {

    public enum HoldState {
        ACTIVE,
        CAPTURED,
        RELEASED
    }
}
