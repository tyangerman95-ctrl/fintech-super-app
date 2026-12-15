package com.fintech.marketplace.common;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

public class ServiceTokenFeignConfiguration {

    @Bean
    RequestInterceptor serviceTokenInterceptor(ServiceTokens tokens) {
        return request -> request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.accessToken());
    }
}
