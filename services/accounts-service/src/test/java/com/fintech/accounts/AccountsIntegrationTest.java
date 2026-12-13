package com.fintech.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
                "outbox.publish-interval=PT0.1S"
        })
public abstract class AccountsIntegrationTest {

    protected static final String CURRENCY = "KZT";
    protected static final String SERVICE_TOKEN = TestIdentityProvider.serviceToken("processing-service",
            "accounts-service");

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @ServiceConnection
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    static {
        POSTGRES.start();
        KAFKA.start();
    }

    @DynamicPropertySource
    static void identityProvider(DynamicPropertyRegistry registry) {
        TestIdentityProvider.register(registry);
    }

    @LocalServerPort
    int port;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected JsonMapper json;

    protected ApiResponse post(String path, Object body) {
        return post(path, body, UUID.randomUUID().toString());
    }

    protected ApiResponse post(String path, Object body, String idempotencyKey) {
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

    protected ApiResponse get(String path) {
        return toApiResponse(client().get().uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + SERVICE_TOKEN)
                .retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class));
    }

    protected UUID openAccount(String type) {
        ApiResponse response = post("/v1/accounts", Map.of("type", type, "currency", CURRENCY));
        assertThat(response.status()).isEqualTo(201);
        return UUID.fromString(response.body().get("id").asString());
    }

    protected UUID openFundedAccount(long amount) {
        UUID system = openAccount("SYSTEM");
        UUID account = openAccount("CUSTOMER");
        assertThat(transfer(system, account, amount).status()).isEqualTo(201);
        return account;
    }

    protected ApiResponse transfer(UUID debit, UUID credit, long amount) {
        return post("/v1/ledger-transactions", Map.of(
                "debitAccountId", debit,
                "creditAccountId", credit,
                "amount", amount,
                "currency", CURRENCY));
    }

    protected ApiResponse createHold(UUID account, long amount) {
        return post("/v1/holds", Map.of("accountId", account, "amount", amount, "currency", CURRENCY));
    }

    protected JsonNode account(UUID id) {
        ApiResponse response = get("/v1/accounts/" + id);
        assertThat(response.status()).isEqualTo(200);
        return response.body();
    }

    protected <T> List<T> runInParallel(List<Callable<T>> tasks) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            List<Future<T>> futures = pool.invokeAll(tasks);
            List<T> results = new java.util.ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    protected void assertLedgerIsBalanced() {
        List<Long> nonZeroCurrencyTotals = jdbc.sql("""
                        SELECT SUM(CASE direction WHEN 'CREDIT' THEN amount ELSE -amount END)
                        FROM entries
                        GROUP BY currency
                        HAVING SUM(CASE direction WHEN 'CREDIT' THEN amount ELSE -amount END) <> 0
                        """)
                .query(Long.class)
                .list();
        assertThat(nonZeroCurrencyTotals).isEmpty();

        List<UUID> accountsNotMatchingEntries = jdbc.sql("""
                        SELECT a.id
                        FROM accounts a
                        LEFT JOIN entries e ON e.account_id = a.id
                        GROUP BY a.id, a.balance
                        HAVING a.balance <> COALESCE(SUM(CASE e.direction WHEN 'CREDIT' THEN e.amount ELSE -e.amount END), 0)
                        """)
                .query(UUID.class)
                .list();
        assertThat(accountsNotMatchingEntries).isEmpty();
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
