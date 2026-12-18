package by.ipprpo.rental.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationConfigTest {

    @TempDir
    Path tempDir;

    private Path writeProps(String content) throws IOException {
        Path file = tempDir.resolve("test.properties");
        Files.writeString(file, content);
        return file;
    }

    @Test
    void testLoadValidDevConfig() throws IOException {
        Path file = writeProps("app.environment=dev\nrental.max.active.limit=5\n"
                + "rental.allow.multiple.per.customer=true\nmetrics.port=8085\n");
        ApplicationConfig config = ApplicationConfig.loadFromFile(file, Map.of());
        assertEquals("dev", config.getEnvironment());
        assertEquals(5, config.getMaxActiveRentals());
        assertTrue(config.isAllowMultiplePerCustomer());
        assertEquals(8085, config.getMetricsPort());
    }

    @Test
    void testMissingMandatoryParameter() throws IOException {
        Path file = writeProps("app.environment=dev\nrental.allow.multiple.per.customer=true\n");
        assertThrows(ConfigurationException.class, () -> ApplicationConfig.loadFromFile(file, Map.of()));
    }

    @Test
    void testInvalidNumberFormat() throws IOException {
        Path file = writeProps("app.environment=dev\nrental.max.active.limit=abc\n"
                + "rental.allow.multiple.per.customer=true\n");
        assertThrows(ConfigurationException.class, () -> ApplicationConfig.loadFromFile(file, Map.of()));
    }

    @Test
    void testUnsupportedEnvironment() throws IOException {
        Path file = writeProps("app.environment=prod\nrental.max.active.limit=5\n"
                + "rental.allow.multiple.per.customer=true\n");
        assertThrows(ConfigurationException.class, () -> ApplicationConfig.loadFromFile(file, Map.of()));
    }

    @Test
    void testTestEnvironmentRequiresSecret() throws IOException {
        Path file = writeProps(
                "app.environment=test\n"
                        + "rental.max.active.limit=2\n"
                        + "rental.allow.multiple.per.customer=false\n"
                        + "metrics.port=8086\n"
        );

        assertThrows(ConfigurationException.class,
                () -> ApplicationConfig.loadFromFile(file, Map.of()));

        ApplicationConfig withSecret = ApplicationConfig.loadFromFile(file,
                Map.of("APP_SECRET_TOKEN", "jenkins-secret-token"));
        assertTrue(withSecret.hasSecretToken());
    }
    @Test
    void testNonExistentFile() {
        Path missing = tempDir.resolve("missing.properties");
        assertThrows(ConfigurationException.class,
                () -> ApplicationConfig.loadFromFile(missing, Map.of()));
    }
}