package com.fintech.bank.transfer;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TransferResponse(UUID id, UUID fromAccountId, String recipientName, long amount, String currency,
        TransferStatus status, @Nullable String failureReason, Instant createdAt) {

    static TransferResponse of(Transfer transfer, String recipientName, Payment payment) {
        return new TransferResponse(transfer.id(), transfer.fromAccountId(), recipientName, transfer.amount(),
                transfer.currency(), payment.transferStatus(), payment.failureReason(), transfer.createdAt());
    }

    static TransferResponse awaitingPayment(Transfer transfer, String recipientName) {
        return new TransferResponse(transfer.id(), transfer.fromAccountId(), recipientName, transfer.amount(),
                transfer.currency(), TransferStatus.PROCESSING, null, transfer.createdAt());
    }
}
