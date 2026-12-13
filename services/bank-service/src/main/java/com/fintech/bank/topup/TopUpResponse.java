package com.fintech.bank.topup;

import java.time.Instant;
import java.util.UUID;

public record TopUpResponse(UUID id, UUID accountId, long amount, String currency, UUID ledgerTransactionId,
        Instant createdAt) {
}
