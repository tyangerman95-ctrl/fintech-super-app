package com.fintech.notification.common;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;

@Configuration(proxyBeanMethods = false)
public class ReadDataSourceConfiguration {

    public static final String READ = "read";
    public static final String TRANSACTION_MANAGER = "readTransactionManager";

    @Bean(defaultCandidate = false)
    @Qualifier(READ)
    @ConfigurationProperties("spring.datasource.read")
    HikariDataSource readDataSource() {
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    @Bean(defaultCandidate = false)
    @Qualifier(READ)
    JdbcClient readJdbcClient(@Qualifier(READ) HikariDataSource readDataSource) {
        return JdbcClient.create(readDataSource);
    }

    @Bean(name = TRANSACTION_MANAGER, defaultCandidate = false)
    JdbcTransactionManager readTransactionManager(@Qualifier(READ) HikariDataSource readDataSource) {
        return new JdbcTransactionManager(readDataSource);
    }
}
