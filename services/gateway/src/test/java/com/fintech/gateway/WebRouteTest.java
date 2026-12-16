package com.fintech.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.fintech.security.test.TestIdentityProvider;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WebRouteTest extends GatewayIntegrationTest {

    private Browser browser;

    @BeforeEach
    void publishSite() {
        browser = new Browser(port);
        WEB.stubFor(get(anyUrl()).willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "text/html")
                .withHeader("Cache-Control", "public, max-age=31536000, immutable")
                .withHeader("Content-Security-Policy", "default-src 'none'")
                .withBody("<div id=\"app\"></div>")));
    }

    @Test
    void servesTheSiteToEveryone() {
        HttpResponse<String> page = browser.get("/accounts/1");

        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("app");
        assertThat(page.headers().firstValue("Content-Security-Policy")).hasValue("default-src 'none'");
        assertThat(page.headers().allValues("Cache-Control")).containsExactly("public, max-age=31536000, immutable");
        assertThat(browser.cookie("XSRF-TOKEN")).isNotBlank();
    }

    @Test
    void neverSendsCredentialsToTheSiteContainer() {
        browser.setCookie("SESSION", UUID.randomUUID().toString());
        browser.get("/");
        browser.get("/", "Authorization", "Bearer " + TestIdentityProvider.userToken("user-1", "fintech-api"));

        WEB.verify(2, getRequestedFor(urlEqualTo("/")));
        WEB.verify(0, getRequestedFor(urlEqualTo("/"))
                .withHeader("Cookie", matching(".*")));
        WEB.verify(0, getRequestedFor(urlEqualTo("/"))
                .withHeader("Authorization", matching(".*")));
    }

    @Test
    void loadingTheSiteIsNotRateLimited() {
        for (int file = 0; file < 30; file++) {
            assertThat(browser.get("/assets/" + file + ".js").statusCode()).isEqualTo(200);
        }
    }

    @Test
    void apiAndInternalEndpointsNeverFallThroughToTheSite() {
        assertThat(browser.get("/api/unknown").statusCode()).isEqualTo(401);
        assertThat(browser.get("/actuator/env").statusCode()).isEqualTo(401);
        assertThat(browser.post("/", "X-XSRF-TOKEN", "wrong").statusCode()).isEqualTo(403);

        WEB.verify(0, getRequestedFor(anyUrl()));
    }
}
