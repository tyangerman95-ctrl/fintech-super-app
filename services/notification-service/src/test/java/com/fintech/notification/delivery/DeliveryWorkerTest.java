package com.fintech.notification.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fintech.notification.NotificationIntegrationTest;
import com.fintech.notification.common.Timestamps;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DeliveryWorkerTest extends NotificationIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Autowired
    DeliveryRepository deliveries;

    @Autowired
    MeterRegistry meters;

    @Test
    void competingWorkersNeverClaimTheSameDelivery() {
        Instant later = Timestamps.now().plus(Duration.ofHours(1));
        Set<UUID> created = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            UUID notificationId = insertNotification(newUser().id());
            for (Channel channel : Channel.values()) {
                created.add(insertDelivery(notificationId, channel, false, 0, later));
            }
        }
        Instant workerClock = later.plus(Duration.ofMinutes(1));

        CompletableFuture<List<UUID>> first = CompletableFuture.supplyAsync(() -> claimAll(workerClock));
        CompletableFuture<List<UUID>> second = CompletableFuture.supplyAsync(() -> claimAll(workerClock));
        List<UUID> byFirst = first.join();
        List<UUID> bySecond = second.join();

        assertThat(byFirst).doesNotContainAnyElementsOf(bySecond);
        Set<UUID> claimed = new HashSet<>(byFirst);
        claimed.addAll(bySecond);
        assertThat(claimed).containsAll(created);
        assertThat(byFirst).isNotEmpty();
        assertThat(bySecond).isNotEmpty();
    }

    @Test
    void resendsAnInterruptedDeliveryWhenTheProviderDeduplicates() {
        UUID deliveryId = insertDelivery(insertNotification(newUser().id()), Channel.PUSH, true, 1,
                Timestamps.now().minusSeconds(1));

        await().atMost(TIMEOUT).until(() -> "SENT".equals(status(deliveryId)));
        assertThat(attempts(deliveryId)).isEqualTo(2);
    }

    @Test
    void marksAnInterruptedDeliveryUncertainWhenTheProviderCannotDeduplicate() {
        doReturn(false).when(smsSender).deduplicatesByKey();
        UUID deliveryId = insertDelivery(insertNotification(newUser().id()), Channel.SMS, true, 1,
                Timestamps.now().minusSeconds(1));

        await().atMost(TIMEOUT).until(() -> "UNCERTAIN".equals(status(deliveryId)));
        verify(smsSender, never()).send(argThat(message -> message.deliveryId().equals(deliveryId)));
        assertThat(meters.get("notification.deliveries").tag("status", "uncertain").gauge().value())
                .isGreaterThanOrEqualTo(1);
    }

    @Test
    void marksAnAmbiguousSendUncertainWhenTheProviderCannotDeduplicate() {
        doReturn(false).when(smsSender).deduplicatesByKey();
        doThrow(new DeliveryOutcomeUnknownException("Timeout after the request was sent"))
                .when(smsSender).send(any(OutgoingMessage.class));
        UUID deliveryId = insertDelivery(insertNotification(newUser().id()), Channel.SMS, false, 0,
                Timestamps.now());

        await().atMost(TIMEOUT).until(() -> "UNCERTAIN".equals(status(deliveryId)));
        assertThat(attempts(deliveryId)).isEqualTo(1);
    }

    @Test
    void retriesAnAmbiguousSendWhenTheProviderDeduplicates() {
        doThrow(new DeliveryOutcomeUnknownException("Timeout after the request was sent")).doCallRealMethod()
                .when(smsSender).send(any(OutgoingMessage.class));
        UUID deliveryId = insertDelivery(insertNotification(newUser().id()), Channel.SMS, false, 0,
                Timestamps.now());

        await().atMost(TIMEOUT).until(() -> "SENT".equals(status(deliveryId)));
        assertThat(attempts(deliveryId)).isEqualTo(2);
    }

    @Test
    void doesNotRetryARejectedDelivery() {
        doThrow(new DeliveryRejectedException("Invalid phone number")).when(smsSender)
                .send(any(OutgoingMessage.class));
        UUID deliveryId = insertDelivery(insertNotification(newUser().id()), Channel.SMS, false, 0,
                Timestamps.now());

        await().atMost(TIMEOUT).until(() -> "FAILED".equals(status(deliveryId)));
        assertThat(attempts(deliveryId)).isEqualTo(1);
        assertThat(meters.get("notification.deliveries").tag("status", "failed").gauge().value())
                .isGreaterThanOrEqualTo(1);
    }

    private List<UUID> claimAll(Instant clock) {
        List<UUID> claimed = new ArrayList<>();
        List<ClaimedDelivery> batch;
        do {
            batch = deliveries.claimDue(clock, 7, Duration.ofHours(1));
            batch.forEach(delivery -> claimed.add(delivery.message().deliveryId()));
        } while (!batch.isEmpty());
        return claimed;
    }

    private UUID insertNotification(String userId) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO notifications (id, idempotency_key, user_id, template, locale, title, body,
                                                   requested_at, created_at, event_id)
                        VALUES (:id, :key, :userId, 'bank.transfer.sent', 'en', 'Transfer sent', 'You sent 1 ₸',
                                now(), now(), :eventId)
                        """)
                .param("id", id)
                .param("key", "test-" + id)
                .param("userId", userId)
                .param("eventId", UUID.randomUUID())
                .update();
        return id;
    }

    private UUID insertDelivery(UUID notificationId, Channel channel, boolean inFlight, int attempts,
            Instant nextAttemptAt) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO deliveries (id, notification_id, channel, status, attempts, in_flight,
                                                next_attempt_at, created_at)
                        VALUES (:id, :notificationId, :channel, 'PENDING', :attempts, :inFlight, :nextAttemptAt,
                                now())
                        """)
                .param("id", id)
                .param("notificationId", notificationId)
                .param("channel", channel.name())
                .param("attempts", attempts)
                .param("inFlight", inFlight)
                .param("nextAttemptAt", Timestamps.toDatabase(nextAttemptAt))
                .update();
        return id;
    }

    private String status(UUID deliveryId) {
        return jdbc.sql("SELECT status FROM deliveries WHERE id = :id").param("id", deliveryId)
                .query(String.class).single();
    }

    private int attempts(UUID deliveryId) {
        return jdbc.sql("SELECT attempts FROM deliveries WHERE id = :id").param("id", deliveryId)
                .query(Integer.class).single();
    }
}
