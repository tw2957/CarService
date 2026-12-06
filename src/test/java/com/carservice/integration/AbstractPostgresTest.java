package com.carservice.integration;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

public abstract class AbstractPostgresTest {
    @ServiceConnection
    protected static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:18-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void truncateDatabase() {
        jdbcTemplate.execute(
                "TRUNCATE TABLE repair_jobs, repair_orders, cars, mechanics, clients RESTART IDENTITY CASCADE"
        );
    }
}
