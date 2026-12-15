package com.fintech.marketplace.order;

import java.util.UUID;

record ConfirmReceiptCommand(UUID orderId) {
}
