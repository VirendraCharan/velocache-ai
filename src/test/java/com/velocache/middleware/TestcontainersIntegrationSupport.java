package com.velocache.middleware;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Shared disposable infrastructure for Spring integration tests.
 *
 * Containers live for the test JVM so Spring's cached application contexts
 * never retain connection details for containers stopped between test classes.
 */
abstract class TestcontainersIntegrationSupport {

    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(
            DockerImageName.parse("mysql:8.4"))
            .withDatabaseName("velocache_test")
            .withUsername("velocache_test")
            .withPassword("velocache_test");

    private static final GenericContainer<?> REDIS = new GenericContainer<>(
            DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    static {
        MYSQL.start();
        try {
            REDIS.start();
        } catch (RuntimeException exception) {
            MYSQL.stop();
            throw exception;
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                REDIS.stop();
            } finally {
                MYSQL.stop();
            }
        }, "velocache-testcontainers-shutdown"));
    }

    @DynamicPropertySource
    static void registerContainerProperties(DynamicPropertyRegistry registry) {
        if (!MYSQL.isRunning() || !REDIS.isRunning()) {
            throw new IllegalStateException("Disposable MySQL and Redis test containers must be running");
        }

        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }
}
