package com.sonara.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

/** Spring owns the container lifecycle, including when test contexts are cached. */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestConfiguration {
    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:17")
                .withDatabaseName("sonara_test")
                .withUsername("sonara_test")
                .withPassword(UUID.randomUUID().toString())
                .withReuse(false);
    }
}
