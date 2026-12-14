package com.fintech.notification;

import com.fintech.notification.delivery.ChannelSender;
import com.fintech.security.test.TestIdentityProvider;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.client.RestClient;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "management.tracing.export.enabled=false",
                "notification.events.retry-initial-interval=PT0.1S",
                "notification.events.retry-max-interval=PT0.5S",
                "notification.delivery.interval=PT0.1S",
                "notification.delivery.initial-backoff=PT0.1S",
                "notification.delivery.max-backoff=PT0.2S",
                "notification.delivery.max-attempts=3"
        })
public abstract class NotificationIntegrationTest {

    protected static final String TOPIC = "notification.requested.v1";

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @ServiceConnection
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    static {
        POSTGRES.start();
        KAFKA.start();
    }

    @DynamicPropertySource
    static void dependencies(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.read.jdbc-url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.read.username", POSTGRES::getUsername);
        registry.add("spring.datasource.read.password", POSTGRES::getPassword);
        TestIdentityProvider.register(registry);
    }

    @LocalServerPort
    int port;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected JsonMapper json;

    @MockitoSpyBean(name = "smsSender")
    protected ChannelSender smsSender;

    protected static User newUser() {
        String id = UUID.randomUUID().toString();
        return new User(id, TestIdentityProvider.userToken(id, "fintech-api", "notification-service"));
    }

    protected Map<String, Object> request(String key, User user, String template, Map<String, String> params,
            Map<String, Object> money) {
        Map<String, Object> request = new HashMap<>();
        request.put("idempotencyKey", key);
        request.put("userId", user.id());
        request.put("template", template);
        request.put("params", params);
        request.put("money", money);
        return request;
    }

    protected static Map<String, Object> amount(long value, String currency) {
        return Map.of("amount", Map.of("value", value, "currency", currency));
    }

    protected void publishRequest(String key, Map<String, Object> payload) {
        publish(key, json.writeValueAsString(Map.of(
                "eventId", UUID.randomUUID().toString(),
                "type", "NotificationRequested",
                "version", 1,
                "occurredAt", Instant.now().toString(),
                "payload", payload)));
    }

    protected void publish(String key, String message) {
        Properties properties = new Properties();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        try (KafkaProducer<String, String> producer =
                     new KafkaProducer<>(properties, new StringSerializer(), new StringSerializer())) {
            producer.send(new ProducerRecord<>(TOPIC, key, message));
            producer.flush();
        }
    }

    protected ApiResponse getJson(User user, String path) {
        RestClient.RequestHeadersSpec<?> request = client().get().uri(path);
        if (user != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token());
        }
        return toApiResponse(request.retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class));
    }

    protected ApiResponse putJson(User user, String path, Object body) {
        return toApiResponse(client().put().uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token())
                .body(body)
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

    protected JsonNode notifications(User user) {
        return getJson(user, "/v1/notifications").body().get("notifications");
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    private ApiResponse toApiResponse(ResponseEntity<String> entity) {
        String body = entity.getBody();
        return new ApiResponse(entity.getStatusCode().value(),
                body == null || body.isBlank() ? null : json.readTree(body));
    }

    protected record User(String id, String token) {
    }

    protected record ApiResponse(int status, JsonNode body) {
    }
}
