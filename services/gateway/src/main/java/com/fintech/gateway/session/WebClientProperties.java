package com.fintech.gateway.session;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("gateway.web-client")
record WebClientProperties(String id, String secret, String issuerUri, String jwkSetUri, String tokenUri) {

    String authorizationUri() {
        return issuerUri + "/protocol/openid-connect/auth";
    }

    String endSessionUri() {
        return issuerUri + "/protocol/openid-connect/logout";
    }
}
