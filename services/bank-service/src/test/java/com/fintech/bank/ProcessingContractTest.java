package com.fintech.bank;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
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
}
