package com.carservice.integration;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

public abstract class AbstractIsolatedDatabaseTest extends AbstractDatabaseTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void truncateDatabase(@Autowired JdbcTemplate jdbcTemplate) {
        jdbcTemplate.execute(
                "TRUNCATE TABLE repair_jobs, repair_orders, cars, mechanics, clients RESTART IDENTITY CASCADE"
        );
    }
}
