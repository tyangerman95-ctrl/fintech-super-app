package com.fintech.marketplace;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fintech.security.test.TestIdentityProvider;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.BeforeEach;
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
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "management.tracing.export.enabled=false",
                "marketplace.orders.saga.interval=PT0.1S",
                "marketplace.orders.saga.initial-backoff=PT0.1S",
                "marketplace.orders.saga.max-backoff=PT0.2S",
                "marketplace.orders.saga.max-attempts=5",
                "spring.cloud.openfeign.client.config.accounts.read-timeout=500",
                "spring.cloud.openfeign.client.config.processing.read-timeout=500",
                "spring.cloud.openfeign.client.config.acquiring.read-timeout=500",
                "resilience4j.retry.configs.default.wait-duration=10ms"
        })
public abstract class MarketplaceIntegrationTest {

    protected static final String CURRENCY = "KZT";
    protected static final String NOTIFICATIONS_TOPIC = "notification.requested.v1";
    protected static final String TOKEN_PATH = "/realms/fintech/protocol/openid-connect/token";
    protected static final UUID SETTLEMENT_ACCOUNT = UUID.fromString("01a28000-0000-7000-8000-000000000001");
    protected static final Duration TIMEOUT = Duration.ofSeconds(15);

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @ServiceConnection
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    protected static final WireMockServer ACCOUNTS = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer PROCESSING = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer ACQUIRING = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer KEYCLOAK = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        POSTGRES.start();
        KAFKA.start();
        ACCOUNTS.start();
        PROCESSING.start();
        ACQUIRING.start();
        KEYCLOAK.start();
        KEYCLOAK.stubFor(post(urlEqualTo(TOKEN_PATH)).willReturn(json(200, """
                {"access_token":"token-for-platforms","token_type":"Bearer","expires_in":300}
                """)));
        createNotificationsTopic();
    }

    @DynamicPropertySource
    static void dependencies(DynamicPropertyRegistry registry) {
        registry.add("accounts-service.url", ACCOUNTS::baseUrl);
        registry.add("processing-service.url", PROCESSING::baseUrl);
        registry.add("acquiring-sim.url", ACQUIRING::baseUrl);
        registry.add("spring.security.oauth2.client.provider.keycloak.token-uri",
                () -> KEYCLOAK.baseUrl() + TOKEN_PATH);
        TestIdentityProvider.register(registry);
    }

    @LocalServerPort
    int port;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected JsonMapper json;

    @Autowired
    CircuitBreakerRegistry circuitBreakers;

    @BeforeEach
    void resetDependencies() {
        jdbc.sql("""
                        UPDATE orders
                        SET status = 'FAILED', next_attempt_at = NULL
                        WHERE status NOT IN ('PAID', 'COMPLETED', 'REFUNDED', 'FAILED')
                        """)
                .update();
        ACCOUNTS.resetAll();
        PROCESSING.resetAll();
        ACQUIRING.resetAll();
        circuitBreakers.getAllCircuitBreakers().forEach(circuitBreaker -> circuitBreaker.reset());
    }

    protected static User newUser() {
        String id = UUID.randomUUID().toString();
        return new User(id, TestIdentityProvider.userToken(id, "fintech-api", "marketplace-service"));
    }

    protected Shop openShop() {
        User owner = newUser();
        UUID payoutAccount = UUID.randomUUID();
        UUID escrowAccount = UUID.randomUUID();
        stubAccount(payoutAccount, "CUSTOMER");
        stubOpenAccount("marketplace-settlement-" + CURRENCY, SETTLEMENT_ACCOUNT, "SYSTEM");
        stubOpenAccount("marketplace-escrow-" + owner.id() + "-" + CURRENCY, escrowAccount, "CUSTOMER");
        ApiResponse response = postJson(owner, "/v1/sellers",
                Map.of("shopName", "Tea House", "payoutAccountId", payoutAccount));
        assertThat(response.status()).isEqualTo(201);
        return new Shop(owner, escrowAccount, payoutAccount);
    }

    protected UUID addProduct(Shop shop, long price, int stock) {
        ApiResponse response = postJson(shop.owner(), "/v1/products",
                Map.of("title", "Green tea", "description", "100 g", "price", price, "stock", stock));
        assertThat(response.status()).isEqualTo(201);
        return response.id();
    }

    protected ApiResponse buy(User buyer, UUID productId, int quantity) {
        return buy(buyer, productId, quantity, UUID.randomUUID().toString());
    }

    protected ApiResponse buy(User buyer, UUID productId, int quantity, String idempotencyKey) {
        return postJson(buyer, "/v1/orders",
                Map.of("productId", productId, "quantity", quantity, "cardToken", "tok_success"), idempotencyKey);
    }

    protected PaidOrder paidOrder(Shop shop) {
        return paidOrder(shop, UUID.randomUUID(), UUID.randomUUID());
    }

    protected PaidOrder paidOrder(Shop shop, UUID cardPaymentId, UUID paymentId) {
        User buyer = newUser();
        UUID productId = addProduct(shop, 12_000, 5);
        stubCharge(cardPaymentId, "CAPTURED", null);
        stubPayment(SETTLEMENT_ACCOUNT, paymentId, "CAPTURED", null);
        ApiResponse response = buy(buyer, productId, 2);
        assertThat(response.status()).isEqualTo(201);
        assertThat(response.text("status")).isEqualTo("PAID");
        return new PaidOrder(buyer, response.id(), productId, cardPaymentId, paymentId);
    }

    protected ApiResponse confirmReceipt(PaidOrder order) {
        return postJson(order.buyer(), "/v1/orders/" + order.id() + "/confirm-receipt", null);
    }

    protected ApiResponse refund(PaidOrder order) {
        return postJson(order.buyer(), "/v1/orders/" + order.id() + "/refund", null);
    }

    protected JsonNode order(User buyer, UUID id) {
        ApiResponse response = getJson(buyer, "/v1/orders/" + id);
        assertThat(response.status()).isEqualTo(200);
        return response.body();
    }

    protected JsonNode awaitOrder(User buyer, UUID id, String status) {
        await().atMost(TIMEOUT).until(() -> order(buyer, id).get("status").asString().equals(status));
        return order(buyer, id);
    }

    protected int stock(UUID productId) {
        return jdbc.sql("SELECT stock FROM products WHERE id = :id").param("id", productId)
                .query(Integer.class).single();
    }

    protected boolean needsAttention(UUID orderId) {
        return jdbc.sql("SELECT next_attempt_at IS NULL AND last_error IS NOT NULL FROM orders WHERE id = :id")
                .param("id", orderId).query(Boolean.class).single();
    }

    protected void stubAccount(UUID accountId, String type) {
        ACCOUNTS.stubFor(get(urlEqualTo("/v1/accounts/" + accountId)).willReturn(account(200, accountId, type)));
    }

    protected void stubOpenAccount(String idempotencyKey, UUID accountId, String type) {
        ACCOUNTS.stubFor(post(urlEqualTo("/v1/accounts"))
                .withHeader("Idempotency-Key", equalTo(idempotencyKey))
                .withRequestBody(matchingJsonPath("$.type", equalTo(type)))
                .willReturn(account(201, accountId, type)));
    }

    protected static MappingBuilder chargeRequest() {
        return post(urlEqualTo("/v1/card-payments"));
    }

    protected void stubCharge(UUID cardPaymentId, String status, String declineReason) {
        ACQUIRING.stubFor(chargeRequest().willReturn(cardPayment(201, cardPaymentId, status, declineReason)));
    }

    protected void stubCardRefund(UUID cardPaymentId) {
        ACQUIRING.stubFor(post(urlEqualTo("/v1/card-payments/" + cardPaymentId + "/refunds"))
                .willReturn(json(201, "{\"id\":\"%s\",\"status\":\"COMPLETED\"}".formatted(UUID.randomUUID()))));
    }

    protected static MappingBuilder paymentFrom(UUID payerAccountId) {
        return post(urlEqualTo("/v1/payments"))
                .withRequestBody(matchingJsonPath("$.payerAccountId", equalTo(payerAccountId.toString())));
    }

    protected void stubPayment(UUID payerAccountId, UUID paymentId, String status, String failureReason) {
        PROCESSING.stubFor(paymentFrom(payerAccountId).willReturn(payment(201, paymentId, status, failureReason)));
    }

    protected void stubRefund(UUID paymentId, UUID refundId, String status, String failureReason) {
        PROCESSING.stubFor(post(urlEqualTo("/v1/payments/" + paymentId + "/refunds"))
                .willReturn(payment(201, refundId, status, failureReason)));
    }

    protected static ResponseDefinitionBuilder account(int status, UUID accountId, String type) {
        return json(status, "{\"id\":\"%s\",\"type\":\"%s\",\"currency\":\"KZT\"}".formatted(accountId, type));
    }

    protected static ResponseDefinitionBuilder payment(int status, UUID id, String state, String failureReason) {
        return json(status, "{\"id\":\"%s\",\"status\":\"%s\",\"failureReason\":%s}"
                .formatted(id, state, quoted(failureReason)));
    }

    protected static ResponseDefinitionBuilder cardPayment(int status, UUID id, String state, String declineReason) {
        return json(status, "{\"id\":\"%s\",\"status\":\"%s\",\"declineReason\":%s}"
                .formatted(id, state, quoted(declineReason)));
    }

    protected static ResponseDefinitionBuilder problem(int status, String detail) {
        return json(status, "{\"status\":%d,\"detail\":\"%s\"}".formatted(status, detail));
    }

    protected static ResponseDefinitionBuilder json(int status, String body) {
        return aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body);
    }

    private static String quoted(String text) {
        return text == null ? "null" : "\"" + text + "\"";
    }

    protected List<JsonNode> notificationRequests(User user) {
        return jdbc.sql("SELECT message FROM outbox WHERE topic = :topic AND event_key = :userId ORDER BY position")
                .param("topic", NOTIFICATIONS_TOPIC)
                .param("userId", user.id())
                .query(String.class)
                .list()
                .stream()
                .map(json::readTree)
                .toList();
    }

    protected List<String> notifiedTemplates(User user) {
        return notificationRequests(user).stream()
                .map(envelope -> envelope.get("payload").get("template").asString())
                .toList();
    }

    protected ApiResponse postJson(User user, String path, Object body) {
        return postJson(user, path, body, UUID.randomUUID().toString());
    }

    protected ApiResponse postJson(User user, String path, Object body, String idempotencyKey) {
        RestClient.RequestBodySpec request = client().post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token())
                .header("Idempotency-Key", idempotencyKey);
        if (body != null) {
            request.body(body);
        }
        return toApiResponse(request.retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class));
    }

    protected ApiResponse getJson(User user, String path) {
        return getWithToken(user.token(), path);
    }

    protected ApiResponse getWithToken(String token, String path) {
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

    private static void createNotificationsTopic() {
        try (AdminClient admin = AdminClient.create(Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers()))) {
            admin.createTopics(List.of(new NewTopic(NOTIFICATIONS_TOPIC, 1, (short) 1))).all().get();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    protected record User(String id, String token) {
    }

    protected record Shop(User owner, UUID escrowAccount, UUID payoutAccount) {
    }

    protected record PaidOrder(User buyer, UUID id, UUID productId, UUID cardPaymentId, UUID paymentId) {
    }

    protected record ApiResponse(int status, JsonNode body) {

        UUID id() {
            return UUID.fromString(text("id"));
        }

        String text(String field) {
            return body.get(field).asString();
        }
    }
}
