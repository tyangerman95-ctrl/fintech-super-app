package com.fintech.bank;

import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import org.junit.jupiter.api.Test;

class BankServiceApplicationTests extends BankIntegrationTest {

    @Test
    void healthIsPublic() {
        ApiResponse response = getJson(null, "/actuator/health");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.body().get("status").asString()).isEqualTo("UP");
    }

    @Test
    void apiDocsArePublicAndUseTheGatewayPrefix() {
        ApiResponse direct = getJson(null, "/v3/api-docs");
        assertThat(direct.status()).isEqualTo(200);
        assertThat(direct.body().get("paths").has("/v1/transfers")).isTrue();
        assertThat(direct.body().get("components").get("securitySchemes").has("keycloak")).isTrue();

        ApiResponse throughGateway = getWithHeaders("/v3/api-docs", "X-Forwarded-Prefix", "/api/bank",
                "X-Forwarded-Host", "localhost:8080");
        assertThat(throughGateway.body().get("servers").get(0).get("url").asString())
                .isEqualTo("http://localhost:8080/api/bank");
    }

    @Test
    void returnsCurrentUserFromToken() {
        ApiResponse response = getWithToken(TestIdentityProvider.userToken("user-42", "fintech-api", "bank-service"),
                "/v1/me");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.body().get("userId").asString()).isEqualTo("user-42");
    }

    @Test
    void rejectsMissingOrForeignTokens() {
        assertThat(getJson(null, "/v1/clients/me").status()).isEqualTo(401);
        assertThat(getWithToken(TestIdentityProvider.serviceToken("processing-service", "accounts-service"),
                "/v1/clients/me").status()).isEqualTo(401);
        assertThat(getWithToken(TestIdentityProvider.expiredToken("user-42", "bank-service"), "/v1/clients/me")
                .status()).isEqualTo(401);
    }
}
