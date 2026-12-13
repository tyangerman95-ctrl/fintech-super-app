package com.fintech.accounts.ledger;

import java.time.Instant;
import java.util.UUID;

record EntryPostedEvent(
        UUID entryId,
        UUID accountId,
        UUID counterpartyAccountId,
        UUID ledgerTransactionId,
        EntryDirection direction,
        long amount,
        String currency,
        Instant postedAt) {
}
