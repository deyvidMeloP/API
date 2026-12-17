package com.Kabum.Kabum.Configuration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "kabum.catalog.physical-model", havingValue = "true")
public class PhysicalModelIdentity {
    public PhysicalModelIdentity(JdbcTemplate jdbc, org.springframework.core.env.Environment environment) {
        Boolean matches = jdbc.queryForObject("""
            SELECT current_database()=?
                AND current_setting('cluster_name')='kabum_catalog_model_20261128'
                AND inet_server_addr()='127.0.0.1'::inet AND inet_server_port()=5434
                AND (SELECT system_identifier::text FROM pg_control_system())='7713353416774040604'
                AND (SELECT relkind='r' FROM pg_class WHERE oid='catalog.product'::regclass)
            """, Boolean.class, environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"));
        if (!Boolean.TRUE.equals(matches)) throw new IllegalStateException("Identidade do clone físico recusada");
    }
}
