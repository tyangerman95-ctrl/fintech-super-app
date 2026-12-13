package com.fintech.bank.transfer;

import java.time.Instant;
import java.util.UUID;

record Transfer(UUID id, UUID clientId, UUID fromAccountId, UUID toAccountId, UUID recipientClientId, long amount,
        String currency, UUID paymentId, Instant createdAt) {
}
