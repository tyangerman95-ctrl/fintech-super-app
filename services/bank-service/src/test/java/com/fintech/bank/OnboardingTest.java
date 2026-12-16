package com.fintech.bank;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OnboardingTest extends BankIntegrationTest {

    @Test
    void onboardsUserAsBankClient() {
        User user = newUser();

        ApiResponse created = postJson(user, "/v1/clients",
                Map.of("phone", user.phone(), "firstName", "Alice", "lastName", "Smith"));

        assertThat(created.status()).isEqualTo(201);
        ApiResponse current = getJson(user, "/v1/clients/me");
        assertThat(current.status()).isEqualTo(200);
        assertThat(current.body().get("id").asString()).isEqualTo(created.body().get("id").asString());
        assertThat(current.body().get("phone").asString()).isEqualTo(user.phone());
        assertThat(jdbc.sql("SELECT actor_id FROM clients WHERE user_id = :userId").param("userId", user.id())
                .query(String.class).single()).isEqualTo(user.id());
    }

    @Test
    void repeatedRequestWithSameKeyReturnsSameClient() {
        User user = newUser();
        Map<String, String> request = Map.of("phone", user.phone(), "firstName", "Alice", "lastName", "Smith");
        String key = UUID.randomUUID().toString();

        ApiResponse first = postJson(user, "/v1/clients", request, key);
        ApiResponse second = postJson(user, "/v1/clients", request, key);

        assertThat(second.status()).isEqualTo(201);
        assertThat(second.body()).isEqualTo(first.body());
    }

    @Test
    void sameKeyFromAnotherUserIsIndependent() {
        User alice = newUser();
        User bob = newUser();
        String key = "shared-key";

        assertThat(postJson(alice, "/v1/clients", Map.of("phone", alice.phone(), "firstName", "Alice",
                "lastName", "Smith"), key).status()).isEqualTo(201);
        ApiResponse bobs = postJson(bob, "/v1/clients", Map.of("phone", bob.phone(), "firstName", "Bob",
                "lastName", "Brown"), key);

        assertThat(bobs.status()).isEqualTo(201);
        assertThat(bobs.body().get("firstName").asString()).isEqualTo("Bob");
    }

    @Test
    void rejectsSecondOnboardingAndTakenPhone() {
        User alice = onboarded("Alice", "Smith");
        User bob = newUser();

        assertThat(postJson(alice, "/v1/clients", Map.of("phone", randomPhone(), "firstName", "Alice",
                "lastName", "Smith")).status()).isEqualTo(409);
        assertThat(postJson(bob, "/v1/clients", Map.of("phone", alice.phone(), "firstName", "Bob",
                "lastName", "Brown")).status()).isEqualTo(409);
    }

    @Test
    void validatesRequest() {
        User user = newUser();

        assertThat(postJson(user, "/v1/clients", Map.of("phone", "87011234567", "firstName", "Alice",
                "lastName", "Smith")).status()).isEqualTo(400);
        assertThat(postJson(user, "/v1/clients", Map.of("phone", user.phone(), "firstName", " ",
                "lastName", "Smith")).status()).isEqualTo(400);
        assertThat(postJson(user, "/v1/clients", Map.of("phone", user.phone(), "firstName", "Alice",
                "lastName", "Smith"), null).status()).isEqualTo(400);
    }

    @Test
    void bankingRequiresOnboarding() {
        User user = newUser();

        ApiResponse current = getJson(user, "/v1/clients/me");
        assertThat(current.status()).isEqualTo(403);
        assertThat(current.body().get("code").asString()).isEqualTo("ONBOARDING_REQUIRED");
        assertThat(getJson(user, "/v1/accounts").status()).isEqualTo(403);
        assertThat(postJson(user, "/v1/accounts", Map.of("currency", CURRENCY)).status()).isEqualTo(403);
    }
}
