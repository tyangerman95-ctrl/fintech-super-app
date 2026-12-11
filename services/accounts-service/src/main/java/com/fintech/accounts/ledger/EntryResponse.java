package com.fintech.accounts.ledger;

import java.time.Instant;
import java.util.UUID;

public record EntryResponse(
        UUID id,
        UUID transactionId,
        EntryDirection direction,
        long amount,
        String currency,
        Instant createdAt) {
}
