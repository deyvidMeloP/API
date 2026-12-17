package com.Kabum.Kabum.Configuration;

import com.zaxxer.hikari.HikariConfig;
import java.net.URI;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateProperties;
import org.springframework.boot.autoconfigure.orm.jpa.JpaProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

public class IsolatedDatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    private static final Set<String> ISOLATED_PROFILES = Set.of("local", "test", "integration");

    @Override
    public int getOrder() { return Ordered.LOWEST_PRECEDENCE; }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String[] profiles = environment.getActiveProfiles();
        if (profiles.length != 1 || !(ISOLATED_PROFILES.contains(profiles[0]) || "production".equals(profiles[0]))) {
            throw new IllegalStateException("Escolha um único perfil explícito: local, test, integration ou production");
        }
        boolean isolated = ISOLATED_PROFILES.contains(profiles[0]);
        if (!environment.getProperty(isolated ? "kabum.database.isolated" : "kabum.database.production", Boolean.class, false)) {
            throw new IllegalStateException("Confirme explicitamente o ambiente do banco antes de iniciar a aplicação");
        }
        try {
            Binder binder = Binder.get(environment);
            DataSourceProperties datasource = binder.bind("spring.datasource", DataSourceProperties.class).orElseGet(DataSourceProperties::new);
            validateDatasource(datasource, isolated, environment);
            HikariConfig pool = binder.bind("spring.datasource.hikari", HikariConfig.class).orElseGet(HikariConfig::new);
            if (pool.getJdbcUrl() != null || pool.getUsername() != null || pool.getPassword() != null
                || pool.getDataSource() != null || pool.getDataSourceClassName() != null || pool.getDataSourceJNDI() != null
                || !pool.getDataSourceProperties().isEmpty() || pool.getConnectionInitSql() != null) {
                throw new IllegalArgumentException();
            }
            JpaProperties jpa = binder.bind("spring.jpa", JpaProperties.class).orElseGet(JpaProperties::new);
            HibernateProperties hibernate = binder.bind("spring.jpa.hibernate", HibernateProperties.class).orElseGet(HibernateProperties::new);
            Map<String, String> properties = jpa.getProperties();
            if (!Set.of("validate", "none").contains(hibernate.getDdlAuto() == null ? "" : hibernate.getDdlAuto()) || jpa.isGenerateDdl()
                || !Set.of("validate", "none").contains(properties.getOrDefault("hibernate.hbm2ddl.auto", hibernate.getDdlAuto()))
                || !"none".equals(properties.getOrDefault("jakarta.persistence.schema-generation.database.action", "none"))
                || !"none".equals(properties.getOrDefault("javax.persistence.schema-generation.database.action", "none"))
                || properties.keySet().stream().anyMatch(key -> key.startsWith("hibernate.connection.") || key.startsWith("jakarta.persistence.jdbc.") || key.startsWith("javax.persistence.jdbc."))
                || !"never".equals(binder.bind("spring.sql.init.mode", String.class).orElse(""))) {
                throw new IllegalArgumentException();
            }
            String origins = environment.getProperty("kabum.cors.allowed-origins", "");
            new ApiCorsConfiguration(origins);
            for (String origin : origins.split(",")) {
                URI uri = URI.create(origin.trim());
                boolean loopback = Set.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost() == null ? "" : uri.getHost());
                if (isolated != loopback || (!isolated && !"https".equals(uri.getScheme()))) { throw new IllegalArgumentException(); }
            }
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Configuração recusada: revise datasource, pool, geração de esquema e origens CORS do perfil");
        }
    }

    private void validateDatasource(DataSourceProperties datasource, boolean isolated, ConfigurableEnvironment environment) {
        String url = datasource.getUrl();
        if (url == null || !url.startsWith("jdbc:postgresql://") || datasource.getJndiName() != null
            || (datasource.getType() != null && !"com.zaxxer.hikari.HikariDataSource".equals(datasource.getType().getName()))
            || (datasource.getDriverClassName() != null && !"org.postgresql.Driver".equals(datasource.getDriverClassName()))) {
            throw new IllegalArgumentException();
        }
        URI uri = URI.create(url.substring(5));
        if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getFragment() != null || uri.getPath() == null || uri.getPath().length() < 2
            || datasource.getUsername() == null || datasource.getUsername().isBlank() || datasource.getPassword() == null || datasource.getPassword().isBlank()) {
            throw new IllegalArgumentException();
        }
        if (isolated && !PhysicalModelDatabase.accepts(environment, url, datasource.getUsername()) && (!Set.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost()) || !"/kabum_test".equals(uri.getPath())
            || !"kabum_test".equals(datasource.getUsername()) || (uri.getRawQuery() != null && !"sslmode=disable".equals(uri.getRawQuery())))) {
            throw new IllegalArgumentException();
        }
        if (PhysicalModelDatabase.requested(environment) && (!isolated || !PhysicalModelDatabase.accepts(environment, url, datasource.getUsername()))) throw new IllegalArgumentException();
    }
}
