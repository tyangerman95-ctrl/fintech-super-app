package com.fintech.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fintech.security.test.TestIdentityProvider;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

class NotificationSecurityTest extends NotificationIntegrationTest {

    @Test
    void identifiesTheUserOnlyByTheTokenSubject() {
        User alice = newUser();
        User bob = newUser();
        publishRequest(alice.id(), request("key-" + UUID.randomUUID(), alice, "bank.transfer.sent",
                Map.of("recipientName", "Bob B."), amount(100, "KZT")));
        await().atMost(Duration.ofSeconds(15)).until(() -> notifications(alice).size() == 1);

        ApiResponse spoofed = getWithHeaders("/v1/notifications?userId=" + alice.id(),
                HttpHeaders.AUTHORIZATION, "Bearer " + bob.token(),
                "X-User-Id", alice.id(),
                "X-Actor-Id", alice.id());

        assertThat(spoofed.status()).isEqualTo(200);
        assertThat(spoofed.body().get("notifications")).isEmpty();
    }

    @Test
    void preferencesChangeOnlyForTheTokenSubject() {
        User alice = newUser();
        User bob = newUser();

        ApiResponse updated = putJson(bob, "/v1/preferences",
                Map.of("userId", alice.id(), "locale", "en", "channels", List.of("SMS")));

        assertThat(updated.status()).isEqualTo(200);
        assertThat(getJson(bob, "/v1/preferences").body().get("locale").asString()).isEqualTo("en");
        assertThat(getJson(alice, "/v1/preferences").body().get("locale").asString()).isEqualTo("ru");
    }

    @Test
    void rejectsRequestsWithoutAValidTokenForThisService() {
        String user = UUID.randomUUID().toString();

        assertThat(getWithHeaders("/v1/notifications", "X-User-Id", user).status()).isEqualTo(401);
        assertThat(status(TestIdentityProvider.userToken(user, "fintech-api", "bank-service"))).isEqualTo(401);
        assertThat(status(TestIdentityProvider.expiredToken(user, "notification-service"))).isEqualTo(401);
        assertThat(status(TestIdentityProvider.tokenFromOtherIssuer(user, "notification-service"))).isEqualTo(401);
        assertThat(status(TestIdentityProvider.tokenWithForeignKey(user, "notification-service"))).isEqualTo(401);
        assertThat(status(TestIdentityProvider.userToken(user, "notification-service"))).isEqualTo(200);
    }

    private int status(String token) {
        return getWithHeaders("/v1/notifications", HttpHeaders.AUTHORIZATION, "Bearer " + token).status();
    }
}
