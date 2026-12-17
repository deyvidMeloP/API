package com.Kabum.Kabum.Configuration;

import org.springframework.core.env.Environment;

public final class PhysicalModelDatabase {
    private PhysicalModelDatabase() {}

    public static boolean requested(Environment environment) {
        return environment.getProperty("kabum.catalog.physical-model", Boolean.class, false);
    }

    public static boolean accepts(Environment environment, String url, String user) {
        return requested(environment) && "kabum_test".equals(user)
            && ("jdbc:postgresql://127.0.0.1:5434/kabum_physical_20261216".equals(url)
                || "jdbc:postgresql://127.0.0.1:5434/kabum_physical_20261216?sslmode=disable".equals(url));
    }
}
