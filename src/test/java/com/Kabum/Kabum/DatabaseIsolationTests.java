package com.Kabum.Kabum;

import com.Kabum.Kabum.Configuration.IsolatedDatabaseEnvironmentPostProcessor;
import java.io.InputStream;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseIsolationTests {
    private final IsolatedDatabaseEnvironmentPostProcessor guard = new IsolatedDatabaseEnvironmentPostProcessor();

    private MockEnvironment isolated(String profile) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profile);
        return environment.withProperty("kabum.database.isolated", "true")
            .withProperty("spring.datasource.url", "jdbc:postgresql://127.0.0.1:5433/kabum_test")
            .withProperty("spring.datasource.username", "kabum_test")
            .withProperty("spring.datasource.password", "dummy-test-value")
            .withProperty("spring.jpa.hibernate.ddl-auto", "validate")
            .withProperty("spring.sql.init.mode", "never")
            .withProperty("kabum.cors.allowed-origins", "http://localhost:4200");
    }

    @ParameterizedTest
    @ValueSource(strings = {"local", "test", "integration"})
    void acceptsOnlyExplicitIsolatedConfiguration(String profile) {
        assertDoesNotThrow(() -> guard.postProcessEnvironment(isolated(profile), null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"local", "test", "integration"})
    void requiresConfirmation(String profile) {
        MockEnvironment environment = isolated(profile).withProperty("kabum.database.isolated", "false");
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(environment, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "jdbc:mysql://localhost/kabum_test", "jdbc:postgresql://db.production.invalid/kabum_test", "jdbc:postgresql://localhost/neondb", "jdbc:postgresql://user:dummy@localhost/kabum_test", "jdbc:postgresql://localhost/kabum_test?password=dummy", "jdbc:postgresql://localhost,db.production.invalid/kabum_test", "jdbc:postgresql://localhost/kabum_test#fragment", "jdbc:postgresql://localhost/kabum_test?service=production"})
    void rejectsUnsafeAddressesWithoutConnecting(String url) {
        MockEnvironment environment = isolated("test").withProperty("spring.datasource.url", url);
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(environment, null));
        assertFalse(error.getMessage().contains("dummy"));
        assertFalse(error.getMessage().contains("production.invalid"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"jdbc:postgresql://localhost:5433/kabum_test", "jdbc:postgresql://127.0.0.1:5433/kabum_test?sslmode=disable", "jdbc:postgresql://[::1]:5433/kabum_test"})
    void acceptsLoopbackAddresses(String url) {
        assertDoesNotThrow(() -> guard.postProcessEnvironment(isolated("test").withProperty("spring.datasource.url", url), null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "postgres", "production_owner"})
    void rejectsSharedUsers(String username) {
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(isolated("test").withProperty("spring.datasource.username", username), null));
    }

    @Test
    void requiresDedicatedPassword() {
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(isolated("test").withProperty("spring.datasource.password", ""), null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"update", "create", "create-drop", ""})
    void refusesSchemaChanges(String ddl) {
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(isolated("test").withProperty("spring.jpa.hibernate.ddl-auto", ddl), null));
    }

    @Test
    void acceptsNoDdlAndRejectsOtherSchemaInitializers() {
        assertDoesNotThrow(() -> guard.postProcessEnvironment(isolated("test").withProperty("spring.jpa.hibernate.ddl-auto", "none"), null));
        for (String[] setting : new String[][] {
            {"spring.jpa.properties.hibernate.hbm2ddl.auto", "update"},
            {"spring.jpa.properties.jakarta.persistence.schema-generation.database.action", "drop-and-create"},
            {"spring.sql.init.mode", "always"}, {"spring.jpa.generate-ddl", "true"}
        }) {
            assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(isolated("test").withProperty(setting[0], setting[1]), null));
        }
    }

    @Test
    void refusesMixedProfiles() {
        MockEnvironment environment = isolated("test");
        environment.setActiveProfiles("test", "production");
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(environment, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"local", "test", "integration"})
    void profilesDoNotInheritPublishedCredentials(String profile) throws Exception {
        Properties properties = new Properties();
        try (InputStream input = new ClassPathResource("application-" + profile + ".properties").getInputStream()) {
            properties.load(input);
        }
        MockEnvironment environment = new MockEnvironment().withProperty("DB_URL", "jdbc:postgresql://db.production.invalid/production")
            .withProperty("DB_USERNAME", "production_owner").withProperty("DB_PASSWORD", "dummy-published-value");
        assertEquals("", environment.resolvePlaceholders(properties.getProperty("spring.datasource.url")));
        assertEquals("", environment.resolvePlaceholders(properties.getProperty("spring.datasource.username")));
        assertEquals("", environment.resolvePlaceholders(properties.getProperty("spring.datasource.password")));
        assertEquals("validate", properties.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals("never", properties.getProperty("spring.sql.init.mode"));
    }

    @Test
    void productionRequiresConfirmationAndGuardRunsAfterConfigLoading() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("production");
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(environment, null));
        assertTrue(guard.getOrder() > ConfigDataEnvironmentPostProcessor.ORDER);
        assertTrue(SpringFactoriesLoader.loadFactoryNames(EnvironmentPostProcessor.class, getClass().getClassLoader())
            .contains(IsolatedDatabaseEnvironmentPostProcessor.class.getName()));
    }
}
