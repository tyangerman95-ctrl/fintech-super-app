package com.fintech.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

class SecurityTest extends AccountsIntegrationTest {

    @Test
    void healthIsPublic() {
        assertThat(RestClient.create("http://localhost:" + port).get().uri("/actuator/health").retrieve()
                .toBodilessEntity().getStatusCode().value()).isEqualTo(200);
    }

    @Test
    void acceptsServiceTokenForAccountsService() {
        assertThat(openAccountWith(SERVICE_TOKEN)).isEqualTo(201);
    }

    @Test
    void rejectsMissingAndInvalidTokens() {
        assertThat(openAccountWith(null)).isEqualTo(401);
        assertThat(openAccountWith(TestIdentityProvider.expiredToken("processing-service", "accounts-service")))
                .isEqualTo(401);
        assertThat(openAccountWith(TestIdentityProvider.tokenWithForeignKey("processing-service",
                "accounts-service"))).isEqualTo(401);
        assertThat(openAccountWith(TestIdentityProvider.tokenFromOtherIssuer("processing-service",
                "accounts-service"))).isEqualTo(401);
    }

    @Test
    void rejectsEndUserTokensBecausePlatformsAreInternal() {
        String userToken = TestIdentityProvider.userToken(UUID.randomUUID().toString(), "fintech-api",
                "bank-service");

        assertThat(openAccountWith(userToken)).isEqualTo(401);
        assertThat(RestClient.create("http://localhost:" + port).get().uri("/v1/accounts/" + UUID.randomUUID())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .retrieve().onStatus(status -> true, (req, res) -> {
                }).toBodilessEntity().getStatusCode().value()).isEqualTo(401);
    }

    private int openAccountWith(String token) {
        RestClient.RequestBodySpec request = RestClient.create("http://localhost:" + port).post()
                .uri("/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Actor-Id", "test")
                .header("Idempotency-Key", UUID.randomUUID().toString());
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request.body(Map.of("type", "CUSTOMER", "currency", CURRENCY))
                .retrieve().onStatus(status -> true, (req, res) -> {
                }).toBodilessEntity().getStatusCode().value();
    }
}
