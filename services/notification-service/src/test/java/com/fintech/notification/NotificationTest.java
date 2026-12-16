package com.fintech.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;

import com.fintech.notification.delivery.OutgoingMessage;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class NotificationTest extends NotificationIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Test
    void acceptsARequestOnceEvenIfItIsDeliveredTwice() {
        User bob = newUser();
        String key = "bank-transfer-" + UUID.randomUUID() + "-" + bob.id() + "-bank.transfer.received";
        Map<String, Object> request = request(key, bob, "bank.transfer.received", Map.of("senderName", "Alice S."),
                amount(1_250_000, "KZT"));

        publishRequest(bob.id(), request);
        publishRequest(bob.id(), request);

        await().atMost(TIMEOUT).until(() -> sentDeliveries(bob) == 1);
        await().pollDelay(Duration.ofMillis(500)).atMost(TIMEOUT).until(() -> true);
        JsonNode notifications = notifications(bob);
        assertThat(notifications).hasSize(1);
        JsonNode notification = notifications.get(0);
        assertThat(notification.get("template").asString()).isEqualTo("bank.transfer.received");
        assertThat(notification.get("title").asString()).isEqualTo("Поступление");
        assertThat(notification.get("body").asString()).isEqualTo("Alice S. перевёл(а) вам 12 500 ₸");
        JsonNode delivery = notification.get("deliveries").get(0);
        assertThat(notification.get("deliveries")).hasSize(1);
        assertThat(delivery.get("channel").asString()).isEqualTo("PUSH");
        assertThat(delivery.get("status").asString()).isEqualTo("SENT");
        assertThat(delivery.get("sentAt").isNull()).isFalse();
    }

    @Test
    void followsTheUsersLanguageAndChannels() {
        User alice = newUser();
        assertThat(getJson(alice, "/v1/preferences").body().toString())
                .isEqualTo("{\"locale\":\"ru\",\"channels\":[\"PUSH\"]}");

        ApiResponse updated = putJson(alice, "/v1/preferences",
                Map.of("locale", "en", "channels", List.of("SMS", "EMAIL")));
        assertThat(updated.status()).isEqualTo(200);
        assertThat(getJson(alice, "/v1/preferences").body().get("locale").asString()).isEqualTo("en");

        publishRequest(alice.id(), request("key-" + UUID.randomUUID(), alice, "bank.transfer.sent",
                Map.of("recipientName", "Bob B."), amount(1_250_050, "KZT")));

        await().atMost(TIMEOUT).until(() -> sentDeliveries(alice) == 2);
        JsonNode notification = notifications(alice).get(0);
        assertThat(notification.get("title").asString()).isEqualTo("Transfer sent");
        assertThat(notification.get("body").asString()).isEqualTo("You sent 12,500.50 ₸ to Bob B.");
        assertThat(notification.get("deliveries")).extracting(delivery -> delivery.get("channel").asString())
                .containsExactly("EMAIL", "SMS");
    }

    @Test
    void writesToTheUserInKazakh() {
        User bob = newUser();
        assertThat(putJson(bob, "/v1/preferences", Map.of("locale", "kk", "channels", List.of("PUSH"))).status())
                .isEqualTo(200);

        publishRequest(bob.id(), request("key-" + UUID.randomUUID(), bob, "bank.transfer.received",
                Map.of("senderName", "Alice S."), amount(1_250_000, "KZT")));

        await().atMost(TIMEOUT).until(() -> notifications(bob).size() == 1);
        assertThat(notifications(bob).get(0).get("title").asString()).isEqualTo("Ақша түсті");
        assertThat(notifications(bob).get(0).get("body").asString())
                .isEqualTo("Alice S. сізге 12 500 ₸ аударды");
    }

    @Test
    void rejectsInvalidPreferences() {
        User alice = newUser();

        assertThat(putJson(alice, "/v1/preferences", Map.of("locale", "de", "channels", List.of())).status())
                .isEqualTo(400);
        assertThat(putJson(alice, "/v1/preferences", Map.of("locale", "en", "channels", List.of("FAX"))).status())
                .isEqualTo(400);
        assertThat(putJson(alice, "/v1/preferences", Map.of("locale", "en")).status()).isEqualTo(400);
    }

    @Test
    void keepsHistoryWhenAllChannelsAreOff() {
        User alice = newUser();
        putJson(alice, "/v1/preferences", Map.of("locale", "ru", "channels", List.of()));

        publishRequest(alice.id(), request("key-" + UUID.randomUUID(), alice, "bank.transfer.failed",
                Map.of("recipientName", "Bob B."), amount(500, "KZT")));

        await().atMost(TIMEOUT).until(() -> notifications(alice).size() == 1);
        assertThat(notifications(alice).get(0).get("body").asString())
                .isEqualTo("Перевод 5 ₸ получателю Bob B. не выполнен");
        assertThat(notifications(alice).get(0).get("deliveries")).isEmpty();
    }

    @Test
    void skipsInvalidRequestsAndKeepsConsuming() {
        User broken = newUser();
        User valid = newUser();

        publish(broken.id(), "not json");
        publishRequest(broken.id(), request("key-" + UUID.randomUUID(), broken, "bank.unknown",
                Map.of(), Map.of()));
        publishRequest(broken.id(), request("key-" + UUID.randomUUID(), broken, "bank.transfer.sent",
                Map.of(), amount(100, "KZT")));
        publishRequest(broken.id(), request(null, broken, "bank.transfer.sent",
                Map.of("recipientName", "Bob B."), amount(100, "KZT")));
        publishRequest(valid.id(), request("key-" + UUID.randomUUID(), valid, "bank.transfer.sent",
                Map.of("recipientName", "Bob B."), amount(100, "KZT")));

        await().atMost(TIMEOUT).until(() -> notifications(valid).size() == 1);
        assertThat(notifications(broken)).isEmpty();
    }

    @Test
    void retriesAFailedDelivery() {
        User alice = smsUser();
        doThrow(new IllegalStateException("SMS gateway timeout")).doCallRealMethod()
                .when(smsSender).send(any(OutgoingMessage.class));

        publishRequest(alice.id(), request("key-" + UUID.randomUUID(), alice, "bank.transfer.sent",
                Map.of("recipientName", "Bob B."), amount(100, "KZT")));

        await().atMost(TIMEOUT).until(() -> sentDeliveries(alice) == 1);
        JsonNode delivery = notifications(alice).get(0).get("deliveries").get(0);
        assertThat(delivery.get("attempts").asInt()).isEqualTo(2);
    }

    @Test
    void givesUpAfterTheLastAttempt() {
        User alice = smsUser();
        doThrow(new IllegalStateException("SMS gateway is down")).when(smsSender).send(any(OutgoingMessage.class));

        publishRequest(alice.id(), request("key-" + UUID.randomUUID(), alice, "bank.transfer.sent",
                Map.of("recipientName", "Bob B."), amount(100, "KZT")));

        await().atMost(TIMEOUT).until(() -> "FAILED".equals(deliveryStatus(alice)));
        JsonNode delivery = notifications(alice).get(0).get("deliveries").get(0);
        assertThat(delivery.get("attempts").asInt()).isEqualTo(3);
        assertThat(jdbc.sql("""
                        SELECT d.last_error FROM deliveries d JOIN notifications n ON n.id = d.notification_id
                        WHERE n.user_id = :userId
                        """).param("userId", alice.id()).query(String.class).single())
                .isEqualTo("SMS gateway is down");
        doCallRealMethod().when(smsSender).send(any(OutgoingMessage.class));
    }

    @Test
    void historyIsPerUserAndPaged() {
        User alice = newUser();
        User bob = newUser();
        for (int i = 0; i < 3; i++) {
            publishRequest(alice.id(), request("key-" + UUID.randomUUID(), alice, "bank.transfer.sent",
                    Map.of("recipientName", "Bob B."), amount(100 + i, "KZT")));
        }

        await().atMost(TIMEOUT).until(() -> notifications(alice).size() == 3);
        ApiResponse first = getJson(alice, "/v1/notifications?limit=2");
        assertThat(first.body().get("notifications")).hasSize(2);
        String nextBefore = first.body().get("nextBefore").asString();
        ApiResponse second = getJson(alice, "/v1/notifications?limit=2&before=" + nextBefore);
        assertThat(second.body().get("notifications")).hasSize(1);
        assertThat(second.body().get("nextBefore").isNull()).isTrue();
        assertThat(notifications(bob)).isEmpty();
        assertThat(getJson(alice, "/v1/notifications?limit=0").status()).isEqualTo(400);
    }

    private User smsUser() {
        User user = newUser();
        assertThat(putJson(user, "/v1/preferences", Map.of("locale", "en", "channels", List.of("SMS"))).status())
                .isEqualTo(200);
        return user;
    }

    private int sentDeliveries(User user) {
        return jdbc.sql("""
                        SELECT count(*) FROM deliveries d JOIN notifications n ON n.id = d.notification_id
                        WHERE n.user_id = :userId AND d.status = 'SENT'
                        """)
                .param("userId", user.id())
                .query(Integer.class)
                .single();
    }

    private String deliveryStatus(User user) {
        return jdbc.sql("""
                        SELECT d.status FROM deliveries d JOIN notifications n ON n.id = d.notification_id
                        WHERE n.user_id = :userId
                        """)
                .param("userId", user.id())
                .query(String.class)
                .optional()
                .orElse(null);
    }
}
