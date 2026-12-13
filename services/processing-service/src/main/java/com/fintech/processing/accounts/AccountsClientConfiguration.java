package com.fintech.processing.accounts;

import com.fintech.processing.common.ServiceTokens;
import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

class AccountsClientConfiguration {

    @Bean
    RequestInterceptor serviceTokenInterceptor(ServiceTokens tokens) {
        return request -> request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.accessToken());
    }
}
