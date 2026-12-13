package com.fintech.bank.transfer;

import com.fintech.bank.common.RemoteCalls;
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

    Payment get(UUID paymentId) {
        return remote.call(DEPENDENCY, () -> api.getPayment(paymentId));
    }
}
