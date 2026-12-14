package com.fintech.bank.transfer;

import java.util.UUID;

record PaymentEventPayload(UUID paymentId, UUID payerAccountId) {
}
