package com.fintech.bank.statement;

import java.time.Instant;
import java.util.UUID;

record EntryPosted(
        UUID entryId,
        UUID accountId,
        UUID counterpartyAccountId,
        UUID ledgerTransactionId,
        String direction,
        long amount,
        String currency,
        Instant postedAt) {
}
