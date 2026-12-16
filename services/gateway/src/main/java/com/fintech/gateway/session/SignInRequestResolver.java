package com.fintech.gateway.session;

import java.util.Set;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.server.DefaultServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.server.ServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

public class SignInRequestResolver implements ServerOAuth2AuthorizationRequestResolver {

    private static final String PROMPT_PARAMETER = "prompt";
    private static final String SIGN_IN = "login";
    private static final String REGISTRATION = "create";
    private static final String LOCALE_PARAMETER = "ui_locales";
    private static final Set<String> LOCALES = Set.of("ru", "kk", "en");

    private final ServerOAuth2AuthorizationRequestResolver resolver;

    public SignInRequestResolver(ReactiveClientRegistrationRepository clientRegistrations) {
        this.resolver = new DefaultServerOAuth2AuthorizationRequestResolver(clientRegistrations);
    }

    @Override
    public Mono<OAuth2AuthorizationRequest> resolve(ServerWebExchange exchange) {
        return resolver.resolve(exchange).map(request -> customize(request, exchange));
    }

    @Override
    public Mono<OAuth2AuthorizationRequest> resolve(ServerWebExchange exchange, String clientRegistrationId) {
        return resolver.resolve(exchange, clientRegistrationId).map(request -> customize(request, exchange));
    }

    private static OAuth2AuthorizationRequest customize(OAuth2AuthorizationRequest request,
            ServerWebExchange exchange) {
        String prompt = exchange.getRequest().getQueryParams().getFirst(PROMPT_PARAMETER);
        String locale = exchange.getRequest().getQueryParams().getFirst(LOCALE_PARAMETER);
        return OAuth2AuthorizationRequest.from(request)
                .additionalParameters(parameters -> {
                    parameters.put(PROMPT_PARAMETER, REGISTRATION.equals(prompt) ? REGISTRATION : SIGN_IN);
                    if (locale != null && LOCALES.contains(locale)) {
                        parameters.put(LOCALE_PARAMETER, locale);
                    }
                })
                .build();
    }
}
