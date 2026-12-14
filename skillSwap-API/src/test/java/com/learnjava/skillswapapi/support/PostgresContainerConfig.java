package com.learnjava.skillswapapi.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Starts a throwaway PostgreSQL in Docker for the integration tests.
 *
 * <p>{@code @ServiceConnection} tells Spring Boot to connect its DataSource to this container
 * instead of the DB_URL from the environment. Spring starts the container before the
 * DataSource and stops it when the test run ends. Because every integration test uses the
 * same configuration, they share one Spring context and therefore one container.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresContainerConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>(DockerImageName.parse("postgres:17-alpine"));
    }
}
