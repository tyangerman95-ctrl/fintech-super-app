package com.fintech.marketplace.common;

import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Component;

@Component
public class ServiceTokens {

    private static final String REGISTRATION_ID = "keycloak";

    private final AuthorizedClientServiceOAuth2AuthorizedClientManager clients;

    ServiceTokens(ClientRegistrationRepository registrations, OAuth2AuthorizedClientService authorizedClients) {
        this.clients = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients);
        this.clients.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials()
                .build());
    }

    public String accessToken() {
        OAuth2AuthorizedClient client = clients.authorize(OAuth2AuthorizeRequest
                .withClientRegistrationId(REGISTRATION_ID)
                .principal(REGISTRATION_ID)
                .build());
        if (client == null) {
            throw new IllegalStateException("No service token for registration " + REGISTRATION_ID);
        }
        return client.getAccessToken().getTokenValue();
    }
}
