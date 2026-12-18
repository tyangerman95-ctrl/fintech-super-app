package com.fintech.bank;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.bank.common.IdempotencyKeys;
import com.github.f4b6a3.uuid.UuidCreator;
import com.fintech.security.test.TestIdentityProvider;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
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
                "bank.simulated-top-up.enabled=true",
                "bank.events.retry-initial-interval=PT0.1S",
                "bank.events.retry-max-interval=PT0.5S",
                "bank.payment-events.inbox.interval=PT0.1S",
                "bank.payment-events.inbox.initial-backoff=PT0.1S",
                "bank.payment-events.inbox.max-backoff=PT0.2S",
                "bank.payment-events.inbox.max-attempts=5",
                "bank.transfers.recovery.interval=PT0.1S",
                "bank.transfers.recovery.delay=PT2S",
                "bank.transfers.recovery.initial-backoff=PT0.1S",
                "bank.transfers.recovery.max-backoff=PT0.2S",
                "bank.transfers.recovery.max-attempts=3",
                "spring.cloud.openfeign.client.config.accounts.read-timeout=500",
                "spring.cloud.openfeign.client.config.processing.read-timeout=500",
                "resilience4j.retry.configs.default.wait-duration=10ms"
        })
public abstract class BankIntegrationTest {

    protected static final String CURRENCY = "KZT";
    protected static final String ACCOUNTS_TOPIC = "accounts.v1";
    protected static final String PAYMENTS_TOPIC = "payments.v1";
    protected static final String NOTIFICATIONS_TOPIC = "notification.requested.v1";
    protected static final String TOKEN_PATH = "/realms/fintech/protocol/openid-connect/token";
    protected static final String SERVICE_TOKEN = "token-for-platforms";

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @ServiceConnection
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    protected static final WireMockServer ACCOUNTS = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer PROCESSING = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer KEYCLOAK = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        POSTGRES.start();
        KAFKA.start();
        ACCOUNTS.start();
        PROCESSING.start();
        KEYCLOAK.start();
        KEYCLOAK.stubFor(post(urlEqualTo(TOKEN_PATH)).willReturn(json(200, """
                {"access_token":"%s","token_type":"Bearer","expires_in":300}
                """.formatted(SERVICE_TOKEN))));
        createTopics();
    }

    @DynamicPropertySource
    static void dependencies(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.read.jdbc-url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.read.username", POSTGRES::getUsername);
        registry.add("spring.datasource.read.password", POSTGRES::getPassword);
        registry.add("accounts-service.url", ACCOUNTS::baseUrl);
        registry.add("processing-service.url", PROCESSING::baseUrl);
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
        ACCOUNTS.resetAll();
        PROCESSING.resetAll();
        circuitBreakers.getAllCircuitBreakers().forEach(circuitBreaker -> circuitBreaker.reset());
    }

    protected static User newUser() {
        String id = UUID.randomUUID().toString();
        return new User(id, TestIdentityProvider.userToken(id, "fintech-api", "bank-service"), randomPhone());
    }

    protected static String randomPhone() {
        return "+77" + ThreadLocalRandom.current().nextLong(100_000_000L, 1_000_000_000L);
    }

    protected User onboarded(String firstName, String lastName) {
        User user = newUser();
        ApiResponse response = postJson(user, "/v1/clients",
                Map.of("phone", user.phone(), "firstName", firstName, "lastName", lastName));
        assertThat(response.status()).isEqualTo(201);
        return user;
    }

    protected UUID openAccount(User user) {
        return openAccount(user, UUID.randomUUID());
    }

    protected UUID openAccount(User user, UUID accountId) {
        String key = UUID.randomUUID().toString();
        stubOpenAccount("bank-open-account-" + IdempotencyKeys.scoped(user.id(), key), accountId, "CUSTOMER");
        ApiResponse response = postJson(user, "/v1/accounts", Map.of("currency", CURRENCY), key);
        assertThat(response.status()).isEqualTo(201);
        return accountId;
    }

    protected void stubOpenAccount(String idempotencyKey, UUID accountId, String type) {
        ACCOUNTS.stubFor(post(urlEqualTo("/v1/accounts"))
                .withHeader("Idempotency-Key", equalTo(idempotencyKey))
                .withRequestBody(matchingJsonPath("$.type", equalTo(type)))
                .willReturn(platformAccount(201, accountId, type, 0)));
    }

    protected void stubBalance(UUID accountId, long balance) {
        ACCOUNTS.stubFor(get(urlEqualTo("/v1/accounts/" + accountId))
                .willReturn(platformAccount(200, accountId, "CUSTOMER", balance)));
    }

    protected void stubPayment(UUID payerAccountId, UUID paymentId, String status, String failureReason) {
        PROCESSING.stubFor(post(urlEqualTo("/v1/payments"))
                .withRequestBody(matchingJsonPath("$.payerAccountId", equalTo(payerAccountId.toString())))
                .willReturn(payment(201, paymentId, status, failureReason)));
    }

    protected void stubGetPayment(UUID paymentId, String status, String failureReason) {
        PROCESSING.stubFor(get(urlEqualTo("/v1/payments/" + paymentId))
                .willReturn(payment(200, paymentId, status, failureReason)));
    }

    protected static ResponseDefinitionBuilder platformAccount(int status, UUID accountId, String type,
            long balance) {
        return json(status, """
                {"id":"%s","type":"%s","currency":"KZT","balance":%d,"heldAmount":0,"availableBalance":%d}
                """.formatted(accountId, type, balance, balance));
    }

    protected static ResponseDefinitionBuilder payment(int status, UUID paymentId, String paymentStatus,
            String failureReason) {
        String reason = failureReason == null ? "null" : "\"" + failureReason + "\"";
        return json(status, """
                {"id":"%s","status":"%s","failureReason":%s,"amount":1,"currency":"KZT"}
                """.formatted(paymentId, paymentStatus, reason));
    }

    protected static ResponseDefinitionBuilder json(int status, String body) {
        return aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body);
    }

    protected void publishEntryPosted(UUID accountId, UUID counterpartyAccountId, String direction, long amount) {
        publishEntryPosted(accountId, counterpartyAccountId, direction, amount, Instant.now().toString());
    }

    protected void publishEntryPosted(UUID accountId, UUID counterpartyAccountId, String direction, long amount,
            String postedAt) {
        publish(accountId.toString(), envelope("EntryPosted", Map.of(
                "entryId", UuidCreator.getTimeOrderedEpoch().toString(),
                "accountId", accountId.toString(),
                "counterpartyAccountId", counterpartyAccountId.toString(),
                "ledgerTransactionId", UUID.randomUUID().toString(),
                "direction", direction,
                "amount", amount,
                "currency", CURRENCY,
                "postedAt", postedAt)));
    }

    protected String envelope(String type, Map<String, Object> payload) {
        return envelope(type, payload, Instant.now());
    }

    protected String envelope(String type, Map<String, Object> payload, Instant occurredAt) {
        return json.writeValueAsString(Map.of(
                "eventId", UUID.randomUUID().toString(),
                "type", type,
                "version", 1,
                "occurredAt", occurredAt.toString(),
                "payload", payload));
    }

    protected void publish(String key, String message) {
        publish(ACCOUNTS_TOPIC, key, message);
    }

    protected void publish(String topic, String key, String message) {
        Properties properties = new Properties();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        try (KafkaProducer<String, String> producer =
                     new KafkaProducer<>(properties, new StringSerializer(), new StringSerializer())) {
            producer.send(new ProducerRecord<>(topic, key, message));
            producer.flush();
        }
    }

    protected UUID transfer(User sender, UUID fromAccountId, User recipient, long amount, String status) {
        UUID paymentId = UUID.randomUUID();
        stubPayment(fromAccountId, paymentId, status, "FAILED".equals(status) ? "Insufficient funds" : null);
        ApiResponse response = postJson(sender, "/v1/transfers",
                Map.of("fromAccountId", fromAccountId, "phone", recipient.phone(), "amount", amount));
        assertThat(response.status()).isEqualTo(201);
        return paymentId;
    }

    protected void publishPaymentEvent(String type, UUID paymentId, UUID payerAccountId, UUID payeeAccountId,
            long amount, Instant occurredAt) {
        publishPaymentEvent(UUID.randomUUID(), type, paymentId, payerAccountId, payeeAccountId, amount, occurredAt);
    }

    protected void publishPaymentEvent(UUID eventId, String type, UUID paymentId, UUID payerAccountId,
            UUID payeeAccountId, long amount, Instant occurredAt) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("paymentId", paymentId.toString());
        payload.put("payerAccountId", payerAccountId.toString());
        payload.put("payeeAccountId", payeeAccountId.toString());
        payload.put("amount", amount);
        payload.put("currency", CURRENCY);
        payload.put("status", "PaymentCaptured".equals(type) ? "CAPTURED" : "FAILED");
        payload.put("ledgerTransactionId", null);
        payload.put("failureReason", null);
        publish(PAYMENTS_TOPIC, payerAccountId.toString(), json.writeValueAsString(Map.of(
                "eventId", eventId.toString(),
                "type", type,
                "version", 1,
                "occurredAt", occurredAt.toString(),
                "payload", payload)));
    }

    protected List<JsonNode> notificationRequests(String userId) {
        return jdbc.sql("""
                        SELECT message FROM outbox
                        WHERE topic = :topic AND event_key = :userId
                        ORDER BY position
                        """)
                .param("topic", NOTIFICATIONS_TOPIC)
                .param("userId", userId)
                .query(String.class)
                .list()
                .stream()
                .map(json::readTree)
                .toList();
    }

    protected ApiResponse postJson(User user, String path, Object body) {
        return postJson(user, path, body, UUID.randomUUID().toString());
    }

    protected ApiResponse postJson(User user, String path, Object body, String idempotencyKey) {
        RestClient.RequestBodySpec request = client().post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token());
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return toApiResponse(request.body(body).retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class));
    }

    protected ApiResponse getJson(User user, String path) {
        RestClient.RequestHeadersSpec<?> request = client().get().uri(path);
        if (user != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token());
        }
        return toApiResponse(request.retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class));
    }

    protected ApiResponse getWithToken(String token, String path) {
        return toApiResponse(client().get().uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve().onStatus(status -> true, (req, res) -> {
                }).toEntity(String.class));
    }

    protected ApiResponse getWithHeaders(String path, String... namesAndValues) {
        RestClient.RequestHeadersSpec<?> request = client().get().uri(path);
        for (int i = 0; i < namesAndValues.length; i += 2) {
            request.header(namesAndValues[i], namesAndValues[i + 1]);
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

    private static void createTopics() {
        try (AdminClient admin = AdminClient.create(Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers()))) {
            admin.createTopics(List.of(new NewTopic(ACCOUNTS_TOPIC, 1, (short) 1), new NewTopic(PAYMENTS_TOPIC, 1, (short) 1),
                    new NewTopic(NOTIFICATIONS_TOPIC, 1, (short) 1))).all().get();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    protected record User(String id, String token, String phone) {
    }

    protected record ApiResponse(int status, JsonNode body) {
    }
}
