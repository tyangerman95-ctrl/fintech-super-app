package com.fintech.bank;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TopUpTest extends BankIntegrationTest {

    @Test
    void topUpMovesMoneyFromFundingAccountCreatedOnce() {
        User alice = onboarded("Alice", "Smith");
        UUID account = openAccount(alice);
        UUID funding = fundingAccount();
        ACCOUNTS.stubFor(post(urlEqualTo("/v1/ledger-transactions"))
                .withRequestBody(matchingJsonPath("$.creditAccountId", equalTo(account.toString())))
                .willReturn(json(201, "{\"id\":\"{{randomValue type='UUID'}}\"}").withTransformers("response-template")));

        ApiResponse first = postJson(alice, "/v1/accounts/" + account + "/top-ups", Map.of("amount", 50_000));
        ApiResponse second = postJson(alice, "/v1/accounts/" + account + "/top-ups", Map.of("amount", 20_000));

        assertThat(first.status()).isEqualTo(201);
        assertThat(second.status()).isEqualTo(201);
        assertThat(first.body().get("amount").asLong()).isEqualTo(50_000);
        ACCOUNTS.verify(2, postRequestedFor(urlEqualTo("/v1/ledger-transactions"))
                .withHeader("X-Actor-Id", equalTo(alice.id()))
                .withRequestBody(matchingJsonPath("$.debitAccountId", equalTo(funding.toString()))));
        assertThat(jdbc.sql("SELECT count(*) FROM top_ups WHERE account_id = :id").param("id", account)
                .query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void cannotTopUpAnotherClientsAccount() {
        User alice = onboarded("Alice", "Smith");
        User bob = onboarded("Bob", "Brown");
        UUID alicesAccount = openAccount(alice);

        assertThat(postJson(bob, "/v1/accounts/" + alicesAccount + "/top-ups", Map.of("amount", 100)).status())
                .isEqualTo(404);
    }

    private UUID fundingAccount() {
        UUID existing = jdbc.sql("SELECT account_id FROM funding_accounts WHERE currency = :currency")
                .param("currency", CURRENCY).query(UUID.class).optional().orElse(null);
        if (existing != null) {
            return existing;
        }
        UUID funding = UUID.randomUUID();
        stubOpenAccount("bank-funding-account-" + CURRENCY, funding, "SYSTEM");
        return funding;
    }
}
