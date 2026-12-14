package com.fintech.bank;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Interaction;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "processing-service", pactVersion = PactSpecVersion.V4,
        port = ProcessingContractTest.PORT)
class ProcessingContractTest extends BankIntegrationTest {

    static final String PORT = "18182";
    private static final String STATUSES = "NEW|AUTHORIZED|CAPTURED|FAILED|COMPENSATING|COMPENSATED";
    private static final UUID PAYMENT = UUID.fromString("01a26ec9-0000-7000-8000-000000000010");

    @BeforeEach
    void routeToPactMockServer() {
        PROCESSING.stubFor(any(anyUrl()).willReturn(aResponse().proxiedFrom("http://localhost:" + PORT)));
    }

    @Pact(consumer = "bank-service")
    V4Pact payAndReadPayment(PactDslWithProvider builder) {
        return builder
                .given("the payer has enough funds")
                .uponReceiving("a request to pay another client")
                .method("POST")
                .path("/v1/payments")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "bank-transfer-.+", "bank-transfer-1")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(paymentRequest(12_000))
                .willRespondWith()
                .status(201)
                .body(new PactDslJsonBody()
                        .uuid("id", PAYMENT)
                        .stringMatcher("status", STATUSES, "CAPTURED"))
                .given("a payment exists")
                .uponReceiving("a request for a payment status")
                .method("GET")
                .pathFromProviderState("/v1/payments/${paymentId}", "/v1/payments/" + PAYMENT)
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .willRespondWith()
                .status(200)
                .body(new PactDslJsonBody()
                        .uuid("id", PAYMENT)
                        .stringMatcher("status", STATUSES, "CAPTURED"))
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "bank-service")
    V4Pact declinedPayment(PactDslWithProvider builder) {
        return builder
                .given("the payer has insufficient funds")
                .uponReceiving("a request to pay more than the payer has")
                .method("POST")
                .path("/v1/payments")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "bank-transfer-.+", "bank-transfer-2")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(paymentRequest(99_000_000))
                .willRespondWith()
                .status(201)
                .body(new PactDslJsonBody()
                        .uuid("id")
                        .stringValue("status", "FAILED")
                        .stringType("failureReason", "Insufficient funds"))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "payAndReadPayment")
    void transfersAndReadsStatus() {
        Parties parties = parties();

        ApiResponse created = transfer(parties, 12_000);
        ApiResponse read = getJson(parties.sender(), "/v1/transfers/" + created.body().get("id").asString());

        assertThat(created.body().get("status").asString()).isEqualTo("COMPLETED");
        assertThat(read.status()).isEqualTo(200);
    }

    @Test
    @PactTestFor(pactMethod = "declinedPayment")
    void reportsDeclinedTransfer() {
        ApiResponse created = transfer(parties(), 99_000_000);

        assertThat(created.status()).isEqualTo(201);
        assertThat(created.body().get("status").asString()).isEqualTo("FAILED");
        assertThat(created.body().get("failureReason").asString()).isEqualTo("Insufficient funds");
    }

    private ApiResponse transfer(Parties parties, long amount) {
        return postJson(parties.sender(), "/v1/transfers",
                Map.of("fromAccountId", parties.fromAccount(), "phone", parties.recipient().phone(),
                        "amount", amount));
    }

    private Parties parties() {
        User sender = onboarded("Alice", "Smith");
        User recipient = onboarded("Bob", "Brown");
        UUID fromAccount = insertAccount(sender);
        insertAccount(recipient);
        return new Parties(sender, recipient, fromAccount);
    }

    private UUID insertAccount(User user) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO bank_accounts (id, client_id, currency, opened_at, request_id, actor_id)
                        SELECT :id, id, 'KZT', now(), 'contract', user_id FROM clients WHERE user_id = :userId
                        """)
                .param("id", id)
                .param("userId", user.id())
                .update();
        return id;
    }

    private static PactDslJsonBody paymentRequest(long amount) {
        return new PactDslJsonBody()
                .uuid("payerAccountId")
                .uuid("payeeAccountId")
                .integerType("amount", amount)
                .stringMatcher("currency", "[A-Z]{3}", CURRENCY);
    }

    private record Parties(User sender, User recipient, UUID fromAccount) {
    }


    private static final String CAPTURED_PAYMENT = "01a27a10-0000-7000-8000-000000000001";
    private static final String CAPTURED_PAYER = "01a27a10-0000-7000-8000-000000000002";
    private static final String FAILED_PAYMENT = "01a27a10-0000-7000-8000-000000000003";
    private static final String FAILED_PAYER = "01a27a10-0000-7000-8000-000000000004";
    private static final String CAPTURED_EVENT = "01a27a10-0000-7000-8000-000000000005";
    private static final String FAILED_EVENT = "01a27a10-0000-7000-8000-000000000006";

    @Pact(consumer = "bank-service")
    V4Pact paymentCaptured(MessagePactBuilder builder) {
        return builder.given("a payment was captured")
                .expectsToReceive("a payment captured event")
                .withContent(event("PaymentCaptured", CAPTURED_EVENT, CAPTURED_PAYMENT, CAPTURED_PAYER))
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "bank-service")
    V4Pact paymentFailed(MessagePactBuilder builder) {
        return builder.given("a payment failed")
                .expectsToReceive("a payment failed event")
                .withContent(event("PaymentFailed", FAILED_EVENT, FAILED_PAYMENT, FAILED_PAYER))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "paymentCaptured", providerType = ProviderType.ASYNCH)
    void notifiesBothClientsOfACapturedPayment(List<V4Interaction.AsynchronousMessage> messages) {
        User sender = transferWith(CAPTURED_PAYMENT, CAPTURED_PAYER, "CAPTURED");

        publish(PAYMENTS_TOPIC, CAPTURED_PAYER, messages.getFirst().contentsAsString());

        await().atMost(Duration.ofSeconds(15)).until(() -> !notificationRequests(sender.id()).isEmpty());
        assertThat(notificationRequests(sender.id()).getFirst().get("payload").get("template").asString())
                .isEqualTo("bank.transfer.sent");
    }

    @Test
    @PactTestFor(pactMethod = "paymentFailed", providerType = ProviderType.ASYNCH)
    void notifiesTheSenderOfAFailedPayment(List<V4Interaction.AsynchronousMessage> messages) {
        User sender = transferWith(FAILED_PAYMENT, FAILED_PAYER, "FAILED");

        publish(PAYMENTS_TOPIC, FAILED_PAYER, messages.getFirst().contentsAsString());

        await().atMost(Duration.ofSeconds(15)).until(() -> !notificationRequests(sender.id()).isEmpty());
        assertThat(notificationRequests(sender.id()).getFirst().get("payload").get("template").asString())
                .isEqualTo("bank.transfer.failed");
    }

    private User transferWith(String paymentId, String payerAccountId, String status) {
        User sender = onboarded("Alice", "Smith");
        User recipient = onboarded("Bob", "Brown");
        UUID payer = openAccount(sender, UUID.fromString(payerAccountId));
        openAccount(recipient);
        stubPayment(payer, UUID.fromString(paymentId), status, "FAILED".equals(status) ? "Insufficient funds" : null);
        assertThat(postJson(sender, "/v1/transfers",
                Map.of("fromAccountId", payer, "phone", recipient.phone(), "amount", 1_000)).status())
                .isEqualTo(201);
        return sender;
    }

    private static PactDslJsonBody event(String type, String eventId, String paymentId, String payerAccountId) {
        PactDslJsonBody envelope = new PactDslJsonBody()
                .uuid("eventId", UUID.fromString(eventId))
                .stringValue("type", type)
                .numberValue("version", 1)
                .stringMatcher("occurredAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z",
                        "2026-12-14T10:15:30.123456Z");
        envelope.object("payload")
                .uuid("paymentId", UUID.fromString(paymentId))
                .uuid("payerAccountId", UUID.fromString(payerAccountId))
                .closeObject();
        return envelope;
    }
}
