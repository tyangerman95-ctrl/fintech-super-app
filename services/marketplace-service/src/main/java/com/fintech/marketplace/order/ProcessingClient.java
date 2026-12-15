package com.fintech.marketplace.order;

import com.fintech.marketplace.common.RemoteCalls;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ProcessingClient {

    static final String DEPENDENCY = "processing";

    private final ProcessingApi api;
    private final RemoteCalls remote;

    ProcessingClient(ProcessingApi api, RemoteCalls remote) {
        this.api = api;
        this.remote = remote;
    }

    Payment pay(String idempotencyKey, String actorId, UUID payerAccountId, UUID payeeAccountId, long amount,
            String currency) {
        return remote.call(DEPENDENCY, () -> api.createPayment(idempotencyKey, actorId,
                new ProcessingApi.CreatePaymentBody(payerAccountId, payeeAccountId, amount, currency)));
    }

    Payment getPayment(UUID id) {
        return remote.call(DEPENDENCY, () -> api.getPayment(id));
    }

    Refund refund(String idempotencyKey, String actorId, UUID paymentId, long amount) {
        return remote.call(DEPENDENCY, () -> api.createRefund(idempotencyKey, actorId, paymentId,
                new ProcessingApi.CreateRefundBody(amount)));
    }

    Refund getRefund(UUID id) {
        return remote.call(DEPENDENCY, () -> api.getRefund(id));
    }
}
