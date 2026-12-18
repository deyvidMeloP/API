package com.Kabum.Kabum.Configuration;

import org.springframework.core.env.Environment;

public final class PhysicalModelDatabase {
    private PhysicalModelDatabase() {}

    public static boolean requested(Environment environment) {
        return environment.getProperty("kabum.catalog.physical-model", Boolean.class, false);
    }

    public static boolean accepts(Environment environment, String url, String user) {
        String target = environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216");
        if (!java.util.Set.of("kabum_physical_20261216", "kabum_commercial_20261217", "kabum_populated_20261217", "kabum_cart_20261218").contains(target)) return false;
        return requested(environment) && "kabum_test".equals(user)
            && (("jdbc:postgresql://127.0.0.1:5434/" + target).equals(url)
                || ("jdbc:postgresql://127.0.0.1:5434/" + target + "?sslmode=disable").equals(url));
    }
}
