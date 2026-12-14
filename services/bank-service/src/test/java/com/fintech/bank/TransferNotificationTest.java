package com.fintech.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class TransferNotificationTest extends BankIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Autowired
    MeterRegistry meters;

    @Test
    void capturedTransferNotifiesBothClientsOnceEvenIfTheEventRepeats() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID aliceAccount = openAccount(alice);
        UUID bobAccount = openAccount(bob);
        UUID paymentId = transfer(alice, aliceAccount, bob, 1_250_000, "CAPTURED");

        publishPaymentEvent("PaymentCaptured", paymentId, aliceAccount, bobAccount, 1_250_000, Instant.now());
        publishPaymentEvent("PaymentCaptured", paymentId, aliceAccount, bobAccount, 1_250_000, Instant.now());

        await().atMost(TIMEOUT).until(() -> notificationRequests(bob.id()).size() == 2);
        List<JsonNode> toAlice = payloads(alice);
        List<JsonNode> toBob = payloads(bob);
        assertThat(toAlice).hasSize(2);
        assertThat(toAlice).extracting(payload -> payload.get("idempotencyKey").asString()).containsOnly(
                "bank-transfer-" + paymentId + "-" + alice.id() + "-bank.transfer.sent");
        JsonNode sent = toAlice.getFirst();
        assertThat(sent.get("userId").asString()).isEqualTo(alice.id());
        assertThat(sent.get("template").asString()).isEqualTo("bank.transfer.sent");
        assertThat(sent.get("params").get("recipientName").asString()).isEqualTo("Bob B.");
        assertThat(sent.get("money").get("amount").get("value").asLong()).isEqualTo(1_250_000);
        assertThat(sent.get("money").get("amount").get("currency").asString()).isEqualTo(CURRENCY);
        JsonNode received = toBob.getFirst();
        assertThat(received.get("template").asString()).isEqualTo("bank.transfer.received");
        assertThat(received.get("params").get("senderName").asString()).isEqualTo("Alice S.");
        assertThat(received.toString()).doesNotContain(aliceAccount.toString()).doesNotContain(alice.phone());
    }

    @Test
    void failedTransferNotifiesOnlyTheSender() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID aliceAccount = openAccount(alice);
        UUID bobAccount = openAccount(bob);
        UUID paymentId = transfer(alice, aliceAccount, bob, 99_000_000, "FAILED");

        publishPaymentEvent("PaymentFailed", paymentId, aliceAccount, bobAccount, 99_000_000, Instant.now());

        await().atMost(TIMEOUT).until(() -> notificationRequests(alice.id()).size() == 1);
        assertThat(payloads(alice).getFirst().get("template").asString()).isEqualTo("bank.transfer.failed");
        assertThat(payloads(alice).getFirst().get("params").get("recipientName").asString()).isEqualTo("Bob B.");
        assertThat(notificationRequests(bob.id())).isEmpty();
    }

    @Test
    void retriesAnEventWhoseTransferIsNotRecordedYet() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID aliceAccount = openAccount(alice);
        UUID bobAccount = openAccount(bob);
        UUID paymentId = UUID.randomUUID();

        publishPaymentEvent("PaymentCaptured", paymentId, aliceAccount, bobAccount, 500_000, Instant.now());
        await().atMost(TIMEOUT).until(() -> inboxAttempts(paymentId) >= 1);
        assertThat(notificationRequests(alice.id())).isEmpty();

        stubPayment(aliceAccount, paymentId, "CAPTURED", null);
        assertThat(postJson(alice, "/v1/transfers",
                Map.of("fromAccountId", aliceAccount, "phone", bob.phone(), "amount", 500_000)).status())
                .isEqualTo(201);

        await().atMost(TIMEOUT).until(() -> "PROCESSED".equals(inboxStatus(paymentId)));
        assertThat(notificationRequests(bob.id())).hasSize(1);
        assertThat(notificationRequests(alice.id())).hasSize(1);
    }

    @Test
    void parksAnEventWhoseTransferNeverAppearsAndProcessesItAfterReplay() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID aliceAccount = openAccount(alice);
        UUID bobAccount = openAccount(bob);
        UUID paymentId = UUID.randomUUID();

        publishPaymentEvent("PaymentCaptured", paymentId, aliceAccount, bobAccount, 700_000,
                Instant.now().minus(Duration.ofHours(1)));

        await().atMost(TIMEOUT).until(() -> "NEEDS_ATTENTION".equals(inboxStatus(paymentId)));
        assertThat(inboxAttempts(paymentId)).isEqualTo(5);
        assertThat(meters.get("bank.payment.events").tag("status", "needs_attention").gauge().value())
                .isGreaterThanOrEqualTo(1);
        assertThat(notificationRequests(alice.id())).isEmpty();

        stubPayment(aliceAccount, paymentId, "CAPTURED", null);
        postJson(alice, "/v1/transfers", Map.of("fromAccountId", aliceAccount, "phone", bob.phone(),
                "amount", 700_000));
        jdbc.sql("""
                        UPDATE payment_event_inbox
                        SET status = 'PENDING', attempts = 0, next_attempt_at = now()
                        WHERE payment_id = :paymentId AND status = 'NEEDS_ATTENTION'
                        """).param("paymentId", paymentId).update();

        await().atMost(TIMEOUT).until(() -> "PROCESSED".equals(inboxStatus(paymentId)));
        assertThat(notificationRequests(bob.id())).hasSize(1);
    }

    @Test
    void storesARedeliveredEventOnce() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID aliceAccount = openAccount(alice);
        UUID bobAccount = openAccount(bob);
        UUID paymentId = transfer(alice, aliceAccount, bob, 100_000, "CAPTURED");
        UUID eventId = UUID.randomUUID();

        publishPaymentEvent(eventId, "PaymentCaptured", paymentId, aliceAccount, bobAccount, 100_000, Instant.now());
        publishPaymentEvent(eventId, "PaymentCaptured", paymentId, aliceAccount, bobAccount, 100_000, Instant.now());

        await().atMost(TIMEOUT).until(() -> "PROCESSED".equals(inboxStatus(paymentId)));
        await().pollDelay(Duration.ofMillis(500)).atMost(TIMEOUT).until(() -> true);
        assertThat(notificationRequests(alice.id())).hasSize(1);
        assertThat(notificationRequests(bob.id())).hasSize(1);
    }

    @Test
    void ignoresPaymentsOfOtherProducts() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID aliceAccount = openAccount(alice);
        UUID bobAccount = openAccount(bob);
        UUID foreignPayment = UUID.randomUUID();

        publishPaymentEvent("PaymentCaptured", foreignPayment, UUID.randomUUID(), UUID.randomUUID(), 100,
                Instant.now());
        UUID paymentId = transfer(alice, aliceAccount, bob, 300_000, "CAPTURED");
        publishPaymentEvent("PaymentCaptured", paymentId, aliceAccount, bobAccount, 300_000, Instant.now());

        await().atMost(TIMEOUT).until(() -> notificationRequests(bob.id()).size() == 1);
        assertThat(inboxStatus(foreignPayment)).isNull();
    }

    private String inboxStatus(UUID paymentId) {
        return jdbc.sql("SELECT status FROM payment_event_inbox WHERE payment_id = :paymentId")
                .param("paymentId", paymentId).query(String.class).optional().orElse(null);
    }

    private int inboxAttempts(UUID paymentId) {
        return jdbc.sql("SELECT attempts FROM payment_event_inbox WHERE payment_id = :paymentId")
                .param("paymentId", paymentId).query(Integer.class).optional().orElse(0);
    }

    private List<JsonNode> payloads(User user) {
        return notificationRequests(user.id()).stream()
                .peek(envelope -> assertThat(envelope.get("type").asString()).isEqualTo("NotificationRequested"))
                .map(envelope -> envelope.get("payload"))
                .toList();
    }
}
