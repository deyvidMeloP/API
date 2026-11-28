package com.Kabum.Kabum;

import java.security.Permission;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.context.event.ApplicationPreparedEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import static org.junit.jupiter.api.Assertions.*;

class StartupSafetyTests {
    private static final AtomicInteger SOCKETS = new AtomicInteger();
    private static final AtomicInteger DATASOURCES = new AtomicInteger();
    private static SecurityManager previousSecurityManager;

    @BeforeAll
    static void blockAllNetwork() {
        previousSecurityManager = System.getSecurityManager();
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { SOCKETS.incrementAndGet(); throw new SecurityException("Rede bloqueada na prova de inicialização"); }
        });
    }

    @AfterAll
    static void restoreNetworkPolicy() {
        System.setSecurityManager(previousSecurityManager);
        assertEquals(0, SOCKETS.get());
        assertEquals(0, DATASOURCES.get());
    }

    @TestConfiguration
    static class CanaryConfiguration {
        @Bean DataSource dataSource() { DATASOURCES.incrementAndGet(); throw new AssertionError("Datasource não deve ser criado nesta prova"); }
    }

    private static class PreparedStop extends RuntimeException { }

    private record Result(Throwable failure, int initializers) { }

    private Result start(Map<String, Object> variables, String... args) {
        AtomicInteger initializers = new AtomicInteger();
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().replace(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME, new MapPropertySource("systemProperties", Map.of()));
        environment.getPropertySources().replace(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, new SystemEnvironmentPropertySource("systemEnvironment", variables));
        SpringApplication application = new SpringApplication(KabumApplication.class, CanaryConfiguration.class);
        application.setEnvironment(environment);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setRegisterShutdownHook(false);
        application.setLogStartupInfo(false);
        application.setBannerMode(Banner.Mode.OFF);
        application.setDefaultProperties(Map.of("logging.level.root", "OFF"));
        application.addInitializers(context -> initializers.incrementAndGet());
        application.addListeners(event -> { if (event instanceof ApplicationPreparedEvent) { throw new PreparedStop(); } });
        Throwable failure = assertThrows(Throwable.class, () -> application.run(args));
        return new Result(failure, initializers.get());
    }

    private Map<String, Object> local() {
        Map<String, Object> values = new HashMap<>();
        values.put("KABUM_TEST_DB_URL", "jdbc:postgresql://127.0.0.1:5433/kabum_test");
        values.put("KABUM_TEST_DB_USERNAME", "kabum_test");
        values.put("KABUM_TEST_DB_PASSWORD", "dummy-exclusive-test");
        values.put("KABUM_ISOLATED_DATABASE", "true");
        return values;
    }

    private Map<String, Object> legacy() {
        return new HashMap<>(Map.of("DB_URL", "jdbc:postgresql://published.test.invalid/catalog", "DB_USERNAME", "dummy_owner", "DB_PASSWORD", "dummy-published-value"));
    }

    private void rejected(Result result) {
        assertEquals(0, result.initializers(), "A proteção deve executar antes de inicializadores/beans");
        assertInstanceOf(IllegalStateException.class, result.failure());
        assertEquals(0, SOCKETS.get());
        assertEquals(0, DATASOURCES.get());
    }

    @Test void noProfileCannotUseLegacyProductionVariables() { rejected(start(legacy())); }
    @Test void unknownProfileIsRejected() { rejected(start(legacy(), "--spring.profiles.active=typo")); }
    @Test void mixedProfilesAreRejected() { rejected(start(local(), "--spring.profiles.active=local,production")); }
    @Test void localDoesNotFallBackToPublishedCredentials() { rejected(start(legacy(), "--spring.profiles.active=local")); }
    @Test void productionNeedsExplicitAcknowledgement() { rejected(start(legacy(), "--spring.profiles.active=production")); }
    @Test void hikariCannotOverrideValidatedUrl() { rejected(start(local(), "--spring.profiles.active=local", "--spring.datasource.hikari.jdbc-url=jdbc:postgresql://published.test.invalid/catalog")); }
    @Test void relaxedEnvironmentCannotOverridePoolUrl() {
        Map<String, Object> values = local(); values.put("SPRING_DATASOURCE_HIKARI_JDBCURL", "jdbc:postgresql://published.test.invalid/catalog");
        rejected(start(values, "--spring.profiles.active=test"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"--spring.jpa.hibernate.ddl-auto=update", "--spring.jpa.generate-ddl=true", "--spring.sql.init.mode=always", "--spring.jpa.properties.hibernate.hbm2ddl.auto=create", "--spring.jpa.properties.jakarta.persistence.schema-generation.database.action=drop-and-create", "--spring.datasource.jndi-name=java:comp/env/jdbc/remote", "--spring.datasource.hikari.data-source-properties.serverName=published.test.invalid", "--spring.datasource.hikari.connection-init-sql=SELECT 1", "--spring.jpa.properties.hibernate.connection.url=jdbc:postgresql://published.test.invalid/catalog"})
    void unsafeArgumentsStopBeforeDatasource(String argument) { rejected(start(local(), "--spring.profiles.active=integration", argument)); }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:4200/path", "http://user:dummy@localhost:4200", "http://localhost:4200?x=1"})
    void malformedCorsStopsBeforeDatasource(String origin) {
        Map<String, Object> values = local(); values.put("KABUM_CORS_ALLOWED_ORIGINS", origin);
        rejected(start(values, "--spring.profiles.active=local"));
    }

    @Test void isolatedCorsCannotAllowPublishedOrigin() {
        Map<String, Object> values = local(); values.put("KABUM_CORS_ALLOWED_ORIGINS", "https://deyvidmelop.github.io");
        rejected(start(values, "--spring.profiles.active=local"));
    }

    @Test void publishedCorsCannotAllowLoopback() {
        Map<String, Object> values = legacy(); values.put("KABUM_PRODUCTION_DATABASE", "true");
        values.put("KABUM_CORS_ALLOWED_ORIGINS", "http://localhost:4200");
        rejected(start(values, "--spring.profiles.active=production"));
    }

    @Test void localCorsOverrideAllowsAnotherLoopbackPort() {
        Map<String, Object> values = local(); values.put("KABUM_CORS_ALLOWED_ORIGINS", "http://localhost:4300,http://127.0.0.1:4300");
        Result result = start(values, "--spring.profiles.active=local");
        assertInstanceOf(PreparedStop.class, result.failure()); assertEquals(1, result.initializers());
    }

    @Test void environmentCannotEnableDdlAndSqlInitialization() {
        for (String key : new String[] {"SPRING_JPA_HIBERNATE_DDLAUTO", "SPRING_JPA_GENERATEDDL", "SPRING_SQL_INIT_MODE"}) {
            Map<String, Object> values = local(); values.put(key, key.contains("DDLAUTO") ? "update" : key.contains("GENERATEDDL") ? "true" : "always");
            rejected(start(values, "--spring.profiles.active=test"));
        }
    }

    @Test void publishedDdlCannotBeChangedByArguments() {
        Map<String, Object> values = legacy(); values.put("KABUM_PRODUCTION_DATABASE", "true");
        rejected(start(values, "--spring.profiles.active=production", "--spring.jpa.hibernate.ddl-auto=update"));
    }

    @Test void acceptedLocalConfigurationStopsAtControlledBoundaryWithoutConnecting() {
        Result result = start(local(), "--spring.profiles.active=local");
        assertInstanceOf(PreparedStop.class, result.failure()); assertEquals(1, result.initializers());
    }

    @Test void acceptedProductionRequiresDeliberateOptInAndNeverConnectsInTest() {
        Map<String, Object> values = legacy(); values.put("KABUM_PRODUCTION_DATABASE", "true");
        Result result = start(values, "--spring.profiles.active=production");
        assertInstanceOf(PreparedStop.class, result.failure()); assertEquals(1, result.initializers());
    }
}
