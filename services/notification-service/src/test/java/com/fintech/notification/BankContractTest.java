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
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import tools.jackson.databind.JsonNode;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "bank-service", providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V4)
class BankContractTest extends NotificationIntegrationTest {

    private static final String UUID_EXAMPLE = "01a27310-7f19-778c-9c41-0d301d5087bf";
    private static final String CAPTURED = "a transfer between two bank clients was captured";
    private static final String FAILED = "a transfer between two bank clients failed";

    @Pact(consumer = "notification-service")
    V4Pact transferSent(MessagePactBuilder builder) {
        return builder.given(CAPTURED)
                .expectsToReceive("a transfer sent notification request")
                .withContent(request("bank.transfer.sent", params -> params.stringType("recipientName", "Bob B.")))
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "notification-service")
    V4Pact transferReceived(MessagePactBuilder builder) {
        return builder.given(CAPTURED)
                .expectsToReceive("a transfer received notification request")
                .withContent(request("bank.transfer.received", params -> params.stringType("senderName", "Alice S.")))
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "notification-service")
    V4Pact transferFailed(MessagePactBuilder builder) {
        return builder.given(FAILED)
                .expectsToReceive("a transfer failed notification request")
                .withContent(request("bank.transfer.failed", params -> params.stringType("recipientName", "Bob B.")))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "transferSent")
    void acceptsTransferSent(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Перевод отправлен");
    }

    @Test
    @PactTestFor(pactMethod = "transferReceived")
    void acceptsTransferReceived(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Поступление");
    }

    @Test
    @PactTestFor(pactMethod = "transferFailed")
    void acceptsTransferFailed(List<V4Interaction.AsynchronousMessage> messages) {
        assertAccepted(messages, "Перевод не выполнен");
    }

    private void assertAccepted(List<V4Interaction.AsynchronousMessage> messages, String title) {
        String message = messages.getFirst().contentsAsString();
        JsonNode payload = json.readTree(message).get("payload");
        User user = new User(payload.get("userId").asString(), null);
        jdbc.sql("DELETE FROM deliveries WHERE notification_id IN "
                + "(SELECT id FROM notifications WHERE user_id = :userId)").param("userId", user.id()).update();
        jdbc.sql("DELETE FROM notifications WHERE user_id = :userId").param("userId", user.id()).update();

        publish(user.id(), message);

        await().atMost(Duration.ofSeconds(15)).until(() -> titles(user).contains(title));
    }

    private List<String> titles(User user) {
        return jdbc.sql("SELECT title FROM notifications WHERE user_id = :userId")
                .param("userId", user.id())
                .query(String.class)
                .list();
    }

    private static PactDslJsonBody request(String template, Consumer<PactDslJsonBody> params) {
        PactDslJsonBody envelope = new PactDslJsonBody()
                .uuid("eventId", UUID_EXAMPLE)
                .stringValue("type", "NotificationRequested")
                .numberValue("version", 1)
                .stringMatcher("occurredAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z",
                        "2026-12-14T10:15:30.123456Z");
        PactDslJsonBody payload = envelope.object("payload")
                .stringMatcher("idempotencyKey", ".{1,200}", "bank-transfer-" + UUID_EXAMPLE + "-" + template)
                .stringMatcher("userId", ".{1,100}", "contract-user-" + template)
                .stringValue("template", template);
        PactDslJsonBody paramsBody = payload.object("params");
        params.accept(paramsBody);
        paramsBody.closeObject();
        payload.object("money")
                .object("amount")
                .integerType("value", 1_250_000L)
                .stringMatcher("currency", "[A-Z]{3}", "KZT")
                .closeObject()
                .closeObject();
        payload.closeObject();
        return envelope;
    }
}
