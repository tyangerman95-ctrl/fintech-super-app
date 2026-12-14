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
@PactTestFor(providerName = "accounts-service", pactVersion = PactSpecVersion.V4, port = AccountsContractTest.PORT)
class AccountsContractTest extends BankIntegrationTest {

    static final String PORT = "18181";
    private static final UUID OPENED_ACCOUNT = UUID.fromString("01a26ec9-0000-7000-8000-000000000001");
    private static final UUID TOPPED_UP_ACCOUNT = UUID.fromString("01a26ec9-0000-7000-8000-000000000002");
    private static final UUID FUNDING_ACCOUNT = UUID.fromString("01a26ec9-0000-7000-8000-000000000003");

    @BeforeEach
    void routeToPactMockServer() {
        ACCOUNTS.stubFor(any(anyUrl()).willReturn(aResponse().proxiedFrom("http://localhost:" + PORT)));
    }

    @Pact(consumer = "bank-service")
    V4Pact openAndReadAccount(PactDslWithProvider builder) {
        return builder
                .uponReceiving("a request to open a customer account")
                .method("POST")
                .path("/v1/accounts")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "bank-open-account-.+", "bank-open-account-1")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(new PactDslJsonBody()
                        .stringValue("type", "CUSTOMER")
                        .stringMatcher("currency", "[A-Z]{3}", CURRENCY))
                .willRespondWith()
                .status(201)
                .body(account(OPENED_ACCOUNT, 0))
                .given("a customer account exists")
                .uponReceiving("a request for an account balance")
                .method("GET")
                .pathFromProviderState("/v1/accounts/${accountId}", "/v1/accounts/" + OPENED_ACCOUNT)
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .willRespondWith()
                .status(200)
                .body(account(OPENED_ACCOUNT, 0))
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "bank-service")
    V4Pact topUp(PactDslWithProvider builder) {
        return builder
                .given("the bank funding account and a customer account exist")
                .uponReceiving("a request to move money from the funding account")
                .method("POST")
                .path("/v1/ledger-transactions")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "bank-top-up-.+", "bank-top-up-1")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(new PactDslJsonBody()
                        .valueFromProviderState("debitAccountId", "${fundingAccountId}", FUNDING_ACCOUNT.toString())
                        .valueFromProviderState("creditAccountId", "${accountId}", TOPPED_UP_ACCOUNT.toString())
                        .integerType("amount", 50_000L)
                        .stringMatcher("currency", "[A-Z]{3}", CURRENCY))
                .willRespondWith()
                .status(201)
                .body(new PactDslJsonBody().uuid("id"))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "openAndReadAccount")
    void opensAndReadsAccount() {
        User alice = onboarded("Alice", "Smith");

        ApiResponse opened = postJson(alice, "/v1/accounts", Map.of("currency", CURRENCY));
        ApiResponse read = getJson(alice, "/v1/accounts/" + OPENED_ACCOUNT);

        assertThat(opened.status()).isEqualTo(201);
        assertThat(read.status()).isEqualTo(200);
    }

    @Test
    @PactTestFor(pactMethod = "topUp")
    void topsUpFromFundingAccount() {
        User alice = onboarded("Alice", "Smith");
        jdbc.sql("""
                        INSERT INTO bank_accounts (id, client_id, currency, opened_at, request_id, actor_id)
                        SELECT :id, id, 'KZT', now(), 'contract', user_id FROM clients WHERE user_id = :userId
                        """)
                .param("id", TOPPED_UP_ACCOUNT)
                .param("userId", alice.id())
                .update();
        jdbc.sql("""
                        INSERT INTO funding_accounts (currency, account_id, created_at)
                        VALUES ('KZT', :id, now())
                        ON CONFLICT (currency) DO UPDATE SET account_id = EXCLUDED.account_id
                        """)
                .param("id", FUNDING_ACCOUNT)
                .update();

        ApiResponse response = postJson(alice, "/v1/accounts/" + TOPPED_UP_ACCOUNT + "/top-ups",
                Map.of("amount", 50_000));

        assertThat(response.status()).isEqualTo(201);
    }

    private static PactDslJsonBody account(UUID id, long balance) {
        return new PactDslJsonBody()
                .uuid("id", id)
                .stringMatcher("currency", "[A-Z]{3}", CURRENCY)
                .integerType("balance", balance)
                .integerType("availableBalance", balance);
    }


    private static final String ENTRY = "01a27a20-0000-7000-8000-000000000001";
    private static final String ACCOUNT = "01a27a20-0000-7000-8000-000000000002";

    @Pact(consumer = "bank-service")
    V4Pact entryPosted(MessagePactBuilder builder) {
        PactDslJsonBody envelope = new PactDslJsonBody()
                .uuid("eventId")
                .stringValue("type", "EntryPosted")
                .numberValue("version", 1)
                .stringMatcher("occurredAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z",
                        "2026-12-14T10:15:30.123456Z");
        envelope.object("payload")
                .uuid("entryId", UUID.fromString(ENTRY))
                .uuid("accountId", UUID.fromString(ACCOUNT))
                .uuid("counterpartyAccountId")
                .uuid("ledgerTransactionId")
                .stringMatcher("direction", "DEBIT|CREDIT", "CREDIT")
                .integerType("amount", 1_250_000L)
                .stringMatcher("currency", "[A-Z]{3}", "KZT")
                .stringMatcher("postedAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z",
                        "2026-12-14T10:15:30.123456Z")
                .closeObject();
        return builder.given("a ledger transaction was posted")
                .expectsToReceive("an entry posted event")
                .withContent(envelope)
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "entryPosted", providerType = ProviderType.ASYNCH)
    void addsTheEntryToTheStatement(List<V4Interaction.AsynchronousMessage> messages) {
        User owner = onboarded("Alice", "Smith");
        openAccount(owner, UUID.fromString(ACCOUNT));

        publish(ACCOUNTS_TOPIC, ACCOUNT, messages.getFirst().contentsAsString());

        await().atMost(Duration.ofSeconds(15)).until(() -> jdbc.sql(
                        "SELECT count(*) FROM statement_lines WHERE entry_id = :entryId")
                .param("entryId", UUID.fromString(ENTRY))
                .query(Integer.class)
                .single() == 1);
        assertThat(getJson(owner, "/v1/accounts/" + ACCOUNT + "/statement").body().get("lines")).hasSize(1);
    }
}
