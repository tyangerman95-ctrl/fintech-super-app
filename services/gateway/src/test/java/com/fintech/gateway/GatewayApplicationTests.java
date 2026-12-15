package com.fintech.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "management.tracing.export.enabled=false",
                "RATE_LIMIT_REPLENISH_RATE=1",
                "RATE_LIMIT_BURST_CAPACITY=3"
        })
class GatewayApplicationTests {

    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8.6-alpine").withExposedPorts(6379);

    static final WireMockServer BANK = new WireMockServer(wireMockConfig().dynamicPort());
    static final WireMockServer NOTIFICATIONS = new WireMockServer(wireMockConfig().dynamicPort());

    static final WireMockServer MARKETPLACE = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        REDIS.start();
        BANK.start();
        NOTIFICATIONS.start();
        MARKETPLACE.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        TestIdentityProvider.register(registry);
        registry.add("BANK_SERVICE_URL", BANK::baseUrl);
        registry.add("NOTIFICATION_SERVICE_URL", NOTIFICATIONS::baseUrl);
        registry.add("MARKETPLACE_SERVICE_URL", MARKETPLACE::baseUrl);
    }

    @LocalServerPort
    int port;

    @BeforeEach
    void stubBankService() {
        BANK.resetAll();
        NOTIFICATIONS.resetAll();
        MARKETPLACE.resetAll();
        MARKETPLACE.stubFor(get(urlEqualTo("/v1/products")).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"products\":[]}")));
        NOTIFICATIONS.stubFor(get(urlEqualTo("/v1/notifications")).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"notifications\":[]}")));
        BANK.stubFor(get(urlEqualTo("/v1/me")).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"userId\":\"someone\"}")));
    }

    @Test
    void healthIsPublic() {
        assertThat(status("/actuator/health", null)).isEqualTo(200);
    }

    @Test
    void rejectsRequestWithoutToken() {
        assertThat(status("/api/bank/v1/me", null)).isEqualTo(401);
        BANK.verify(0, getRequestedFor(urlEqualTo("/v1/me")));
    }

    @Test
    void rejectsInvalidTokens() {
        String user = UUID.randomUUID().toString();

        assertThat(status("/api/bank/v1/me", TestIdentityProvider.expiredToken(user, "fintech-api"))).isEqualTo(401);
        assertThat(status("/api/bank/v1/me", TestIdentityProvider.tokenWithForeignKey(user, "fintech-api")))
                .isEqualTo(401);
        assertThat(status("/api/bank/v1/me", TestIdentityProvider.tokenFromOtherIssuer(user, "fintech-api")))
                .isEqualTo(401);
        assertThat(status("/api/bank/v1/me", TestIdentityProvider.serviceToken("processing-service",
                "accounts-service"))).isEqualTo(401);
        BANK.verify(0, getRequestedFor(urlEqualTo("/v1/me")));
    }

    @Test
    void forwardsAuthenticatedRequestWithTokenAndWithoutActorHeader() {
        String token = TestIdentityProvider.userToken(UUID.randomUUID().toString(), "fintech-api", "bank-service");

        int status = client().get().uri("/api/bank/v1/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-Actor-Id", "spoofed")
                .retrieve().onStatus(s -> true, (req, res) -> {
                }).toBodilessEntity().getStatusCode().value();

        assertThat(status).isEqualTo(200);
        BANK.verify(1, getRequestedFor(urlEqualTo("/v1/me"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + token))
                .withHeader("X-Actor-Id", absent()));
    }

    @Test
    void routesOnlyTokensMeantForTheTargetService() {
        String user = UUID.randomUUID().toString();
        String bankOnly = TestIdentityProvider.userToken(user, "fintech-api", "bank-service");
        String notificationsOnly = TestIdentityProvider.userToken(user, "fintech-api", "notification-service");
        String gatewayOnly = TestIdentityProvider.userToken(user, "fintech-api");

        assertThat(status("/api/notifications/v1/notifications", bankOnly)).isEqualTo(403);
        assertThat(status("/api/notifications/v1/notifications", gatewayOnly)).isEqualTo(403);
        assertThat(status("/api/bank/v1/me", notificationsOnly)).isEqualTo(403);
        assertThat(status("/api/unknown/v1/anything", bankOnly)).isEqualTo(403);
        NOTIFICATIONS.verify(0, getRequestedFor(urlEqualTo("/v1/notifications")));
        BANK.verify(0, getRequestedFor(urlEqualTo("/v1/me")));

        assertThat(status("/api/notifications/v1/notifications", notificationsOnly)).isEqualTo(200);
        NOTIFICATIONS.verify(1, getRequestedFor(urlEqualTo("/v1/notifications"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + notificationsOnly)));
    }

    @Test
    void routesMarketplaceTokensToTheMarketplace() {
        String user = UUID.randomUUID().toString();
        String bankOnly = TestIdentityProvider.userToken(user, "fintech-api", "bank-service");
        String marketplace = TestIdentityProvider.userToken(user, "fintech-api", "marketplace-service");

        assertThat(status("/api/marketplace/v1/products", bankOnly)).isEqualTo(403);
        assertThat(status("/api/bank/v1/me", marketplace)).isEqualTo(403);
        MARKETPLACE.verify(0, getRequestedFor(urlEqualTo("/v1/products")));

        assertThat(status("/api/marketplace/v1/products", marketplace)).isEqualTo(200);
        MARKETPLACE.verify(1, getRequestedFor(urlEqualTo("/v1/products"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + marketplace)));
    }

    @Test
    void apiDocsArePublicAndKnowTheirPrefix() {
        BANK.stubFor(get(urlEqualTo("/v3/api-docs")).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{}")));

        assertThat(status("/api/bank/v3/api-docs", null)).isEqualTo(200);
        BANK.verify(1, getRequestedFor(urlEqualTo("/v3/api-docs"))
                .withHeader("X-Forwarded-Prefix", equalTo("/api/bank"))
                .withHeader("X-Forwarded-Host", equalTo("localhost:" + port)));
    }

    @Test
    void limitsRequestsPerUser() {
        String busyUser = TestIdentityProvider.userToken(UUID.randomUUID().toString(), "fintech-api", "bank-service");
        String otherUser = TestIdentityProvider.userToken(UUID.randomUUID().toString(), "fintech-api", "bank-service");

        List<Integer> statuses = new ArrayList<>();
        for (int request = 0; request < 10; request++) {
            statuses.add(status("/api/bank/v1/me", busyUser));
        }

        assertThat(statuses).contains(200, 429);
        assertThat(statuses.subList(0, 3)).containsOnly(200);
        assertThat(status("/api/bank/v1/me", otherUser)).isEqualTo(200);
    }

    private int status(String path, String token) {
        RestClient.RequestHeadersSpec<?> request = client().get().uri(path);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request.retrieve().onStatus(s -> true, (req, res) -> {
        }).toBodilessEntity().getStatusCode().value();
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }
}
