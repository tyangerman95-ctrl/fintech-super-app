package com.fintech.bank.transfer;

import java.util.UUID;

record Payment(UUID id, String status, String failureReason) {

    TransferStatus transferStatus() {
        return switch (status) {
            case "CAPTURED" -> TransferStatus.COMPLETED;
            case "FAILED", "COMPENSATED" -> TransferStatus.FAILED;
            default -> TransferStatus.PROCESSING;
        };
    }
}
