package com.fintech.processing.refund;

import java.util.UUID;

record CreateRefundCommand(UUID paymentId, long amount) {
}
