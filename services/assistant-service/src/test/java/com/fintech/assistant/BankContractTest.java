package com.fintech.assistant;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslResponse;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "bank-service", pactVersion = PactSpecVersion.V4, port = BankContractTest.PORT)
class BankContractTest extends AssistantIntegrationTest {

    static final String PORT = "18186";
    private static final String CLIENT_WITH_A_TRANSFER = "a bank client sent a transfer on 10 December 2026";
    private static final String TOKEN = "Bearer user-token";
    private static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";
    private static final String TYPE = "[A-Z_]+";

    @BeforeEach
    void routeToPactMockServer() {
        BANK.stubFor(any(anyUrl()).willReturn(aResponse().proxiedFrom("http://localhost:" + PORT)));
    }

    @Pact(consumer = "assistant-service")
    V4Pact latestOperations(PactDslWithProvider builder) {
        return people(builder)
                .given(CLIENT_WITH_A_TRANSFER)
                .uponReceiving("a request for the latest operations")
                .method("GET")
                .pathFromProviderState("/v1/accounts/${accountId}/statement", "/v1/accounts/" + ACCOUNT + "/statement")
                .matchQuery("limit", "\\d+", "20")
                .matchHeader("Authorization", "Bearer .+", TOKEN)
                .willRespondWith()
                .status(200)
                .body(new PactDslJsonBody()
                        .minArrayLike("lines", 1)
                        .stringMatcher("type", TYPE, "TRANSFER_OUT")
                        .stringMatcher("direction", "DEBIT|CREDIT", "DEBIT")
                        .integerType("amount", 900_000L)
                        .stringMatcher("currency", "[A-Z]{3}", "KZT")
                        .stringType("counterpartyName", "Bob B.")
                        .stringMatcher("postedAt", INSTANT, "2026-12-10T10:00:00Z")
                        .closeObject()
                        .closeArray())
                .toPact(V4Pact.class);
    }

    @Pact(consumer = "assistant-service")
    V4Pact totalsOfAPeriod(PactDslWithProvider builder) {
        return summary(people(builder), "a request for the totals of a period", "5").toPact(V4Pact.class);
    }

    private static PactDslResponse people(PactDslWithProvider builder) {
        return summary(accounts(builder), "a request for everybody the client exchanged transfers with", "1000");
    }

    private static PactDslResponse summary(PactDslResponse previous, String description, String counterparties) {
        return previous
                .given(CLIENT_WITH_A_TRANSFER)
                .uponReceiving(description)
                .method("GET")
                .pathFromProviderState("/v1/accounts/${accountId}/statement/summary",
                        "/v1/accounts/" + ACCOUNT + "/statement/summary")
                .matchQuery("from", INSTANT, "2026-11-30T19:00:00Z")
                .matchQuery("to", INSTANT, "2026-12-31T19:00:00Z")
                .matchQuery("counterparties", counterparties, counterparties)
                .matchHeader("Authorization", "Bearer .+", TOKEN)
                .willRespondWith()
                .status(200)
                .body(new PactDslJsonBody()
                        .stringMatcher("currency", "[A-Z]{3}", "KZT")
                        .minArrayLike("totals", 1)
                        .stringMatcher("type", TYPE, "TRANSFER_OUT")
                        .stringMatcher("direction", "DEBIT|CREDIT", "DEBIT")
                        .integerType("amount", 900_000L)
                        .integerType("count", 1L)
                        .closeObject()
                        .closeArray()
                        .asBody()
                        .minArrayLike("topCounterparties", 1)
                        .stringMatcher("type", TYPE, "TRANSFER_OUT")
                        .stringType("counterpartyName", "Bob B.")
                        .integerType("amount", 900_000L)
                        .integerType("count", 1L)
                        .closeObject()
                        .closeArray());
    }

    @Pact(consumer = "assistant-service")
    V4Pact notAClientYet(PactDslWithProvider builder) {
        return builder
                .given("the user is not a bank client")
                .uponReceiving("a request for the accounts of a user who is not a client")
                .method("GET")
                .path("/v1/accounts")
                .matchHeader("Authorization", "Bearer .+", TOKEN)
                .willRespondWith()
                .status(403)
                .headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("code", "ONBOARDING_REQUIRED"))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "latestOperations")
    void readsTheLatestOperations() {
        geminiAnswers(functionCall("recentOperations", "{}"), text("person-1"));

        assertThat(ask(newUser(), "Кому я переводила?").answer()).isEqualTo("Bob B.");
    }

    @Test
    @PactTestFor(pactMethod = "totalsOfAPeriod")
    void readsTheTotalsOfAPeriod() {
        geminiAnswers(functionCall("periodTotals", "{\"from\":\"2026-12-01\",\"to\":\"2026-12-31\"}"),
                text("person-1"));

        assertThat(ask(newUser(), "Кому больше всего в декабре?").answer()).isEqualTo("Bob B.");
    }

    @Test
    @PactTestFor(pactMethod = "notAClientYet")
    void seesNoAccountsBeforeOnboarding() {
        geminiAnswers(functionCall("accounts", "{}"), text("Счетов нет"));

        assertThat(ask(newUser(), "Сколько денег?").answer()).isEqualTo("Счетов нет");
    }

    private static PactDslResponse accounts(PactDslWithProvider builder) {
        return builder
                .given(CLIENT_WITH_A_TRANSFER)
                .uponReceiving("a request for the accounts of the client")
                .method("GET")
                .path("/v1/accounts")
                .matchHeader("Authorization", "Bearer .+", TOKEN)
                .willRespondWith()
                .status(200)
                .body(PactDslJsonArray.arrayMinLike(1)
                        .valueFromProviderState("id", "${accountId}", ACCOUNT.toString())
                        .stringMatcher("currency", "[A-Z]{3}", "KZT")
                        .integerType("balance", 1_250_050L)
                        .integerType("availableBalance", 1_200_000L)
                        .closeObject());
    }
}
