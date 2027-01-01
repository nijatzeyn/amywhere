package com.amywhere;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Integration tests share one real, throwaway PostgreSQL. Docker must be running. */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestConfiguration {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @Bean(destroyMethod = "")   // other test contexts still use it; Testcontainers removes it at the end
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return POSTGRES;
    }
}
