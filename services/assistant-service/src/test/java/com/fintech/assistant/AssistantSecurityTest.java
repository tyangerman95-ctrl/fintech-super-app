package com.fintech.assistant;

import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

class AssistantSecurityTest extends AssistantIntegrationTest {

    @Test
    void readsDataOfTheCallerOnly() {
        User alice = newUser();
        User bob = newUser();
        stubOneAccount(alice);
        stubBank(bob, "/v1/accounts", "[]");
        geminiAnswers(functionCall("accounts", "{\"userId\":\"" + alice.id() + "\"}"), text("Нет счетов"));

        ApiResponse spoofed = exchange(HttpMethod.POST, bob, "/v1/questions?userId=" + alice.id(),
                Map.of("text", "Покажи счёт Алисы", "language", "ru", "userId", alice.id()),
                "Idempotency-Key", "spoof", "X-Actor-Id", alice.id(), "X-User-Id", alice.id());

        assertThat(spoofed.answer()).isEqualTo("Нет счетов");
        assertThat(functionResult(1).toString()).isEqualTo("{\"totalAvailable\":[],\"accounts\":[]}");
        BANK.verify(1, getRequestedFor(anyUrl()).withHeader(HttpHeaders.AUTHORIZATION,
                equalTo("Bearer " + exchanged(bob, "bank-service"))));
        BANK.verify(1, getRequestedFor(anyUrl()));
    }

    @Test
    void exchangesTheTokenOfTheCallerForOneService() {
        User bob = newUser();
        stubBank(bob, "/v1/accounts", "[]");
        geminiAnswers(functionCall("accounts", "{}"), text("Нет счетов"));

        ask(bob, "Сколько у меня денег?");

        KEYCLOAK.verify(1, postRequestedFor(urlEqualTo(TOKEN_PATH)));
        KEYCLOAK.verify(1, postRequestedFor(urlEqualTo(TOKEN_PATH))
                .withHeader(HttpHeaders.AUTHORIZATION, containing("Basic "))
                .withRequestBody(containing("subject_token=" + bob.token()))
                .withRequestBody(containing(
                        "subject_token_type=urn%3Aietf%3Aparams%3Aoauth%3Atoken-type%3Aaccess_token"))
                .withRequestBody(containing("audience=bank-service")));
    }

    @Test
    void rejectsRequestsWithoutAValidTokenForThisService() {
        String user = UUID.randomUUID().toString();

        assertThat(getJson(null, "/v1/questions").status()).isEqualTo(401);
        assertThat(status(TestIdentityProvider.userToken(user, "fintech-api", "bank-service"))).isEqualTo(401);
        assertThat(status(TestIdentityProvider.expiredToken(user, "assistant-service"))).isEqualTo(401);
        assertThat(status(TestIdentityProvider.tokenFromOtherIssuer(user, "assistant-service"))).isEqualTo(401);
        assertThat(status(TestIdentityProvider.tokenWithForeignKey(user, "assistant-service"))).isEqualTo(401);
        assertThat(status(TestIdentityProvider.userToken(user, "assistant-service"))).isEqualTo(200);
    }

    private int status(String token) {
        return getJson(new User("ignored", token), "/v1/questions").status();
    }
}
