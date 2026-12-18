package com.fintech.assistant;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.fintech.security.test.TestIdentityProvider;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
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
                "assistant.model.api-key=test-key",
                "assistant.model.call-timeout=PT1S",
                "assistant.model.answer-timeout=PT3S",
                "assistant.daily-limit=4",
                "resilience4j.retry.instances.gemini.wait-duration=10ms",
                "resilience4j.retry.configs.default.wait-duration=10ms"
        })
public abstract class AssistantIntegrationTest {

    protected static final String TOKEN_PATH = "/realms/fintech/protocol/openid-connect/token";
    protected static final String GEMINI_PATH = "/v1beta/models/gemini-3.5-flash-lite:generateContent";
    protected static final UUID ACCOUNT = UUID.fromString("01a26ec9-0000-7000-8000-00000000ab12");

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    protected static final WireMockServer GEMINI = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer BANK = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer MARKETPLACE = new WireMockServer(wireMockConfig().dynamicPort());
    protected static final WireMockServer KEYCLOAK = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        POSTGRES.start();
        GEMINI.start();
        BANK.start();
        MARKETPLACE.start();
        KEYCLOAK.start();
    }

    @DynamicPropertySource
    static void dependencies(DynamicPropertyRegistry registry) {
        registry.add("assistant.model.url", GEMINI::baseUrl);
        registry.add("bank-service.url", BANK::baseUrl);
        registry.add("marketplace-service.url", MARKETPLACE::baseUrl);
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
        List.of(GEMINI, BANK, MARKETPLACE, KEYCLOAK).forEach(WireMockServer::resetAll);
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    protected static User newUser() {
        String id = UUID.randomUUID().toString();
        User user = new User(id, TestIdentityProvider.userToken(id, "fintech-api", "assistant-service"));
        stubExchange(user, "bank-service");
        stubExchange(user, "marketplace-service");
        return user;
    }

    private static void stubExchange(User user, String service) {
        KEYCLOAK.stubFor(post(urlEqualTo(TOKEN_PATH))
                .withRequestBody(containing("subject_token=" + user.token()))
                .withRequestBody(containing("audience=" + service))
                .willReturn(json(200, """
                        {"access_token":"%s","token_type":"Bearer","expires_in":300,
                         "issued_token_type":"urn:ietf:params:oauth:token-type:access_token"}
                        """.formatted(exchanged(user, service)))));
    }

    protected static String exchanged(User user, String service) {
        return service + "-token-of-" + user.id();
    }

    protected static void stubOneAccount(User user) {
        stubBank(user, "/v1/accounts", """
                [{"id":"%s","currency":"KZT","balance":1250050,"availableBalance":1200000,
                  "openedAt":"2026-12-01T10:00:00Z"}]""".formatted(ACCOUNT));
    }

    protected static void stubBank(User user, String path, String body) {
        BANK.stubFor(get(urlPathEqualTo(path))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + exchanged(user, "bank-service")))
                .willReturn(json(200, body)));
    }

    protected static void stubOrders(User user, String body) {
        MARKETPLACE.stubFor(get(urlPathEqualTo("/v1/orders"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + exchanged(user, "marketplace-service")))
                .willReturn(json(200, body)));
    }

    protected static void geminiAnswers(ResponseDefinitionBuilder... answers) {
        GEMINI.resetMappings();
        GEMINI.resetScenarios();
        String state = Scenario.STARTED;
        for (int i = 0; i < answers.length; i++) {
            String next = i == answers.length - 1 ? state : "answer-" + (i + 1);
            GEMINI.stubFor(post(urlEqualTo(GEMINI_PATH)).inScenario("gemini")
                    .whenScenarioStateIs(state)
                    .willSetStateTo(next)
                    .willReturn(answers[i]));
            state = next;
        }
    }

    protected static ResponseDefinitionBuilder text(String text) {
        return json(200, """
                {"candidates":[{"content":{"role":"model","parts":[{"text":"%s"}]},"finishReason":"STOP"}],
                 "usageMetadata":{"promptTokenCount":10,"candidatesTokenCount":5,"totalTokenCount":15}}
                """.formatted(text));
    }

    protected static ResponseDefinitionBuilder functionCall(String name, String arguments) {
        return json(200, """
                {"candidates":[{"content":{"role":"model","parts":[
                    {"functionCall":{"name":"%s","args":%s},"thoughtSignature":"c2lnbmF0dXJl"}]},
                  "finishReason":"STOP"}],
                 "usageMetadata":{"promptTokenCount":10,"candidatesTokenCount":5,"totalTokenCount":15}}
                """.formatted(name, arguments));
    }

    protected static ResponseDefinitionBuilder json(int status, String body) {
        return aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body);
    }

    protected static List<String> sentToGemini() {
        return GEMINI.getAllServeEvents().reversed().stream()
                .map(ServeEvent::getRequest)
                .map(request -> request.getBodyAsString())
                .toList();
    }

    protected JsonNode functionResult(int request) {
        JsonNode contents = json.readTree(sentToGemini().get(request)).get("contents");
        return contents.get(contents.size() - 1).get("parts").get(0).get("functionResponse").get("response");
    }

    protected ApiResponse ask(User user, String text) {
        return ask(user, text, UUID.randomUUID().toString());
    }

    protected ApiResponse ask(User user, String text, String key) {
        return exchange(HttpMethod.POST, user, "/v1/questions", Map.of("text", text, "language", "ru"),
                "Idempotency-Key", key);
    }

    protected ApiResponse getJson(User user, String path) {
        return exchange(HttpMethod.GET, user, path, null);
    }

    protected int questionsLeft(User user) {
        return getJson(user, "/v1/status").body().get("questionsLeftToday").asInt();
    }

    protected ApiResponse exchange(HttpMethod method, User user, String path, Object body,
            String... namesAndValues) {
        RestClient.RequestBodySpec request = client().method(method).uri(path);
        if (user != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token());
        }
        for (int i = 0; i < namesAndValues.length; i += 2) {
            request.header(namesAndValues[i], namesAndValues[i + 1]);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        ResponseEntity<String> entity = request.retrieve().onStatus(status -> true, (req, res) -> {
        }).toEntity(String.class);
        String content = entity.getBody();
        return new ApiResponse(entity.getStatusCode().value(),
                content == null || content.isBlank() ? null : json.readTree(content));
    }

    private RestClient client() {
        return RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
    }

    protected record User(String id, String token) {
    }

    protected record ApiResponse(int status, JsonNode body) {

        String code() {
            return body.path("code").asString("none: " + body);
        }

        String answer() {
            return body.path("answer").asString("none: " + body);
        }
    }
}
