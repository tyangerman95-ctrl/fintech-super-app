package com.fintech.processing;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.web.client.RestClient;

class SecurityTest extends ProcessingIntegrationTest {

    @Autowired
    OAuth2AuthorizedClientService authorizedClients;

    @AfterEach
    void restoreIdentityProvider() {
        stubTokenEndpoint();
    }

    @Test
    void rejectsMissingAndForeignTokens() {
        assertThat(createPaymentWith(null)).isEqualTo(401);
        assertThat(createPaymentWith(TestIdentityProvider.userToken(UUID.randomUUID().toString(), "fintech-api",
                "bank-service"))).isEqualTo(401);
        assertThat(createPaymentWith(TestIdentityProvider.serviceToken("processing-service", "accounts-service")))
                .isEqualTo(401);
        assertThat(createPaymentWith(TestIdentityProvider.expiredToken("bank-service", "processing-service")))
                .isEqualTo(401);
    }

    @Test
    void callsAccountsServiceWithItsOwnServiceToken() {
        UUID payer = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        stubCaptureHold(holdId, UUID.randomUUID());

        createPayment(payer, UUID.randomUUID(), 1_000);

        ACCOUNTS.verify(postRequestedFor(urlEqualTo("/v1/holds"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + ACCOUNTS_TOKEN)));
        ACCOUNTS.verify(postRequestedFor(urlEqualTo("/v1/holds/" + holdId + "/capture"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + ACCOUNTS_TOKEN)));
    }

    @Test
    void retriesPaymentWhileIdentityProviderIsDown() {
        authorizedClients.removeAuthorizedClient("keycloak", "keycloak");
        KEYCLOAK.resetAll();
        KEYCLOAK.stubFor(post(urlEqualTo(TOKEN_PATH)).willReturn(problem(503, "Unavailable")));
        UUID payer = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        stubCaptureHold(holdId, UUID.randomUUID());

        ApiResponse response = createPayment(payer, UUID.randomUUID(), 1_000);

        assertThat(response.body().get("status").asString()).isEqualTo("NEW");
        ACCOUNTS.verify(0, postRequestedFor(urlEqualTo("/v1/holds")));

        stubTokenEndpoint();
        awaitPaymentStatus(id(response), "CAPTURED");
    }

    private int createPaymentWith(String token) {
        RestClient.RequestBodySpec request = RestClient.create("http://localhost:" + port).post()
                .uri("/v1/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Actor-Id", "test")
                .header("Idempotency-Key", UUID.randomUUID().toString());
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request.body(paymentRequest(UUID.randomUUID(), UUID.randomUUID(), 1_000))
                .retrieve().onStatus(status -> true, (req, res) -> {
                }).toBodilessEntity().getStatusCode().value();
    }
}
