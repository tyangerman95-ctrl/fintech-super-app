package com.fintech.bank;

import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.tracing.export.enabled=false")
class BankServiceApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void identityProvider(DynamicPropertyRegistry registry) {
        TestIdentityProvider.register(registry);
    }

    @LocalServerPort
    int port;

    @Test
    void healthIsPublic() {
        ResponseEntity<String> response = get("/actuator/health", null);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    void returnsCurrentUserFromToken() {
        ResponseEntity<String> response = get("/v1/me", TestIdentityProvider.userToken("user-42", "fintech-api",
                "bank-service"));

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("\"userId\":\"user-42\"");
    }

    @Test
    void rejectsMissingOrForeignTokens() {
        assertThat(get("/v1/me", null).getStatusCode().value()).isEqualTo(401);
        assertThat(get("/v1/me", TestIdentityProvider.serviceToken("processing-service", "accounts-service"))
                .getStatusCode().value()).isEqualTo(401);
        assertThat(get("/v1/me", TestIdentityProvider.expiredToken("user-42", "bank-service"))
                .getStatusCode().value()).isEqualTo(401);
    }

    private ResponseEntity<String> get(String path, String token) {
        RestClient.RequestHeadersSpec<?> request = RestClient.create("http://localhost:" + port).get().uri(path);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request.retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class);
    }
}
