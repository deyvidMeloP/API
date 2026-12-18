package com.Kabum.Kabum;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog") @ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named="KABUM_CATALOG_EXPERIMENTAL",matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","kabum.catalog.enabled=true","kabum.legacy.reads-enabled=true"})
class LegacyNullableProductPostgresTests {
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;

    @Test void everyProductPreservesNullableLegacyIdsFromTheCompatibilityView() {
        var response = http.getForEntity("/api/products", JsonNode.class);
        assertEquals(200, response.getStatusCode().value());
        var body = response.getBody();
        assertNotNull(body);
        assertTrue(body.isArray());
        var expected = jdbc.queryForList("SELECT id_product, sc_id, sbc_id FROM public.product");
        assertEquals(expected.size(), body.size());
        var actual = new HashMap<Integer, JsonNode>();
        for (var row : body) assertNull(actual.put(row.get("idProduct").intValue(), row));
        int nullSc = 0, nullSbc = 0;
        for (var source : expected) {
            var row = actual.get((Integer) source.get("id_product"));
            assertNotNull(row);
            for (String column : new String[]{"sc_id", "sbc_id"}) {
                var value = row.get(column.equals("sc_id") ? "scId" : "sbcId");
                assertNotNull(value);
                if (source.get(column) == null) {
                    assertTrue(value.isNull());
                    if (column.equals("sc_id")) nullSc++; else nullSbc++;
                } else {
                    assertTrue(value.isIntegralNumber());
                    assertEquals(((Number) source.get(column)).intValue(), value.intValue());
                }
            }
        }
        assertTrue(nullSc > 0);
        assertTrue(nullSbc > 0);
    }
}
