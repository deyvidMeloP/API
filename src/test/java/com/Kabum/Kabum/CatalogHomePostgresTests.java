package com.Kabum.Kabum;

import com.Kabum.catalog.home.CatalogHomeService;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.sql.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog") @ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named="KABUM_CATALOG_EXPERIMENTAL",matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","kabum.catalog.enabled=true"})
class CatalogHomePostgresTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired CatalogHomeService service;
    @Autowired TestRestTemplate http;
    @Autowired Environment environment;

    @BeforeEach void isolatedDestination() {
        assertEquals(5434,jdbc.queryForObject("SELECT inet_server_port()",Integer.class));
        assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"),jdbc.queryForObject("SELECT current_database()",String.class));
        assertEquals("kabum_catalog_model_20261128",jdbc.queryForObject("SELECT current_setting('cluster_name')",String.class));
        assertEquals("validate",environment.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals("never",environment.getProperty("spring.sql.init.mode"));
    }

    private JsonNode get(String path,int status) {
        var response=http.getForEntity(URI.create(http.getRootUri()+path),JsonNode.class);
        assertEquals(status,response.getStatusCode().value(),()->String.valueOf(response.getBody()));
        return response.getBody();
    }

    private List<Integer> ids(JsonNode value) {
        List<Integer> ids=new ArrayList<>();
        value.forEach(product->ids.add(product.get("id").asInt()));
        return ids;
    }

    private Connection owner() throws SQLException {
        Connection connection=DriverManager.getConnection(System.getenv("KABUM_TEST_DB_URL"),"catalog_lab_owner",environment.getRequiredProperty("KABUM_CATALOG_OWNER_PASSWORD"));
        try(var statement=connection.createStatement();var rows=statement.executeQuery("SELECT current_database(),inet_server_port(),current_setting('cluster_name')")) {
            assertTrue(rows.next());assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"),rows.getString(1));assertEquals(5434,rows.getInt(2));assertEquals("kabum_catalog_model_20261128",rows.getString(3));
        }
        return connection;
    }

    @Test void editorialOrderComesFromExplicitRelationships() {
        var value=get("/api/catalog/showcases/destaque-ninja?limit=4",200);
        assertEquals("editorial",value.get("selection").asText());
        assertEquals(List.of(77,21,1,90),ids(value.get("products")));
        assertFalse(value.has("totalElements"));assertFalse(value.has("facets"));assertFalse(value.has("priceBounds"));
    }

    @Test void categoryScopeIncludesVisibleDescendants() {
        var value=get("/api/catalog/showcases/segue-a-call?categoryId=200&limit=12",200);
        assertEquals(List.of(35,50,99),ids(value.get("products")));
    }

    @Test void leafCategoryWorksWithoutTextualMapping() {
        var value=get("/api/catalog/showcases/destaque-ninja?categoryId=211",200);
        assertEquals(List.of(50),ids(value.get("products")));
    }

    @Test void rankingUsesVisitsDescendingAndIdAsTieBreaker() {
        var expected=jdbc.queryForList("SELECT p.id FROM catalog.product p JOIN catalog.product_category pc ON pc.product_id=p.id AND pc.is_primary JOIN catalog.category_path cp ON cp.id=pc.category_id AND cp.visible WHERE p.published ORDER BY coalesce(p.visits,0) DESC,p.id LIMIT 6",Integer.class);
        assertEquals(expected,ids(get("/api/catalog/showcases/most-visited?limit=6",200).get("products")));
    }

    @ParameterizedTest @ValueSource(ints={1,4,12,24})
    void resultsNeverExceedRequestedLimit(int limit) {
        var value=get("/api/catalog/showcases/most-visited?limit="+limit,200);
        assertTrue(value.get("products").size()<=limit);assertEquals(limit,value.get("limit").asInt());
    }

    @Test void cardUsesCanonicalPriceAndStockAndImage() {
        var cards=get("/api/catalog/showcases/segue-a-call",200).get("products");
        assertEquals("178.99",cards.get(0).get("advertisedPrice").get("amount").asText());
        assertEquals("out-of-stock",cards.get(1).get("availability").asText());
        assertEquals("ADVERTISED_CASH",cards.get(0).get("advertisedPrice").get("basis").asText());
        assertTrue(cards.get(0).get("imageUrl").asText().length()>0);
    }

    @Test void unknownAndHiddenCategoriesReturn404() {
        get("/api/catalog/showcases/most-visited?categoryId=999999",404);
        get("/api/catalog/showcases/most-visited?categoryId=300",404);
    }

    @Test void unknownCollectionIsNotReplacedWithAllProducts() {
        get("/api/catalog/showcases/colecao-inexistente",404);
    }

    @Test void noProductsIsSuccessfulEmptySelection() {
        assertEquals(0,get("/api/catalog/showcases/destaque-ninja?categoryId=212",200).get("products").size());
    }

    @Test void manufacturersAreRelationalAndBounded() {
        var makers=get("/api/catalog/manufacturers?limit=1",200);
        assertEquals(1,makers.size());assertEquals(5,makers.get(0).get("id").asInt());
        assertTrue(makers.get(0).has("logoUrl"));
    }

    @Test void readsNeverRecordVisits() {
        var before=jdbc.queryForList("SELECT id,visits FROM catalog.product ORDER BY id");
        get("/api/catalog/showcases/segue-a-call",200);get("/api/catalog/showcases/most-visited",200);get("/api/catalog/manufacturers",200);
        assertEquals(before,jdbc.queryForList("SELECT id,visits FROM catalog.product ORDER BY id"));
    }

    @Test void runtimeCannotChangeEditorialSelection() {
        var error=assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.update("UPDATE catalog.editorial_collection SET active=false WHERE key='destaque-ninja'"));
        assertEquals("42501",assertInstanceOf(SQLException.class,error.getMostSpecificCause()).getSQLState());
    }

    @Test void duplicatePositionAndMissingProductAreRefused() throws Exception {
        try(var connection=owner()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                assertEquals("23505",assertThrows(SQLException.class,()->statement.executeUpdate("INSERT INTO catalog.editorial_collection_product VALUES('destaque-ninja',9001,0)")).getSQLState());
                connection.rollback();
                assertEquals("23503",assertThrows(SQLException.class,()->statement.executeUpdate("INSERT INTO catalog.editorial_collection_product VALUES('destaque-ninja',99999999,100)")).getSQLState());
            } finally {connection.rollback();}
        }
    }

    @Test void unpublishedProductsStayExcluded() throws Exception {
        try(var connection=owner()) {
            try {
                try(var statement=connection.createStatement()){statement.executeUpdate("UPDATE catalog.product SET published=false WHERE id=1");}
                assertFalse(ids(get("/api/catalog/showcases/segue-a-call",200).get("products")).contains(1));
            } finally {
                try(var statement=connection.createStatement()){statement.executeUpdate("UPDATE catalog.product SET published=true WHERE id=1");}
            }
        }
    }

    @Test void hiddenPrimaryStaysExcludedEvenWithAnotherClassification() throws Exception {
        try(var connection=owner()) {
            try {
                try(var statement=connection.createStatement()){statement.executeUpdate("UPDATE catalog.category SET active=false WHERE id=100");}
                assertEquals(List.of(35,50,99),ids(get("/api/catalog/showcases/segue-a-call",200).get("products")));
            } finally {
                try(var statement=connection.createStatement()){statement.executeUpdate("UPDATE catalog.category SET active=true WHERE id=100");}
            }
        }
    }

    @ParameterizedTest @ValueSource(strings={"limit=0","limit=25","limit=1&limit=2","categoryId=-1","q=teste","sort=visits_desc"})
    void invalidHttpParametersUseSanitizedProblemContract(String query) {
        var response=http.getForEntity(URI.create(http.getRootUri()+"/api/catalog/showcases/destaque-ninja?"+query),JsonNode.class);
        assertEquals(400,response.getStatusCode().value());
        assertEquals("application/problem+json",response.getHeaders().getContentType().toString());
        assertFalse(response.getBody().toString().contains("SELECT"));
    }
}
