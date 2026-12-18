package com.Kabum.Kabum;

import com.Kabum.Kabum.Configuration.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class PhysicalModelGuardTests {
    private MockEnvironment environment() {
        return new MockEnvironment().withProperty("kabum.catalog.physical-model", "true");
    }

    @Test void cloneRequiresExplicitOptIn() {
        String url = "jdbc:postgresql://127.0.0.1:5434/kabum_physical_20261216";
        assertFalse(PhysicalModelDatabase.accepts(new MockEnvironment(), url, "kabum_test"));
        assertTrue(PhysicalModelDatabase.accepts(environment(), url, "kabum_test"));
        assertFalse(PhysicalModelDatabase.accepts(environment(), url, "catalog_lab_owner"));
    }

    @Test void commercialCloneRequiresAnExactExplicitTarget() {
        String url = "jdbc:postgresql://127.0.0.1:5434/kabum_commercial_20261217";
        assertFalse(PhysicalModelDatabase.accepts(environment(), url, "kabum_test"));
        assertTrue(PhysicalModelDatabase.accepts(environment().withProperty("kabum.catalog.physical-database", "kabum_commercial_20261217"), url, "kabum_test"));
        assertFalse(PhysicalModelDatabase.accepts(environment().withProperty("kabum.catalog.physical-database", "arbitrary"), url, "kabum_test"));
    }

    @Test void historicalMigrationFixtureRefusesTheCommercialSelectionBeforeConnecting() {
        assertThrows(IllegalStateException.class, () -> CatalogPhysicalMigrationTests.requirePhysicalMigrationTarget("kabum_commercial_20261217"));
        assertDoesNotThrow(() -> CatalogPhysicalMigrationTests.requirePhysicalMigrationTarget("kabum_physical_20261216"));
    }

    @Test void populatedCloneRequiresAnExactExplicitTarget() {
        String url = "jdbc:postgresql://127.0.0.1:5434/kabum_populated_20261217";
        assertFalse(PhysicalModelDatabase.accepts(environment(), url, "kabum_test"));
        var selected = environment().withProperty("kabum.catalog.physical-database", "kabum_populated_20261217");
        assertTrue(PhysicalModelDatabase.accepts(selected, url, "kabum_test"));
        assertTrue(PhysicalModelDatabase.accepts(selected, url + "?sslmode=disable", "kabum_test"));
        assertFalse(PhysicalModelDatabase.accepts(selected, url, "catalog_lab_owner"));
        assertFalse(PhysicalModelDatabase.accepts(selected, url + "?user=owner", "kabum_test"));
    }

    @Test void historicalMigrationRefusesPopulationBeforeConnecting() {
        assertThrows(IllegalStateException.class, () -> CatalogPhysicalMigrationTests.requirePhysicalMigrationTarget("kabum_populated_20261217"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "jdbc:postgresql://127.0.0.1:5434/kabum_test",
        "jdbc:postgresql://127.0.0.1:5433/kabum_physical_20261216",
        "jdbc:postgresql://localhost:5434/kabum_physical_20261216",
        "jdbc:postgresql://127.0.0.1:5434/arbitrary_local",
        "jdbc:postgresql://127.0.0.1:5434/kabum_physical_20261216?sslmode=require",
        "jdbc:postgresql://127.0.0.1:5434/kabum_physical_20261216?user=owner",
        "jdbc:postgresql://external.invalid:5434/kabum_physical_20261216"
    })
    void refusesAnyOtherDestination(String url) {
        assertFalse(PhysicalModelDatabase.accepts(environment(), url, "kabum_test"));
    }
    @org.junit.jupiter.api.Test void cartCloneRequiresExactExplicitTarget() {
        var e=new org.springframework.mock.env.MockEnvironment().withProperty("kabum.catalog.physical-model","true").withProperty("kabum.catalog.physical-database","kabum_cart_20261218");
        org.junit.jupiter.api.Assertions.assertTrue(com.Kabum.Kabum.Configuration.PhysicalModelDatabase.accepts(e,"jdbc:postgresql://127.0.0.1:5434/kabum_cart_20261218","kabum_test"));
        org.junit.jupiter.api.Assertions.assertFalse(com.Kabum.Kabum.Configuration.PhysicalModelDatabase.accepts(e,"jdbc:postgresql://127.0.0.1:5434/kabum_populated_20261217","kabum_test"));
        org.junit.jupiter.api.Assertions.assertFalse(com.Kabum.Kabum.Configuration.PhysicalModelDatabase.accepts(e,"jdbc:postgresql://127.0.0.1:5434/kabum_cart_20261218","catalog_lab_owner"));
    }
}
