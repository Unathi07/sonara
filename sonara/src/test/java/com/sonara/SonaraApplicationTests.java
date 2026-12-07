package com.sonara;

import com.sonara.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.sql.Connection;

import static org.assertj.core.api.Assertions.assertThat;

class SonaraApplicationTests extends PostgresIntegrationTest {
    @Autowired private DataSource dataSource;
    @Autowired private PostgreSQLContainer postgres;

    @Test
    void applicationConnectsToTheIsolatedContainer() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertThat(postgres.isRunning()).isTrue();
            assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
            assertThat(connection.getCatalog()).isEqualTo("sonara_test");
            assertThat(connection.getMetaData().getURL())
                    .contains(":" + postgres.getMappedPort(5432) + "/sonara_test");
        }
    }
}
