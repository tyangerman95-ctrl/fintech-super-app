package com.fintech.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.fintech.security.test.TestIdentityProvider;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "management.tracing.export.enabled=false",
                "RATE_LIMIT_REPLENISH_RATE=1",
                "RATE_LIMIT_BURST_CAPACITY=3"
        })
abstract class GatewayIntegrationTest {

    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8.6-alpine")
            .withCommand("redis-server", "--requirepass", "redis-local-password")
            .withExposedPorts(6379);

    static final WireMockServer BANK = new WireMockServer(wireMockConfig().dynamicPort());
    static final WireMockServer NOTIFICATIONS = new WireMockServer(wireMockConfig().dynamicPort());
    static final WireMockServer IDENTITY = new WireMockServer(wireMockConfig().dynamicPort());
    static final WireMockServer MARKETPLACE = new WireMockServer(wireMockConfig().dynamicPort());
    static final WireMockServer ASSISTANT = new WireMockServer(wireMockConfig().dynamicPort());
    static final WireMockServer WEB = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        REDIS.start();
        BANK.start();
        NOTIFICATIONS.start();
        MARKETPLACE.start();
        ASSISTANT.start();
        IDENTITY.start();
        WEB.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        TestIdentityProvider.register(registry);
        registry.add("REDIS_HOST", REDIS::getHost);
        registry.add("REDIS_PORT", REDIS::getFirstMappedPort);
        registry.add("KEYCLOAK_TOKEN_URI", () -> IDENTITY.baseUrl() + "/token");
        registry.add("BANK_SERVICE_URL", BANK::baseUrl);
        registry.add("NOTIFICATION_SERVICE_URL", NOTIFICATIONS::baseUrl);
        registry.add("MARKETPLACE_SERVICE_URL", MARKETPLACE::baseUrl);
        registry.add("ASSISTANT_SERVICE_URL", ASSISTANT::baseUrl);
        registry.add("WEB_URL", WEB::baseUrl);
    }

    @LocalServerPort
    int port;

    @BeforeEach
    void stubServices() {
        BANK.resetAll();
        NOTIFICATIONS.resetAll();
        MARKETPLACE.resetAll();
        ASSISTANT.resetAll();
        IDENTITY.resetAll();
        WEB.resetAll();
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
}
