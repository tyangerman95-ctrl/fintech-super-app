package com.fintech.assistant.access;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.oauth2.client.endpoint.RestClientTokenExchangeTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.TokenExchangeGrantRequest;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class TokenExchange {

    private final ClientRegistrationRepository registrations;
    private final RestClientTokenExchangeTokenResponseClient client;

    TokenExchange(ClientRegistrationRepository registrations,
            @Value("${assistant.token-exchange.timeout}") Duration timeout) {
        this.registrations = registrations;
        this.client = new RestClientTokenExchangeTokenResponseClient();
        this.client.setRestClient(restClient(timeout));
        this.client.addParametersConverter(TokenExchange::audience);
    }

    public UserAccess onBehalfOf(Jwt user) {
        return new UserAccess(service -> exchange(user, service));
    }

    private String exchange(Jwt user, String service) {
        ClientRegistration registration = registrations.findByRegistrationId(service);
        OAuth2AccessToken userToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, user.getTokenValue(),
                user.getIssuedAt(), user.getExpiresAt());
        return client.getTokenResponse(new TokenExchangeGrantRequest(registration, userToken, null))
                .getAccessToken()
                .getTokenValue();
    }

    private static MultiValueMap<String, String> audience(TokenExchangeGrantRequest request) {
        MultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
        parameters.add(OAuth2ParameterNames.AUDIENCE, request.getClientRegistration().getRegistrationId());
        return parameters;
    }

    private static RestClient restClient(Duration timeout) {
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory();
        requests.setReadTimeout(timeout);
        return RestClient.builder()
                .requestFactory(requests)
                .configureMessageConverters(converters -> converters
                        .addCustomConverter(new FormHttpMessageConverter())
                        .addCustomConverter(new OAuth2AccessTokenResponseHttpMessageConverter()))
                .defaultStatusHandler(new OAuth2ErrorResponseErrorHandler())
                .build();
    }
}
