package com.fintech.bank.transfer;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class PaymentEventsListener {

    static final String TOPIC = "payments.v1";
    private static final Set<String> FINAL_EVENTS =
            Set.of(PaymentEvent.PAYMENT_CAPTURED, "PaymentFailed", "PaymentCompensated");

    private final JsonMapper jsonMapper;
    private final PaymentEventHandler handler;

    PaymentEventsListener(JsonMapper jsonMapper, PaymentEventHandler handler) {
        this.jsonMapper = jsonMapper;
        this.handler = handler;
    }

    @KafkaListener(topics = TOPIC, groupId = "${bank.payment-events.consumer-group}")
    void on(ConsumerRecord<String, String> record) {
        JsonNode envelope = jsonMapper.readTree(record.value());
        String type = envelope.path("type").asString();
        if (FINAL_EVENTS.contains(type)) {
            PaymentEventPayload payload = jsonMapper.treeToValue(envelope.get("payload"), PaymentEventPayload.class);
            handler.receive(new PaymentEvent(UUID.fromString(envelope.path("eventId").asString()), type,
                    payload.paymentId(), payload.payerAccountId(),
                    Instant.parse(envelope.path("occurredAt").asString())));
        }
    }
}
