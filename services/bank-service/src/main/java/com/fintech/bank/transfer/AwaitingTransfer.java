package com.fintech.bank.transfer;

record AwaitingTransfer(Transfer transfer, String idempotencyKey, String actorId, int recoveryAttempts) {

    String paymentKey() {
        return TransferService.paymentKey(idempotencyKey);
    }
}
