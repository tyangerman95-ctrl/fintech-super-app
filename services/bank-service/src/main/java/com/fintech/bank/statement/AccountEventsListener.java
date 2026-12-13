package com.fintech.bank.statement;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class AccountEventsListener {

    static final String TOPIC = "accounts.v1";
    private static final String ENTRY_POSTED = "EntryPosted";

    private final JsonMapper jsonMapper;
    private final StatementLineWriter lines;

    AccountEventsListener(JsonMapper jsonMapper, StatementLineWriter lines) {
        this.jsonMapper = jsonMapper;
        this.lines = lines;
    }

    @KafkaListener(topics = TOPIC, groupId = "${bank.statement.consumer-group}")
    void on(ConsumerRecord<String, String> record) {
        JsonNode envelope = jsonMapper.readTree(record.value());
        if (ENTRY_POSTED.equals(envelope.path("type").asString())) {
            lines.record(jsonMapper.treeToValue(envelope.get("payload"), EntryPosted.class));
        }
    }
}
