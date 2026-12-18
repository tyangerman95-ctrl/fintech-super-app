package com.fintech.gateway.security;

import com.fintech.gateway.session.CsrfCookieWebFilter;
import com.fintech.gateway.session.SessionTokenWebFilter;
import com.fintech.gateway.session.SignInRequestResolver;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity.AuthorizeExchangeSpec;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.oidc.web.server.logout.OidcClientInitiatedServerLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint;
import org.springframework.security.web.server.authentication.RedirectServerAuthenticationFailureHandler;
import org.springframework.security.web.server.authentication.RedirectServerAuthenticationSuccessHandler;
import org.springframework.security.web.server.authentication.logout.DelegatingServerLogoutHandler;
import org.springframework.security.web.server.authentication.logout.SecurityContextServerLogoutHandler;
import org.springframework.security.web.server.authentication.logout.WebSessionServerLogoutHandler;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.server.savedrequest.NoOpServerRequestCache;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher.MatchResult;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    private static final String BEARER_PREFIX = "Bearer ";

    @Bean
    @Order(1)
    SecurityWebFilterChain tokenSecurity(ServerHttpSecurity http) {
        return http
                .securityMatcher(bearerToken())
                .authorizeExchange(SecurityConfiguration::accessRules)
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()))
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .build();
    }

    @Bean
    @Order(2)
    SecurityWebFilterChain sessionSecurity(ServerHttpSecurity http,
            ReactiveClientRegistrationRepository clientRegistrations,
            ReactiveOAuth2AuthorizedClientManager authorizedClients,
            ReactiveJwtDecoder jwtDecoder,
            @Value("${server.reactive.session.cookie.secure}") boolean secureCookies) {
        return http
                .authorizeExchange(SecurityConfiguration::accessRules)
                .oauth2Login(login -> login
                        .authorizationRequestResolver(new SignInRequestResolver(clientRegistrations))
                        .authenticationSuccessHandler(signedIn())
                        .authenticationFailureHandler(new RedirectServerAuthenticationFailureHandler("/?sign-in=failed")))
                .logout(logout -> logout
                        .logoutHandler(new DelegatingServerLogoutHandler(new SecurityContextServerLogoutHandler(),
                                new WebSessionServerLogoutHandler()))
                        .logoutSuccessHandler(signedOut(clientRegistrations)))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfCookie(secureCookies))
                        .csrfTokenRequestHandler(new ServerCsrfTokenRequestAttributeHandler()))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusServerEntryPoint(HttpStatus.UNAUTHORIZED)))
                .requestCache(cache -> cache.requestCache(NoOpServerRequestCache.getInstance()))
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .addFilterAfter(new CsrfCookieWebFilter(), SecurityWebFiltersOrder.CSRF)
                .addFilterBefore(new SessionTokenWebFilter(authorizedClients, jwtDecoder),
                        SecurityWebFiltersOrder.EXCEPTION_TRANSLATION)
                .build();
    }

    private static void accessRules(AuthorizeExchangeSpec exchanges) {
        exchanges
                .pathMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                .pathMatchers("/api/*/swagger-ui.html", "/api/*/swagger-ui/**", "/api/*/v3/api-docs/**").permitAll()
                .pathMatchers("/api/bank/**").access(audience("bank-service"))
                .pathMatchers("/api/notifications/**").access(audience("notification-service"))
                .pathMatchers("/api/marketplace/**").access(audience("marketplace-service"))
                .pathMatchers("/api/assistant/**").access(audience("assistant-service"))
                .pathMatchers("/api/**", "/actuator/**").denyAll()
                .pathMatchers(HttpMethod.GET).permitAll()
                .pathMatchers(HttpMethod.HEAD).permitAll()
                .anyExchange().denyAll();
    }

    private static ServerWebExchangeMatcher bearerToken() {
        return exchange -> {
            String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            return authorization != null
                    && authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
                    ? MatchResult.match() : MatchResult.notMatch();
        };
    }

    private static ReactiveAuthorizationManager<AuthorizationContext> audience(String service) {
        return (authentication, context) -> authentication
                .filter(JwtAuthenticationToken.class::isInstance)
                .map(JwtAuthenticationToken.class::cast)
                .<AuthorizationResult>map(token -> new AuthorizationDecision(token.getToken().getAudience().contains(service)))
                .defaultIfEmpty(new AuthorizationDecision(false));
    }

    private static RedirectServerAuthenticationSuccessHandler signedIn() {
        RedirectServerAuthenticationSuccessHandler handler = new RedirectServerAuthenticationSuccessHandler("/");
        handler.setRequestCache(NoOpServerRequestCache.getInstance());
        return handler;
    }

    private static OidcClientInitiatedServerLogoutSuccessHandler signedOut(
            ReactiveClientRegistrationRepository clientRegistrations) {
        OidcClientInitiatedServerLogoutSuccessHandler handler =
                new OidcClientInitiatedServerLogoutSuccessHandler(clientRegistrations);
        handler.setPostLogoutRedirectUri("{baseUrl}/");
        handler.setLogoutSuccessUrl(URI.create("/"));
        return handler;
    }

    private static CookieServerCsrfTokenRepository csrfCookie(boolean secure) {
        CookieServerCsrfTokenRepository repository = CookieServerCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieCustomizer(cookie -> cookie.sameSite("Lax").secure(secure));
        return repository;
    }
}
