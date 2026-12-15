package com.fintech.acquiring;

import com.fintech.security.test.TestIdentityProvider;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "management.tracing.export.enabled=false",
                "acquiring.simulation.settlement-delay=PT1S",
                "acquiring.simulation.response-delay=PT2S"
        })
public abstract class AcquiringIntegrationTest {

    protected static final String MERCHANT_TOKEN =
            TestIdentityProvider.serviceToken("marketplace-service", "acquiring-sim");
    protected static final String OTHER_MERCHANT_TOKEN =
            TestIdentityProvider.serviceToken("other-service", "acquiring-sim");

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void identity(DynamicPropertyRegistry registry) {
        TestIdentityProvider.register(registry);
    }

    @LocalServerPort
    int port;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected JsonMapper json;

    protected static Map<String, Object> chargeRequest(String cardToken, long amount, String reference) {
        return Map.of("cardToken", cardToken, "amount", amount, "currency", "KZT", "merchantReference", reference);
    }

    protected ApiResponse charge(String cardToken, long amount) {
        return post(MERCHANT_TOKEN, "/v1/card-payments",
                chargeRequest(cardToken, amount, UUID.randomUUID().toString()), UUID.randomUUID().toString());
    }

    protected ApiResponse refund(String cardPaymentId, long amount) {
        return refund(MERCHANT_TOKEN, cardPaymentId, amount, UUID.randomUUID().toString());
    }

    protected ApiResponse refund(String token, String cardPaymentId, long amount, String idempotencyKey) {
        return post(token, "/v1/card-payments/" + cardPaymentId + "/refunds", Map.of("amount", amount),
                idempotencyKey);
    }

    protected ApiResponse post(String token, String path, Object body, String idempotencyKey) {
        return toApiResponse(client().post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", idempotencyKey)
                .header("X-Actor-Id", "buyer-1")
                .body(body)
                .retrieve().onStatus(status -> true, (req, res) -> {
                }).toEntity(String.class));
    }

    protected ApiResponse get(String token, String path) {
        RestClient.RequestHeadersSpec<?> request = client().get().uri(path);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return toApiResponse(request.retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class));
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    private ApiResponse toApiResponse(ResponseEntity<String> entity) {
        String body = entity.getBody();
        return new ApiResponse(entity.getStatusCode().value(),
                body == null || body.isBlank() ? null : json.readTree(body));
    }

    protected record ApiResponse(int status, JsonNode body) {

        String text(String field) {
            return body.get(field).asString();
        }
    }
}
