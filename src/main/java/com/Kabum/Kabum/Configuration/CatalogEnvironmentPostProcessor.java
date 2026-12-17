package com.Kabum.Kabum.Configuration;

import java.net.URI;
import java.util.Set;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

public class CatalogEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    @Override public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
    @Override public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (!environment.getProperty("kabum.catalog.enabled", Boolean.class, false)) return;
        try {
            if (environment.getActiveProfiles().length != 1 || !Set.of("local", "integration", "test").contains(environment.getActiveProfiles()[0]) || !environment.getProperty("kabum.catalog.experimental", Boolean.class, false)) throw new IllegalArgumentException();
            URI url = URI.create(environment.getRequiredProperty("spring.datasource.url").substring(5));
            if (!"postgresql".equals(url.getScheme()) || !"127.0.0.1".equals(url.getHost()) || url.getPort() != 5434 || !(PhysicalModelDatabase.accepts(environment, "jdbc:" + url, environment.getProperty("spring.datasource.username")) || !PhysicalModelDatabase.requested(environment) && "/kabum_test".equals(url.getPath())) || !"kabum_test".equals(environment.getProperty("spring.datasource.username"))) throw new IllegalArgumentException();
        }
        catch (RuntimeException exception) {
            throw new IllegalStateException("Catálogo experimental exige confirmação explícita e banco dedicado na porta 5434");
        }
    }
}
