package com.fintech.outbox;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Scheduled;

public class OutboxPublisher {

    public static final String EVENT_ID_HEADER = "event-id";
    public static final String EVENT_TYPE_HEADER = "event-type";
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int MAX_BATCHES_PER_RUN = 20;

    private final JdbcClient jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final int batchSize;
    private final Duration sendTimeout;

    public OutboxPublisher(JdbcClient jdbc, KafkaTemplate<String, String> kafka, int batchSize, Duration sendTimeout) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.batchSize = batchSize;
        this.sendTimeout = sendTimeout;
    }

    @Scheduled(fixedDelayString = "${outbox.publish-interval:PT0.2S}")
    @SchedulerLock(name = "outbox-publisher", lockAtMostFor = "PT5M")
    public void publishPending() {
        for (int batch = 0; batch < MAX_BATCHES_PER_RUN; batch++) {
            if (publishBatch() < batchSize) {
                return;
            }
        }
    }

    private int publishBatch() {
        List<PendingEvent> events = jdbc.sql("""
                        SELECT position, id, topic, event_key, event_type, message
                        FROM outbox
                        WHERE published_at IS NULL
                        ORDER BY position
                        LIMIT :limit
                        """)
                .param("limit", batchSize)
                .query(PendingEvent.class)
                .list();

        List<CompletableFuture<SendResult<String, String>>> sends = events.stream().map(this::send).toList();
        List<Long> published = new ArrayList<>();
        for (int i = 0; i < events.size(); i++) {
            if (!awaitSent(sends.get(i), events.get(i))) {
                break;
            }
            published.add(events.get(i).position());
        }
        markPublished(published);
        return published.size();
    }

    private CompletableFuture<SendResult<String, String>> send(PendingEvent event) {
        ProducerRecord<String, String> record = new ProducerRecord<>(event.topic(), event.eventKey(), event.message());
        record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add(EVENT_TYPE_HEADER, event.eventType().getBytes(StandardCharsets.UTF_8));
        return kafka.send(record);
    }

    private boolean awaitSent(CompletableFuture<SendResult<String, String>> send, PendingEvent event) {
        try {
            send.get(sendTimeout.toMillis(), TimeUnit.MILLISECONDS);
            return true;
        } catch (ExecutionException | TimeoutException e) {
            log.warn("Outbox event {} to topic {} was not published, will retry", event.id(), event.topic(), e);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void markPublished(List<Long> positions) {
        if (positions.isEmpty()) {
            return;
        }
        jdbc.sql("UPDATE outbox SET published_at = now() WHERE position IN (:positions)")
                .param("positions", positions)
                .update();
    }

    private record PendingEvent(long position, UUID id, String topic, String eventKey, String eventType,
            String message) {
    }
}
