package com.fintech.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NotificationServiceApplicationTests extends NotificationIntegrationTest {

    @Test
    void healthIsUp() {
        ApiResponse health = getJson(null, "/actuator/health");

        assertThat(health.status()).isEqualTo(200);
        assertThat(health.body().get("status").asString()).isEqualTo("UP");
    }

    @Test
    void apiDocsArePublicAndKnowTheirGatewayPrefix() {
        ApiResponse docs = getWithHeaders("/v3/api-docs",
                "X-Forwarded-Prefix", "/api/notifications",
                "X-Forwarded-Host", "localhost:8080",
                "X-Forwarded-Proto", "http");

        assertThat(docs.status()).isEqualTo(200);
        assertThat(docs.body().get("servers").get(0).get("url").asString())
                .isEqualTo("http://localhost:8080/api/notifications");
        assertThat(docs.body().get("components").get("securitySchemes").has("keycloak")).isTrue();
        assertThat(docs.body().get("paths").has("/v1/notifications")).isTrue();
        assertThat(docs.body().get("paths").has("/v1/preferences")).isTrue();
    }

    @Test
    void userApiNeedsAToken() {
        assertThat(getJson(null, "/v1/notifications").status()).isEqualTo(401);
        assertThat(getJson(null, "/v1/preferences").status()).isEqualTo(401);
    }
}
