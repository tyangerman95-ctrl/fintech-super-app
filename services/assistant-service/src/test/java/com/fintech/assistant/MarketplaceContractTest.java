package com.fintech.assistant;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "marketplace-service", pactVersion = PactSpecVersion.V4,
        port = MarketplaceContractTest.PORT)
class MarketplaceContractTest extends AssistantIntegrationTest {

    static final String PORT = "18187";

    @BeforeEach
    void routeToPactMockServer() {
        MARKETPLACE.stubFor(any(anyUrl()).willReturn(aResponse().proxiedFrom("http://localhost:" + PORT)));
    }

    @Pact(consumer = "assistant-service")
    V4Pact latestOrders(PactDslWithProvider builder) {
        return builder
                .given("an order was paid")
                .uponReceiving("a request for the latest orders of the buyer")
                .method("GET")
                .path("/v1/orders")
                .matchQuery("limit", "\\d+", "20")
                .matchHeader("Authorization", "Bearer .+", "Bearer user-token")
                .willRespondWith()
                .status(200)
                .body(new PactDslJsonBody()
                        .minArrayLike("orders", 1)
                        .stringType("productTitle", "Green tea")
                        .integerType("quantity", 2)
                        .integerType("amount", 2_400_000L)
                        .stringMatcher("currency", "[A-Z]{3}", "KZT")
                        .stringValue("status", "PAID")
                        .stringMatcher("createdAt", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z",
                                "2026-12-05T10:00:00Z")
                        .closeObject()
                        .closeArray())
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "latestOrders")
    void readsTheLatestOrders() {
        geminiAnswers(functionCall("orders", "{}"), text("Оплачен"));

        assertThat(ask(newUser(), "Что с заказом?").answer()).isEqualTo("Оплачен");
        assertThat(functionResult(1).get("orders").get(0).get("amount").asString()).isEqualTo("24000.00 KZT");
    }
}
