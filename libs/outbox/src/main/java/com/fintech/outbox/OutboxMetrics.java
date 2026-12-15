package com.fintech.outbox;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.jdbc.core.simple.JdbcClient;

public class OutboxMetrics implements MeterBinder {

    private final JdbcClient jdbc;

    public OutboxMetrics(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("outbox.events.pending", this, OutboxMetrics::pendingEvents)
                .description("Events written to the outbox and not yet published to Kafka")
                .register(registry);
        Gauge.builder("outbox.events.oldest.age", this, OutboxMetrics::oldestPendingAgeSeconds)
                .description("Age of the oldest unpublished outbox event")
                .baseUnit("seconds")
                .register(registry);
    }

    private double pendingEvents() {
        return jdbc.sql("SELECT count(*) FROM outbox WHERE published_at IS NULL").query(Long.class).single();
    }

    private double oldestPendingAgeSeconds() {
        return jdbc.sql("""
                        SELECT COALESCE(EXTRACT(EPOCH FROM now() - min(created_at)), 0)
                        FROM outbox
                        WHERE published_at IS NULL
                        """)
                .query(Double.class)
                .single();
    }
}
