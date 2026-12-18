package com.fintech.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.util.UriComponentsBuilder;

class BrowserSessionTest extends GatewayIntegrationTest {

    private static final String[] ALL_SERVICES =
            {"fintech-api", "bank-service", "notification-service", "marketplace-service", "assistant-service"};
    private static final Duration FRESH = Duration.ofMinutes(5);
    private static final Duration ABOUT_TO_EXPIRE = Duration.ofSeconds(20);

    private final String user = UUID.randomUUID().toString();
    private Browser browser;

    @BeforeEach
    void openBrowser() {
        browser = new Browser(port);
        BANK.stubFor(post(urlEqualTo("/v1/accounts")).willReturn(aResponse().withStatus(201)));
    }

    @Test
    void sendsTheUserToKeycloakWithProofKeyAndState() {
        HttpResponse<String> response = browser.get("/oauth2/authorization/keycloak");

        URI location = location(response);
        Map<String, String> query = query(location);
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(location.toString()).startsWith(TestIdentityProvider.ISSUER + "/protocol/openid-connect/auth?");
        assertThat(query).containsEntry("client_id", "fintech-web")
                .containsEntry("response_type", "code")
                .containsEntry("code_challenge_method", "S256")
                .containsEntry("redirect_uri", "http://localhost:" + port + "/login/oauth2/code/keycloak")
                .containsKeys("state", "nonce", "code_challenge");
    }

    @Test
    void alwaysAsksForThePasswordInTheLanguageOfTheSite() {
        Map<String, String> kazakh = query(location(browser.get("/oauth2/authorization/keycloak?ui_locales=kk")));
        Map<String, String> unknown = query(location(browser.get("/oauth2/authorization/keycloak?ui_locales=xx")));

        assertThat(kazakh).containsEntry("prompt", "login").containsEntry("ui_locales", "kk");
        assertThat(unknown).containsEntry("prompt", "login").doesNotContainKey("ui_locales");
    }

    @Test
    void opensTheRegistrationAndNoOtherPrompt() {
        Map<String, String> registration = query(location(browser.get("/oauth2/authorization/keycloak?prompt=create")));
        Map<String, String> silent = query(location(browser.get("/oauth2/authorization/keycloak?prompt=none")));

        assertThat(registration).containsEntry("prompt", "create");
        assertThat(silent).containsEntry("prompt", "login");
    }

    @Test
    void keepsTokensOnTheServerAndForwardsThemToServices() {
        String token = TestIdentityProvider.userToken(user, FRESH, ALL_SERVICES);

        HttpResponse<String> callback = signIn(token);
        HttpResponse<String> me = browser.get("/api/bank/v1/me", "X-Actor-Id", "spoofed");

        assertThat(callback.statusCode()).isEqualTo(302);
        assertThat(location(callback)).hasToString("/");
        assertThat(callback.headers().allValues("Set-Cookie"))
                .filteredOn(cookie -> cookie.startsWith("SESSION="))
                .singleElement().asString().containsIgnoringCase("HttpOnly").contains("SameSite=Lax");
        assertThat(callback.headers().map().toString()).doesNotContain(token);
        assertThat(me.statusCode()).isEqualTo(200);
        BANK.verify(1, getRequestedFor(urlEqualTo("/v1/me"))
                .withHeader("Authorization", equalTo("Bearer " + token))
                .withHeader("Cookie", absent())
                .withHeader("X-Actor-Id", absent()));
    }

    @Test
    void changesTheSessionIdAtSignIn() {
        browser.get("/oauth2/authorization/keycloak");
        String beforeSignIn = browser.cookie("SESSION");

        signIn(TestIdentityProvider.userToken(user, FRESH, ALL_SERVICES));

        assertThat(browser.cookie("SESSION")).isNotNull().isNotEqualTo(beforeSignIn);
    }

