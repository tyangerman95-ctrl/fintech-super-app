package com.fintech.processing;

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
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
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
                "processing.saga.retry-interval=PT0.2S",
                "processing.saga.backoff-base=PT0.1S",
                "processing.saga.backoff-max=PT0.5S",
                "processing.saga.lease=PT5S",
                "outbox.publish-interval=PT0.1S",
                "spring.cloud.openfeign.client.config.accounts.read-timeout=500",
                "resilience4j.retry.instances.accounts.wait-duration=10ms"
        })
public abstract class ProcessingIntegrationTest {

    protected static final String CURRENCY = "KZT";
    protected static final String TOPIC = "payments.v1";
    protected static final Duration TIMEOUT = Duration.ofSeconds(15);
    protected static final String TOKEN_PATH = "/realms/fintech/protocol/openid-connect/token";
    protected static final String ACCOUNTS_TOKEN = "token-for-accounts-service";
    protected static final String SERVICE_TOKEN = TestIdentityProvider.serviceToken("bank-service",
            "processing-service");

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @ServiceConnection
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    protected static final WireMockServer ACCOUNTS = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer KEYCLOAK = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        POSTGRES.start();
        KAFKA.start();
        ACCOUNTS.start();
        KEYCLOAK.start();
        stubTokenEndpoint();
    }

    @DynamicPropertySource
    static void dependencies(DynamicPropertyRegistry registry) {
        registry.add("accounts-service.url", ACCOUNTS::baseUrl);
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
    void resetAccountsService() {
        ACCOUNTS.resetAll();
        circuitBreakers.circuitBreaker("accounts").reset();
    }

    protected ApiResponse postJson(String path, Object body) {
        return postJson(path, body, UUID.randomUUID().toString());
    }

    protected ApiResponse postJson(String path, Object body, String idempotencyKey) {
        RestClient.RequestBodySpec request = client().post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + SERVICE_TOKEN)
                .header("X-Actor-Id", "test");
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return toApiResponse(request.body(body).retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class));
    }

    protected ApiResponse getJson(String path) {
        return toApiResponse(client().get().uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + SERVICE_TOKEN)
                .retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class));
    }

    protected ApiResponse createPayment(UUID payer, UUID payee, long amount) {
        return postJson("/v1/payments", paymentRequest(payer, payee, amount));
    }

    protected Map<String, Object> paymentRequest(UUID payer, UUID payee, long amount) {
        return Map.of("payerAccountId", payer, "payeeAccountId", payee, "amount", amount, "currency", CURRENCY);
    }

    protected JsonNode payment(UUID id) {
        ApiResponse response = getJson("/v1/payments/" + id);
        assertThat(response.status()).isEqualTo(200);
        return response.body();
    }

    protected JsonNode awaitPaymentStatus(UUID id, String status) {
        await().atMost(TIMEOUT).until(() -> payment(id).get("status").asString().equals(status));
        return payment(id);
    }

    protected JsonNode refund(UUID id) {
        ApiResponse response = getJson("/v1/refunds/" + id);
        assertThat(response.status()).isEqualTo(200);
        return response.body();
    }

    protected JsonNode awaitRefundStatus(UUID id, String status) {
        await().atMost(TIMEOUT).until(() -> refund(id).get("status").asString().equals(status));
        return refund(id);
    }

    protected UUID capturedPayment(UUID payer, UUID payee, long amount) {
        UUID holdId = UUID.randomUUID();
        stubCreateHold(payer, holdId);
        stubCaptureHold(holdId, UUID.randomUUID());
        ApiResponse response = createPayment(payer, payee, amount);
        assertThat(response.body().get("status").asString()).isEqualTo("CAPTURED");
        return id(response);
    }

    protected static UUID id(ApiResponse response) {
        return UUID.fromString(response.body().get("id").asString());
    }

    protected static MappingBuilder createHoldRequest(UUID accountId) {
        return post(urlEqualTo("/v1/holds"))
                .withRequestBody(matchingJsonPath("$.accountId", equalTo(accountId.toString())));
    }

    protected static MappingBuilder captureHoldRequest(UUID holdId) {
        return post(urlEqualTo("/v1/holds/" + holdId + "/capture"));
    }

    protected static MappingBuilder releaseHoldRequest(UUID holdId) {
        return post(urlEqualTo("/v1/holds/" + holdId + "/release"));
    }

    protected static MappingBuilder ledgerTransactionRequest(UUID debitAccountId) {
        return post(urlEqualTo("/v1/ledger-transactions"))
                .withRequestBody(matchingJsonPath("$.debitAccountId", equalTo(debitAccountId.toString())));
    }

    protected static void stubTokenEndpoint() {
        KEYCLOAK.resetAll();
        KEYCLOAK.stubFor(post(urlEqualTo(TOKEN_PATH)).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"access_token\":\"" + ACCOUNTS_TOKEN
                        + "\",\"token_type\":\"Bearer\",\"expires_in\":300}")));
    }

    protected void stubCreateHold(UUID accountId, UUID holdId) {
        ACCOUNTS.stubFor(createHoldRequest(accountId).willReturn(hold(201, holdId, "ACTIVE", null)));
    }

    protected void stubCaptureHold(UUID holdId, UUID ledgerTransactionId) {
        ACCOUNTS.stubFor(captureHoldRequest(holdId).willReturn(hold(200, holdId, "CAPTURED", ledgerTransactionId)));
    }

    protected void stubReleaseHold(UUID holdId) {
        ACCOUNTS.stubFor(releaseHoldRequest(holdId).willReturn(hold(200, holdId, "RELEASED", null)));
    }

    protected void stubGetHold(UUID holdId, String status, UUID ledgerTransactionId) {
        ACCOUNTS.stubFor(get(urlEqualTo("/v1/holds/" + holdId))
                .willReturn(hold(200, holdId, status, ledgerTransactionId)));
    }

    protected void stubLedgerTransaction(UUID debitAccountId, UUID transactionId) {
        ACCOUNTS.stubFor(ledgerTransactionRequest(debitAccountId).willReturn(aResponse()
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"id\":\"" + transactionId + "\"}")));
    }

    protected void stubFailingThenSucceeding(Supplier<MappingBuilder> request, int failures,
            ResponseDefinitionBuilder failure, ResponseDefinitionBuilder success) {
        String scenario = UUID.randomUUID().toString();
        for (int attempt = 0; attempt < failures; attempt++) {
            ACCOUNTS.stubFor(request.get()
                    .inScenario(scenario)
                    .whenScenarioStateIs(attempt == 0 ? Scenario.STARTED : "failure-" + attempt)
                    .willReturn(failure)
                    .willSetStateTo("failure-" + (attempt + 1)));
        }
        ACCOUNTS.stubFor(request.get()
                .inScenario(scenario)
                .whenScenarioStateIs("failure-" + failures)
                .willReturn(success));
    }

    protected static ResponseDefinitionBuilder hold(int status, UUID holdId, String holdStatus,
            UUID ledgerTransactionId) {
        String transaction = ledgerTransactionId == null ? "null" : "\"" + ledgerTransactionId + "\"";
        return aResponse()
                .withStatus(status)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                        {"id":"%s","accountId":"%s","amount":1,"currency":"KZT","status":"%s","ledgerTransactionId":%s}
                        """.formatted(holdId, UUID.randomUUID(), holdStatus, transaction));
    }

    protected static ResponseDefinitionBuilder problem(int status, String detail) {
        return aResponse()
                .withStatus(status)
                .withHeader("Content-Type", "application/problem+json")
                .withBody("{\"status\":" + status + ",\"detail\":\"" + detail + "\"}");
    }

    protected List<JsonNode> awaitEvents(String idField, UUID id, String... expectedTypes) {
        List<JsonNode> found = new ArrayList<>();
        await().atMost(TIMEOUT).until(() -> {
            found.clear();
            found.addAll(readEvents(idField, id));
            return found.stream().map(event -> event.get("type").asString()).toList()
                    .containsAll(List.of(expectedTypes));
        });
        return found;
    }

    protected List<JsonNode> readEvents(String idField, UUID id) {
        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (KafkaConsumer<String, String> consumer =
                     new KafkaConsumer<>(properties, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(TOPIC));
            List<JsonNode> events = new ArrayList<>();
            for (int poll = 0; poll < 5; poll++) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    JsonNode event = json.readTree(record.value());
                    JsonNode eventId = event.get("payload").get(idField);
                    if (eventId != null && eventId.asString().equals(id.toString())) {
                        events.add(event);
                    }
                }
            }
            return events;
        }
    }

    protected <T> List<T> runInParallel(List<Callable<T>> tasks) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            List<T> results = new ArrayList<>();
            for (Future<T> future : pool.invokeAll(tasks)) {
                results.add(future.get());
            }
            return results;
        }
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    private ApiResponse toApiResponse(ResponseEntity<String> entity) {
        String body = entity.getBody();
        return new ApiResponse(entity.getStatusCode().value(), body == null ? null : json.readTree(body));
    }

    protected record ApiResponse(int status, JsonNode body) {
    }
}
