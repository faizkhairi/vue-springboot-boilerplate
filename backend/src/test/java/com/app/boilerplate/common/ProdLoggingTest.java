package com.app.boilerplate.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** The prod profile writes one JSON object per console line (logback-spring.xml). */
@SpringBootTest
@ActiveProfiles("prod")
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class ProdLoggingTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("test")
            .withUsername("test")
            .withPassword("test");

    /**
     * The logging system is JVM-wide: the first Spring context to start (here, one of the
     * default-profile test contexts) initializes it, and later contexts skip initialization
     * while it is marked initialized. Spring Boot 4.1.1 reset that mark as a side effect of
     * pausing cached test contexts; 4.1.2 no longer does (spring-boot issue 51959), so the
     * prod-profile logback config would be ignored. Reset it here, before this context starts.
     */
    @BeforeAll
    static void resetLoggingSystem() {
        LoggingSystem.get(ProdLoggingTest.class.getClassLoader()).cleanUp();
    }

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("app.jwt.secret", () -> "0123456789012345678901234567890123456789012345678901234567890123");
    }

    @Test
    void consoleLinesAreJson(CapturedOutput output) {
        LoggerFactory.getLogger("com.app.boilerplate.probe").info("prod-json-probe");
        LoggerFactory.getLogger("audit").info("audit-json-probe");

        assertThat(output.getOut().lines().filter(line -> line.contains("prod-json-probe")))
                .singleElement()
                .satisfies(
                        line -> assertThat(line).startsWith("{").endsWith("}").contains("INFO"));
        assertThat(output.getOut().lines().filter(line -> line.contains("audit-json-probe")))
                .singleElement()
                .satisfies(line -> assertThat(line).startsWith("{"));
    }
}
