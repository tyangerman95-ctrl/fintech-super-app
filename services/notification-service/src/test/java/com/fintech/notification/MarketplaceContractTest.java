package com.fintech.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Interaction;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "marketplace-service", providerType = ProviderType.ASYNCH,
        pactVersion = PactSpecVersion.V4)
class MarketplaceContractTest extends NotificationIntegrationTest {

    @Pact(consumer = "notification-service")
    V4Pact orderPaid(MessagePactBuilder builder) {
        return message(builder, "an order was paid", "an order paid notification request", "marketplace.order.paid");
    }

    @Pact(consumer = "notification-service")
    V4Pact orderReceived(MessagePactBuilder builder) {
        return message(builder, "an order was paid", "an order received notification request",
                "marketplace.order.received");
    }

    @Pact(consumer = "notification-service")
    V4Pact orderFailed(MessagePactBuilder builder) {
        return message(builder, "an order was not paid", "an order failed notification request",
                "marketplace.order.failed");
    }

    @Pact(consumer = "notification-service")
    V4Pact orderRefunded(MessagePactBuilder builder) {
        return message(builder, "an order was refunded", "an order refunded notification request",
                "marketplace.order.refunded");
    }

    @Pact(consumer = "notification-service")
    V4Pact orderCancelled(MessagePactBuilder builder) {
        return message(builder, "an order was refunded", "an order cancelled notification request",
                "marketplace.order.cancelled");
    }

    @Pact(consumer = "notification-service")
    V4Pact payoutSent(MessagePactBuilder builder) {
        return message(builder, "an order was received by the buyer", "a payout sent notification request",
                "marketplace.payout.sent");
    }

    @Test
    @PactTestFor(pactMethod = "orderPaid")
    void acceptsOrderPaid(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Заказ оплачен");
    }

    @Test
    @PactTestFor(pactMethod = "orderReceived")
    void acceptsOrderReceived(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Новый заказ");
    }

    @Test
    @PactTestFor(pactMethod = "orderFailed")
    void acceptsOrderFailed(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Заказ не оформлен");
    }

    @Test
    @PactTestFor(pactMethod = "orderRefunded")
    void acceptsOrderRefunded(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Возврат выполнен");
    }

    @Test
    @PactTestFor(pactMethod = "orderCancelled")
    void acceptsOrderCancelled(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Заказ отменён");
    }

    @Test
    @PactTestFor(pactMethod = "payoutSent")
    void acceptsPayoutSent(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Выплата получена");
    }

    private void assertAccepted(List<V4Interaction.AsynchronousMessage> messages, String title) {
        String message = messages.getFirst().contentsAsString();
        String userId = json.readTree(message).get("payload").get("userId").asString();

        publish(userId, message);

        await().atMost(Duration.ofSeconds(15)).until(() -> !titles(userId).isEmpty());
        assertThat(titles(userId)).containsExactly(title);
    }

    private List<String> titles(String userId) {
        return jdbc.sql("SELECT title FROM notifications WHERE user_id = :userId")
                .param("userId", userId)
                .query(String.class)
                .list();
    }

    private static V4Pact message(MessagePactBuilder builder, String state, String description, String template) {
        String example = UUID.nameUUIDFromBytes(template.getBytes(StandardCharsets.UTF_8)).toString();
        PactDslJsonBody envelope = new PactDslJsonBody()
                .uuid("eventId", example)
                .stringValue("type", "NotificationRequested")
                .numberValue("version", 1)
                .stringMatcher("occurredAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z",
                        "2026-12-15T10:15:30.123456Z");
        PactDslJsonBody payload = envelope.object("payload")
                .stringMatcher("idempotencyKey", ".{1,200}", "marketplace-order-" + example + "-" + template)
                .stringMatcher("userId", ".{1,100}", "contract-user-" + template)
                .stringValue("template", template);
        payload.object("params")
                .stringType("productTitle", "Green tea")
                .stringMatcher("quantity", "\\d+", "2")
                .closeObject();
        payload.object("money")
                .object("amount")
                .integerType("value", 2_400_000L)
                .stringMatcher("currency", "[A-Z]{3}", "KZT")
                .closeObject()
                .closeObject();
        payload.closeObject();
        return builder.given(state).expectsToReceive(description).withContent(envelope).toPact(V4Pact.class);
    }
}
