package com.fintech.processing.payment;

import com.fintech.outbox.OutboxWriter;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class PaymentEvents {

    public static final String TOPIC = "payments.v1";

    private final OutboxWriter outbox;

    PaymentEvents(OutboxWriter outbox) {
        this.outbox = outbox;
    }

    public void publish(String type, UUID payerAccountId, Object payload) {
        outbox.append(TOPIC, payerAccountId.toString(), type, payload);
    }

    void publish(String type, Payment payment) {
        publish(type, payment.payerAccountId(), PaymentEvent.from(payment));
    }
}
