package com.carservice.integration;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.postgresql.PostgreSQLContainer;

public abstract class AbstractDatabaseTest {
    @ServiceConnection
    protected static final PostgreSQLContainer DATABASE =
            new PostgreSQLContainer("postgres:18-alpine");

    static {
        DATABASE.start();
    }
}
