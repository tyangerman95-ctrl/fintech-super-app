package com.fintech.gateway.session;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.client.ClientAuthorizationException;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import org.springframework.web.server.WebSession;
import reactor.core.publisher.Mono;

public class SessionTokenWebFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger(SessionTokenWebFilter.class);
    private static final String API_PREFIX = "/api/";

    private final ReactiveOAuth2AuthorizedClientManager authorizedClients;
    private final ReactiveJwtDecoder jwtDecoder;

    public SessionTokenWebFilter(ReactiveOAuth2AuthorizedClientManager authorizedClients,
            ReactiveJwtDecoder jwtDecoder) {
        this.authorizedClients = authorizedClients;
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!exchange.getRequest().getPath().value().startsWith(API_PREFIX)) {
            return chain.filter(exchange);
        }
        return ReactiveSecurityContextHolder.getContext()
                .mapNotNull(SecurityContext::getAuthentication)
                .filter(OAuth2AuthenticationToken.class::isInstance)
                .cast(OAuth2AuthenticationToken.class)
                .flatMap(signedIn -> resolveToken(exchange, signedIn))
                .defaultIfEmpty(TokenResolution.ANONYMOUS)
                .flatMap(resolution -> proceed(exchange, chain, resolution));
    }

    private Mono<TokenResolution> resolveToken(ServerWebExchange exchange, OAuth2AuthenticationToken signedIn) {
        OAuth2AuthorizeRequest request = OAuth2AuthorizeRequest
                .withClientRegistrationId(signedIn.getAuthorizedClientRegistrationId())
                .principal(signedIn)
                .attribute(ServerWebExchange.class.getName(), exchange)
                .build();
        return authorizedClients.authorize(request)
                .flatMap(client -> jwtDecoder.decode(client.getAccessToken().getTokenValue()))
                .map(TokenResolution::valid)
                .switchIfEmpty(Mono.just(TokenResolution.ENDED))
                .onErrorResume(SessionTokenWebFilter::sessionEnded, e -> Mono.just(TokenResolution.ENDED))
                .onErrorResume(e -> {
                    log.warn("Cannot obtain the access token of a web session", e);
                    return Mono.just(TokenResolution.UNAVAILABLE);
                });
    }

    private static boolean sessionEnded(Throwable error) {
        return error instanceof ClientAuthorizationRequiredException
                || error instanceof BadJwtException
                || error instanceof ClientAuthorizationException e
                && OAuth2ErrorCodes.INVALID_GRANT.equals(e.getError().getErrorCode());
    }

    private static Mono<Void> proceed(ServerWebExchange exchange, WebFilterChain chain, TokenResolution resolution) {
        return switch (resolution.state()) {
            case ANONYMOUS -> chain.filter(exchange);
            case ENDED -> exchange.getSession()
                    .flatMap(WebSession::invalidate)
                    .then(respond(exchange, HttpStatus.UNAUTHORIZED));
            case UNAVAILABLE -> respond(exchange, HttpStatus.SERVICE_UNAVAILABLE);
            case VALID -> forward(exchange, chain, resolution.token());
        };
    }

    private static Mono<Void> forward(ServerWebExchange exchange, WebFilterChain chain, Jwt token) {
        ServerWebExchange authorized = exchange.mutate()
                .request(request -> request.headers(headers -> headers.setBearerAuth(token.getTokenValue())))
                .build();
        return chain.filter(authorized)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(
                        new JwtAuthenticationToken(token, List.of())));
    }

    private static Mono<Void> respond(ServerWebExchange exchange, HttpStatus status) {
        return Mono.defer(() -> {
            exchange.getResponse().setStatusCode(status);
            return exchange.getResponse().setComplete();
        });
    }

    private record TokenResolution(State state, Jwt token) {

        static final TokenResolution ANONYMOUS = new TokenResolution(State.ANONYMOUS, null);
        static final TokenResolution ENDED = new TokenResolution(State.ENDED, null);
        static final TokenResolution UNAVAILABLE = new TokenResolution(State.UNAVAILABLE, null);

        static TokenResolution valid(Jwt token) {
            return new TokenResolution(State.VALID, token);
        }
    }

    private enum State {
        ANONYMOUS,
        VALID,
        ENDED,
        UNAVAILABLE
    }
}
