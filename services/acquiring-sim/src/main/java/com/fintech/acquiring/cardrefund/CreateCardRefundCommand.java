package com.fintech.acquiring.cardrefund;

import java.util.UUID;

record CreateCardRefundCommand(UUID cardPaymentId, long amount) {
}
