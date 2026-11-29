package com.Kabum.Kabum;

import com.Kabum.Kabum.Configuration.CatalogEnvironmentPostProcessor;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class CatalogStartupTests {
    private final CatalogEnvironmentPostProcessor guard = new CatalogEnvironmentPostProcessor();

    private MockEnvironment environment() {
        var env = new MockEnvironment().withProperty("kabum.catalog.enabled", "true").withProperty("kabum.catalog.experimental", "true").withProperty("spring.datasource.url", "jdbc:postgresql://127.0.0.1:5434/kabum_test").withProperty("spring.datasource.username", "kabum_test");
        env.setActiveProfiles("integration");
        return env;
    }
    @Test void disabledCatalogDoesNotChangeLegacyStartup() {
        assertDoesNotThrow(() -> guard.postProcessEnvironment(new MockEnvironment(), null));
    }
    @Test void acceptsOnlyExplicitExperimentalDestination() {
        assertDoesNotThrow(() -> guard.postProcessEnvironment(environment(), null));
    }
    @Test void refusesMissingConfirmation() {
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(environment().withProperty("kabum.catalog.experimental", "false"), null));
    }
    @Test void refusesProduction() {
        var env = environment();
        env.setActiveProfiles("production");
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(env, null));
    }
    @ParameterizedTest @ValueSource(strings = {
        "jdbc:postgresql://127.0.0.1:5433/kabum_test", "jdbc:postgresql://127.0.0.1:5432/kabum_test", "jdbc:postgresql://remote.invalid:5434/kabum_test", "jdbc:postgresql://127.0.0.1:5434/other", "invalid"
    }) void refusesOtherTargets(String url) {
        assertThrows(IllegalStateException.class, () -> guard.postProcessEnvironment(environment().withProperty("spring.datasource.url", url), null));
    }
}