    @Test
    void rejectsUnknownSessionWithoutRedirect() {
        browser.setCookie("SESSION", UUID.randomUUID().toString());

        HttpResponse<String> response = browser.get("/api/bank/v1/me");

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("Location")).isEmpty();
        BANK.verify(0, getRequestedFor(anyUrl()));
    }

    @Test
    void rejectsForgedCallback() {
        HttpResponse<String> response = browser.get("/login/oauth2/code/keycloak?code=stolen&state=forged");

        assertThat(location(response)).hasToString("/?sign-in=failed");
        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(401);
        IDENTITY.verify(0, postRequestedFor(anyUrl()));
    }

    @Test
    void changesStateOnlyWithCsrfToken() {
        signIn(TestIdentityProvider.userToken(user, FRESH, ALL_SERVICES));
        browser.get("/api/bank/v1/me");

        assertThat(browser.post("/api/bank/v1/accounts").statusCode()).isEqualTo(403);
        assertThat(browser.post("/api/bank/v1/accounts", "X-XSRF-TOKEN", "guess").statusCode()).isEqualTo(403);
        BANK.verify(0, postRequestedFor(anyUrl()));

        assertThat(browser.post("/api/bank/v1/accounts", "X-XSRF-TOKEN", browser.cookie("XSRF-TOKEN")).statusCode())
                .isEqualTo(201);
    }

    @Test
    void checksTheAudienceOfTheTokenInTheSession() {
        signIn(TestIdentityProvider.userToken(user, FRESH, "fintech-api", "bank-service"));

        assertThat(browser.get("/api/notifications/v1/notifications").statusCode()).isEqualTo(403);
        assertThat(browser.get("/api/unknown/v1/anything").statusCode()).isEqualTo(403);
        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(200);
        NOTIFICATIONS.verify(0, getRequestedFor(anyUrl()));
    }

    @Test
    void endsTheSessionWhenItsTokenIsNotMeantForTheGateway() {
        signIn(TestIdentityProvider.userToken(user, FRESH, "bank-service"));

        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(401);
        BANK.verify(0, getRequestedFor(anyUrl()));
    }

    @Test
    void renewsTheTokenBeforeItExpires() {
        signIn(TestIdentityProvider.userToken(user, ABOUT_TO_EXPIRE, ALL_SERVICES));
        String renewed = TestIdentityProvider.userToken(user, FRESH, ALL_SERVICES);
        IDENTITY.resetAll();
        IDENTITY.stubFor(post(urlEqualTo("/token")).willReturn(json(200, """
                {"access_token":"%s","token_type":"Bearer","expires_in":300,"refresh_token":"second"}
                """.formatted(renewed))));

        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(200);
        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(200);

        IDENTITY.verify(1, postRequestedFor(urlEqualTo("/token"))
                .withRequestBody(containing("grant_type=refresh_token"))
                .withRequestBody(containing("refresh_token=first")));
        BANK.verify(2, getRequestedFor(urlEqualTo("/v1/me"))
                .withHeader("Authorization", equalTo("Bearer " + renewed)));
    }

    @Test
    void endsTheSessionWhenKeycloakRefusesToRenewTheToken() {
        signIn(TestIdentityProvider.userToken(user, ABOUT_TO_EXPIRE, ALL_SERVICES));
        IDENTITY.resetAll();
        IDENTITY.stubFor(post(urlEqualTo("/token")).willReturn(json(400, "{\"error\":\"invalid_grant\"}")));

        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(401);
        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(401);
        IDENTITY.verify(1, postRequestedFor(urlEqualTo("/token")));
    }

    @Test
    void keepsTheSessionWhenKeycloakIsTemporarilyUnavailable() {
        signIn(TestIdentityProvider.userToken(user, ABOUT_TO_EXPIRE, ALL_SERVICES));
        IDENTITY.resetAll();
        IDENTITY.stubFor(post(urlEqualTo("/token")).willReturn(aResponse().withStatus(503)));
        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(503);

        IDENTITY.resetAll();
        IDENTITY.stubFor(post(urlEqualTo("/token")).willReturn(json(200, """
                {"access_token":"%s","token_type":"Bearer","expires_in":300,"refresh_token":"second"}
                """.formatted(TestIdentityProvider.userToken(user, FRESH, ALL_SERVICES)))));
        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(200);
    }

    @Test
    void signsOutHereAndInKeycloak() {
        signIn(TestIdentityProvider.userToken(user, FRESH, ALL_SERVICES));
        browser.get("/api/bank/v1/me");
        String session = browser.cookie("SESSION");

        assertThat(browser.postForm("/logout", "").statusCode()).isEqualTo(403);
        HttpResponse<String> response = browser.postForm("/logout", "_csrf=" + browser.cookie("XSRF-TOKEN"));

        URI location = location(response);
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(location.toString()).startsWith(TestIdentityProvider.ISSUER + "/protocol/openid-connect/logout?");
        assertThat(query(location)).containsKey("id_token_hint")
                .containsEntry("post_logout_redirect_uri", "http://localhost:" + port + "/");
        browser.setCookie("SESSION", session);
        assertThat(browser.get("/api/bank/v1/me").statusCode()).isEqualTo(401);
    }

    @Test
    void bearerTokenWinsOverTheSessionAndNeedsNoCsrfToken() {
        signIn(TestIdentityProvider.userToken(user, FRESH, ALL_SERVICES));
        String script = TestIdentityProvider.userToken(UUID.randomUUID().toString(), "fintech-api", "bank-service");

        assertThat(browser.post("/api/bank/v1/accounts", "Authorization", "Bearer " + script).statusCode())
                .isEqualTo(201);
        assertThat(browser.get("/api/bank/v1/me", "Authorization", "Bearer broken").statusCode()).isEqualTo(401);

        BANK.verify(1, postRequestedFor(urlEqualTo("/v1/accounts"))
                .withHeader("Authorization", equalTo("Bearer " + script)));
        BANK.verify(0, getRequestedFor(anyUrl()));
    }

    private HttpResponse<String> signIn(String accessToken) {
        Map<String, String> request = query(location(browser.get("/oauth2/authorization/keycloak")));
        IDENTITY.stubFor(post(urlEqualTo("/token"))
                .withRequestBody(containing("grant_type=authorization_code"))
                .withRequestBody(containing("code_verifier="))
                .willReturn(json(200, """
                        {"access_token":"%s","token_type":"Bearer","expires_in":%d,"refresh_token":"first","id_token":"%s"}
                        """.formatted(accessToken, secondsLeft(accessToken),
                        TestIdentityProvider.idToken(user, "fintech-web", request.get("nonce"))))));
        return browser.get("/login/oauth2/code/keycloak?code=code&state=" + request.get("state"));
    }

    private static long secondsLeft(String token) {
        try {
            return Duration.between(Instant.now(),
                    SignedJWT.parse(token).getJWTClaimsSet().getExpirationTime().toInstant())
                    .toSeconds();
        } catch (ParseException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static ResponseDefinitionBuilder json(int status, String body) {
        return aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body);
    }

    private static URI location(HttpResponse<String> response) {
        return URI.create(response.headers().firstValue("Location").orElseThrow());
    }

    private static Map<String, String> query(URI location) {
        return UriComponentsBuilder.fromUriString(URLDecoder.decode(location.toString(),
                StandardCharsets.UTF_8)).build().getQueryParams().toSingleValueMap();
    }
}
