package com.fintech.accounts.ledger;

import java.time.Instant;
import java.util.UUID;

public record LedgerTransactionResponse(
        UUID id,
        UUID debitAccountId,
        UUID creditAccountId,
        long amount,
        String currency,
        UUID holdId,
        Instant createdAt) {
}
