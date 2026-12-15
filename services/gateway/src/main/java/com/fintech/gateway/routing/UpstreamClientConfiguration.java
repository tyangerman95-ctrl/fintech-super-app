package com.fintech.gateway.routing;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class UpstreamClientConfiguration {

    @Bean
    HttpClientCustomizer shortDnsCache(@Value("${gateway.upstream.dns-cache-max-ttl:PT10S}") Duration maxTtl) {
        return client -> client.resolver(spec -> spec.cacheMaxTimeToLive(maxTtl).cacheNegativeTimeToLive(Duration.ZERO));
    }
}
