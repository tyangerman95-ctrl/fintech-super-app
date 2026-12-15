package com.fintech.marketplace.order;

import com.fintech.marketplace.common.RemoteCalls;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class AcquiringClient {

    static final String DEPENDENCY = "acquiring";

    private final AcquiringApi api;
    private final RemoteCalls remote;

    AcquiringClient(AcquiringApi api, RemoteCalls remote) {
        this.api = api;
        this.remote = remote;
    }

    CardPayment charge(String idempotencyKey, Order order) {
        return remote.call(DEPENDENCY, () -> api.charge(idempotencyKey, order.buyerId(), new AcquiringApi.ChargeBody(
                order.cardToken(), order.amount(), order.currency(), order.id().toString())));
    }

    CardPayment get(UUID cardPaymentId) {
        return remote.call(DEPENDENCY, () -> api.get(cardPaymentId));
    }

    CardRefund refund(String idempotencyKey, Order order) {
        return remote.call(DEPENDENCY, () -> api.refund(idempotencyKey, order.buyerId(), order.cardPaymentId(),
                new AcquiringApi.RefundBody(order.amount())));
    }
}
