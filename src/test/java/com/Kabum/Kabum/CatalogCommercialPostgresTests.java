package com.Kabum.Kabum;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.sql.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog") @ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named="KABUM_CATALOG_EXPERIMENTAL",matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","kabum.catalog.enabled=true","kabum.legacy.reads-enabled=true"})
class CatalogCommercialPostgresTests {
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired Environment environment;

    private JsonNode get(String path) {
        var response = http.getForEntity(path, JsonNode.class);
        assertEquals(200, response.getStatusCode().value());
        return response.getBody();
    }

    private Connection owner() throws Exception {
        String target = environment.getRequiredProperty("kabum.catalog.physical-database");
        assertTrue(java.util.Set.of("kabum_commercial_20261217", "kabum_populated_20261217").contains(target));
        Connection connection = DriverManager.getConnection(System.getenv("KABUM_TEST_DB_URL"), "catalog_lab_owner", environment.getRequiredProperty("KABUM_CATALOG_OWNER_PASSWORD"));
        try (var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT current_database(),inet_server_port(),(SELECT system_identifier::text FROM pg_control_system())")) {
            assertTrue(rows.next()); assertEquals(target, rows.getString(1)); assertEquals(5434, rows.getInt(2)); assertEquals("7713353416774040604", rows.getString(3));
        }
        return connection;
    }

    private JsonNode product(JsonNode rows, int id) {
        for (var row : rows) if (row.get("id").asInt() == id) return row;
        fail("Expected product " + id);
        return null;
    }

    @Test void homePageSuggestionsRelatedAndDetailShareExactlyTheSameTerms() {
        var expected = get("/api/catalog/products/1").get("product").get("commercial");
        assertEquals(expected, product(get("/api/catalog/showcases/segue-a-call?limit=24").get("products"), 1).get("commercial"));
        assertEquals(expected, product(get("/api/catalog/products?size=100").get("content"), 1).get("commercial"));
        assertEquals(expected, product(get("/api/catalog/products/suggestions?q=Processador&limit=8"), 1).get("commercial"));
        assertEquals(expected, product(get("/api/catalog/products/21/related?limit=24"), 1).get("commercial"));
    }

    @Test void advertisedSqlPriceRemainsTheFilterAndOrderingBasis() throws Exception {
        try (var connection = owner()) {
            var original = jdbc.queryForMap("SELECT base_price,discount_percent,stock_quantity FROM catalog.product WHERE id=1");
            try {
                try(var update=connection.prepareStatement("UPDATE catalog.product SET base_price=149.95,discount_percent=10,stock_quantity=5 WHERE id=1")) { update.executeUpdate(); }
                var detail = get("/api/catalog/products/1").get("product");
                assertEquals("134.96", detail.get("advertisedPrice").get("amount").asText());
                assertEquals("128.21", detail.get("commercial").get("pix").get("total").get("amount").asText());
                assertEquals("134.96", detail.get("commercial").get("card").get("total").get("amount").asText());
                var page = get("/api/catalog/products?minPrice=134.96&maxPrice=134.96&sort=price_asc&size=100");
                assertEquals("ADVERTISED_CASH", page.get("priceBasis").asText());
                assertEquals(1, page.get("totalElements").asInt());
                assertEquals(1, page.get("content").get(0).get("id").asInt());
                assertEquals("0.01", page.get("priceBounds").get("minimum").asText(), "Limites disjuntivos continuam no preço anunciado");
                var sorted = get("/api/catalog/products?sort=price_asc&size=100").get("content");
                BigDecimal previous = BigDecimal.ZERO;
                for(var row : sorted) if(!row.get("advertisedPrice").get("amount").isNull()) {
                    var value = new BigDecimal(row.get("advertisedPrice").get("amount").asText());
                    assertTrue(value.compareTo(previous)>=0); previous=value;
                }
            } finally {
                try(var restore=connection.prepareStatement("UPDATE catalog.product SET base_price=?,discount_percent=?,stock_quantity=? WHERE id=1")) {
                    restore.setObject(1,original.get("base_price"));restore.setObject(2,original.get("discount_percent"));restore.setObject(3,original.get("stock_quantity"));restore.executeUpdate();
                }
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"NULL,5,NO_PRICE","0,5,ZERO_PRICE","10,0,OUT_OF_STOCK","10,NULL,UNKNOWN_STOCK","10,5,AVAILABLE"})
    void statesAreExplicitAndDoNotInventPaymentPlans(String amount, String stock, String status) throws Exception {
        try(var connection=owner()) {
            var original=jdbc.queryForMap("SELECT base_price,discount_percent,stock_quantity FROM catalog.product WHERE id=1");
            try {
                try(var update=connection.prepareStatement("UPDATE catalog.product SET base_price=?,discount_percent=NULL,stock_quantity=? WHERE id=1")) {
                    update.setObject(1,amount.equals("NULL")?null:new BigDecimal(amount));update.setObject(2,stock.equals("NULL")?null:Integer.valueOf(stock));update.executeUpdate();
                }
                var terms=get("/api/catalog/products/1").get("product").get("commercial");
                assertEquals(status,terms.get("status").asText());
                if(!status.equals("AVAILABLE")) {assertTrue(terms.get("pix").isNull());assertTrue(terms.get("card").isNull());}
            } finally {
                try(var restore=connection.prepareStatement("UPDATE catalog.product SET base_price=?,discount_percent=?,stock_quantity=? WHERE id=1")) {
                    restore.setObject(1,original.get("base_price"));restore.setObject(2,original.get("discount_percent"));restore.setObject(3,original.get("stock_quantity"));restore.executeUpdate();
                }
            }
        }
    }

    @Test void readingConditionsDoesNotIncrementVisits() {
        long before=jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=1",Long.class);
        for(int n=0;n<3;n++)get("/api/catalog/products/1");
        get("/api/catalog/showcases/most-visited?limit=12");
        get("/api/catalog/products?sort=price_desc");
        assertEquals(before,jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=1",Long.class));
    }

    @Test void allEightCompatibilityReadsRetainTheirArrayContracts() {
        for(String path:new String[]{"products","images","brands","departments","section","subsection","categories","productCategory"})
            assertTrue(get("/api/"+path).isArray());
    }
}
