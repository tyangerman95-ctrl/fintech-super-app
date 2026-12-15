package com.fintech.marketplace;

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
@PactTestFor(providerName = "accounts-service", pactVersion = PactSpecVersion.V4, port = AccountsContractTest.PORT)
class AccountsContractTest extends MarketplaceIntegrationTest {

    static final String PORT = "18183";
    private static final UUID PAYOUT_ACCOUNT = UUID.fromString("01a28000-0000-7000-8000-000000000011");
    private static final UUID ESCROW_ACCOUNT = UUID.fromString("01a28000-0000-7000-8000-000000000012");

    @BeforeEach
    void routeToPactMockServer() {
        ACCOUNTS.stubFor(any(anyUrl()).willReturn(aResponse().proxiedFrom("http://localhost:" + PORT)));
        jdbc.sql("DELETE FROM settlement_accounts").update();
    }

    @Pact(consumer = "marketplace-service")
    V4Pact registerSeller(PactDslWithProvider builder) {
        return builder
                .given("a customer account exists")
                .uponReceiving("a request for the payout account of a seller")
                .method("GET")
                .pathFromProviderState("/v1/accounts/${accountId}", "/v1/accounts/" + PAYOUT_ACCOUNT)
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .willRespondWith()
                .status(200)
                .body(account(PAYOUT_ACCOUNT, "CUSTOMER"))
                .uponReceiving("a request to open the settlement account")
                .method("POST")
                .path("/v1/accounts")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "marketplace-settlement-.+", "marketplace-settlement-KZT")
                .matchHeader("X-Actor-Id", ".+", "marketplace-service")
                .body(openRequest("SYSTEM"))
                .willRespondWith()
                .status(201)
                .body(account(SETTLEMENT_ACCOUNT, "SYSTEM"))
                .uponReceiving("a request to open an escrow account")
                .method("POST")
                .path("/v1/accounts")
                .matchHeader("Content-Type", "application/json(;.*)?", "application/json")
                .matchHeader("Authorization", "Bearer .+", "Bearer service-token")
                .matchHeader("Idempotency-Key", "marketplace-escrow-.+", "marketplace-escrow-user-1-KZT")
                .matchHeader("X-Actor-Id", ".+", "user-1")
                .body(openRequest("CUSTOMER"))
                .willRespondWith()
                .status(201)
                .body(account(ESCROW_ACCOUNT, "CUSTOMER"))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "registerSeller")
    void registersASeller() {
        ApiResponse response = postJson(newUser(), "/v1/sellers",
                Map.of("shopName", "Tea House", "payoutAccountId", PAYOUT_ACCOUNT));

        assertThat(response.status()).isEqualTo(201);
    }

    private static PactDslJsonBody openRequest(String type) {
        return new PactDslJsonBody()
                .stringValue("type", type)
                .stringMatcher("currency", "[A-Z]{3}", CURRENCY);
    }

    private static PactDslJsonBody account(UUID id, String type) {
        return new PactDslJsonBody()
                .uuid("id", id)
                .stringValue("type", type)
                .stringMatcher("currency", "[A-Z]{3}", CURRENCY);
    }
}
