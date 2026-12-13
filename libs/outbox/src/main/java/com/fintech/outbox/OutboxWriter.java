package com.fintech.outbox;

import com.github.f4b6a3.uuid.UuidCreator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

public class OutboxWriter {

    private static final Pattern VERSIONED_TOPIC = Pattern.compile("[a-z][a-z0-9-]*(?:\\.[a-z][a-z0-9-]*)*\\.v(\\d+)");

    private final JdbcClient jdbc;
    private final JsonMapper jsonMapper;

    public OutboxWriter(JdbcClient jdbc, JsonMapper jsonMapper) {
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
    }

    public UUID append(String topic, String key, String type, Object payload) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Outbox events must be written in the transaction of the business change");
        }
        EventEnvelope envelope = new EventEnvelope(UuidCreator.getTimeOrderedEpoch(), type, versionOf(topic),
                Instant.now().truncatedTo(ChronoUnit.MICROS), payload);
        jdbc.sql("""
                        INSERT INTO outbox (id, topic, event_key, event_type, message)
                        VALUES (:id, :topic, :key, :type, :message)
                        """)
                .param("id", envelope.eventId())
                .param("topic", topic)
                .param("key", key)
                .param("type", type)
                .param("message", jsonMapper.writeValueAsString(envelope))
                .update();
        return envelope.eventId();
    }

    private static int versionOf(String topic) {
        Matcher matcher = VERSIONED_TOPIC.matcher(topic);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Topic " + topic + " must be named <domain>.v<version>");
        }
        return Integer.parseInt(matcher.group(1));
    }
}
