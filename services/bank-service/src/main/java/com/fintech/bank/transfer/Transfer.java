package com.fintech.bank.transfer;

import java.time.Instant;
import java.util.UUID;

record Transfer(UUID id, UUID clientId, UUID fromAccountId, UUID toAccountId, UUID recipientClientId, long amount,
        String currency, UUID paymentId, Instant createdAt) {

    boolean awaitsPayment() {
        return paymentId == null;
    }

    boolean sameAs(UUID otherFromAccountId, UUID otherToAccountId, long otherAmount) {
        return fromAccountId.equals(otherFromAccountId) && toAccountId.equals(otherToAccountId)
                && amount == otherAmount;
    }

    Transfer withPayment(UUID paymentId) {
        return new Transfer(id, clientId, fromAccountId, toAccountId, recipientClientId, amount, currency, paymentId,
                createdAt);
    }
}
