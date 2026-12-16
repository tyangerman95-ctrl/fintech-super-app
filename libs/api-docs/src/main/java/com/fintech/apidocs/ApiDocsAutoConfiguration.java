package com.fintech.apidocs;

import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class ApiDocsAutoConfiguration {

    @Bean
    GlobalOperationCustomizer stableOperationIds() {
        return (operation, handler) -> operation.operationId(
                OperationIds.of(handler.getBeanType(), handler.getMethod()));
    }

    @Bean
    GlobalOpenApiCustomizer requiredProperties() {
        return new RequiredProperties();
    }

    @Bean
    GlobalOpenApiCustomizer problemAnswers(ObjectProvider<ApiErrorCodes> codes) {
        return new ProblemAnswers(codes.getIfAvailable(ApiErrorCodes::none));
    }
}
