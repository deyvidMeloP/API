package com.Kabum.Kabum;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.util.UriComponentsBuilder;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog") @ActiveProfiles("integration") @EnabledIfEnvironmentVariable(named = "KABUM_CATALOG_EXPERIMENTAL", matches = "true") @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "server.address=127.0.0.1", "kabum.catalog.enabled=true"
}) class CatalogPostgresTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired TestRestTemplate http;
    @Autowired Environment environment;
    @Autowired com.Kabum.catalog.query.CatalogQueryRepository repository;
    @BeforeEach void verifyDestination() {
        assertEquals(5434, jdbc.queryForObject("SELECT inet_server_port()", Integer.class));
        assertEquals("127.0.0.1", jdbc.queryForObject("SELECT host(inet_server_addr())", String.class));
        assertEquals("kabum_catalog_model_20261128", jdbc.queryForObject("SELECT current_setting('cluster_name')", String.class));
        assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"), jdbc.queryForObject("SELECT current_database()", String.class));
        assertEquals("kabum_test", jdbc.queryForObject("SELECT current_user", String.class));
        assertEquals("validate", environment.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals("never", environment.getProperty("spring.sql.init.mode"));
    }

    private JsonNode get(String path) {
        var response = http.getForEntity(URI.create(http.getRootUri() + path), JsonNode.class);
        assertEquals(200, response.getStatusCode().value(), () -> String.valueOf(response.getBody()));
        return response.getBody();
    }

    private JsonNode search(String...pairs) {
        var uri = UriComponentsBuilder.fromPath("/api/catalog/products");
        for (int i = 0; i < pairs.length; i += 2) uri.queryParam(pairs[i], pairs[i + 1]);
        return get(uri.build().encode().toUriString());
    }

    private List<Integer> ids(JsonNode page) {
        List<Integer> result = new ArrayList<>();
        page.get("content").forEach(p -> result.add(p.get("id").asInt()));
        return result;
    }
    private Connection owner() throws SQLException {
        Connection c = DriverManager.getConnection(System.getenv("KABUM_TEST_DB_URL"), "catalog_lab_owner", environment.getRequiredProperty("KABUM_CATALOG_OWNER_PASSWORD"));
        try(var s = c.createStatement(); var r = s.executeQuery("SELECT current_database(),current_user,current_setting('cluster_name'),inet_server_port()")) {
            assertTrue(r.next());
            assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"), r.getString(1));
            assertEquals("catalog_lab_owner", r.getString(2));
            assertEquals("kabum_catalog_model_20261128", r.getString(3));
            assertEquals(5434, r.getInt(4));
        }
        return c;
    }
    private void refuses(String sql, String expectedState) throws Exception {
        try(Connection c = owner()) {
            c.setAutoCommit(false);
            try(var s = c.createStatement()) {
                SQLException error = assertThrows(SQLException.class, () -> s.execute(sql));
                assertEquals(expectedState, error.getSQLState());
            }
            finally {
                c.rollback();
            }
        }
    }
    @Test void repositorySearchExecutesPreparedSql() {
        var filter = new com.Kabum.catalog.api.CatalogFilterParser(new com.fasterxml.jackson.databind.ObjectMapper()).parse(new org.springframework.util.LinkedMultiValueMap<>());
        assertEquals(12, repository.aggregate(filter, repository.definitions(null, true), true).total());
        assertEquals(12, repository.page(filter).size());
        assertFalse(repository.aggregate(filter, repository.definitions(null, true), true).stats().isEmpty());
    }
    @Test void treeHasOrderedVisibleRoots() {
        JsonNode tree = get("/api/catalog/categories");
        assertEquals(2, tree.size());
        assertEquals(100, tree.get(0).get("id").asInt());
        assertEquals(200, tree.get(1).get("id").asInt());
        assertTrue(tree.get(0).has("children"));
        assertFalse(tree.toString().contains("filha-inativa"));
    }
    @Test void categoryHasBreadcrumbAndChildren() {
        var c = get("/api/catalog/categories/210");
        assertEquals(2, c.get("breadcrumbs").size());
        assertEquals(200, c.get("breadcrumbs").get(0).get("id").asInt());
        assertEquals(List.of(211, 212), java.util.stream.StreamSupport.stream(c.get("children").spliterator(), false).map(n -> n.get("id").asInt()).toList());
        assertTrue(c.get("includeDescendantsDefault").asBoolean());
    }
    @ParameterizedTest @ValueSource(ints = {
        0, - 1, 2147483647, 300, 310
    }) void invalidOrHiddenCategory(int id) {
        int status = http.getForEntity("/api/catalog/categories/" + id, JsonNode.class).getStatusCode().value();
        assertEquals(id <= 0 ? 400 : 404, status);
    }
    @Test void parentIncludesDescendants() {
        assertEquals(List.of(35, 50, 99), ids(search("categoryId", "210")));
        assertEquals(List.of(35, 99), ids(search("categoryId", "210", "includeDescendants", "false")));
    }
    @Test void combinesOrWithinAndBetweenGroups() {
        assertEquals(List.of(1, 21, 77), ids(search("categoryId", "110", "facets", "{\"20\":[201,202]}")));
        assertEquals(List.of(21, 77), ids(search("categoryId", "110", "facets", "{\"20\":[201,202],\"10\":[102]}")));
        assertEquals(List.of(77), ids(search("categoryId", "110", "facets", "{\"20\":[201],\"10\":[102]}")));
    }
    @Test void combinesNumberManufacturerAndAdvertisedPrice() {
        assertEquals(List.of(77), ids(search("categoryId", "110", "manufacturerId", "5", "ranges", "{\"30\":{\"min\":\"8\"}}", "minPrice", "400.00", "maxPrice", "463.00")));
    }
    @Test void priceMatchesAnnouncedCashAmount() {
        var page = search("categoryId", "110", "minPrice", "178.99", "maxPrice", "178.99");
        assertEquals(List.of(1), ids(page));
        var p = page.get("content").get(0);
        assertEquals("199.99", p.get("basePrice").get("amount").asText());
        assertEquals("178.99", p.get("advertisedPrice").get("amount").asText());
        assertEquals("ADVERTISED_CASH", page.get("priceBasis").asText());
        assertEquals("0.01", page.get("priceBounds").get("minimum").asText());
        assertEquals("462.83", page.get("priceBounds").get("maximum").asText());
    }
    @Test void disjunctiveFacetCountsAndSelectedState() {
        var p = search("categoryId", "110", "facets", "{\"20\":[201],\"10\":[102]}", "includeFacets", "true");
        var socket = findFacet(p, 20);
        assertEquals(1, option(socket, 201).get("count").asInt());
        assertEquals(1, option(socket, 202).get("count").asInt());
        assertTrue(option(socket, 201).get("selected").asBoolean());
        assertFalse(option(socket, 202).get("selected").asBoolean());
        assertEquals(0, option(findFacet(p, 10), 103).get("count").asInt());
    }

    private JsonNode findFacet(JsonNode p, int id) {
        for (var f : p.get("facets")) if (f.path("attributeId").asInt() == id) return f;
        throw new AssertionError("Missing facet " + id);
    }

    private JsonNode option(JsonNode f, int id) {
        for (var o : f.get("options")) if (o.get("id").asInt() == id) return o;
        throw new AssertionError("Missing option " + id);
    }
    @Test void separateFacetEndpointUsesSameSemantics() {
        var p = get("/api/catalog/categories/110/facets");
        assertEquals("DISJUNCTIVE", p.get("countsMode").asText());
        assertEquals(7, p.get("totalElements").asInt());
        assertEquals(2, option(findFacet(p, 20), 201).get("count").asInt());
    }
    @Test void paginationAndSortingAreDeterministic() {
        var first = search("categoryId", "110", "sort", "price_asc", "size", "2", "page", "0");
        var second = search("categoryId", "110", "sort", "price_asc", "size", "2", "page", "1");
        assertEquals(List.of(9001, 9002), ids(first));
        assertEquals(List.of(9003, 9004), ids(second));
        assertEquals(7, first.get("totalElements").asInt());
        assertEquals(4, first.get("totalPages").asInt());
        assertEquals(ids(first), ids(search("categoryId", "110", "sort", "price_asc", "size", "2", "page", "0")));
    }
    @Test void pageBeyondEndPreservesTotal() {
        var p = search("categoryId", "110", "page", "2147483647", "size", "100");
        assertTrue(ids(p).isEmpty());
        assertEquals(7, p.get("totalElements").asInt());
    }
    @Test void visitsSortHasIdTiebreak() {
        assertEquals(9001, ids(search("categoryId", "110", "sort", "visits_desc")).get(0));
    }
    @Test void availabilityDistinguishesStock() {
        assertEquals(List.of(7), ids(search("categoryId", "120", "availability", "out-of-stock")));
        assertEquals(List.of(90), ids(search("categoryId", "120", "availability", "in-stock")));
        assertEquals(List.of(), ids(search("availability", "unknown")));
    }
    @Test void emptyCategoryIsNotMissing() {
        var p = search("categoryId", "250", "includeFacets", "true");
        assertEquals(0, p.get("totalElements").asInt());
        assertTrue(ids(p).isEmpty());
        assertTrue(p.get("priceBounds").get("minimum").isNull());
    }
    @Test void detailPreservesImagesAttributesAndUtf8() {
        var detail = get("/api/catalog/products/1");
        assertEquals(2, detail.get("images").size());
        assertFalse(detail.get("attributes").isEmpty());
        assertEquals("Processador Órion 東京 😀", get("/api/catalog/products/21").get("product").get("name").asText());
    }
    @Test void detailFallsBackToMainImage() {
        var d = get("/api/catalog/products/21");
        assertEquals(1, d.get("images").size());
        assertEquals("PRIMARY", d.get("images").get(0).get("source").asText());
    }
    @Test void relatedUsesRealPrimaryCategory() {
        var related = get("/api/catalog/products/1/related?limit=24");
        List<Integer> actual = new ArrayList<>();
        related.forEach(p -> actual.add(p.get("id").asInt()));
        assertEquals(List.of(9001, 9003, 9002, 9004, 21, 77), actual);
        assertFalse(actual.contains(7));
        assertFalse(actual.contains(90));
    }
    @ParameterizedTest @ValueSource(strings = {
        "/api/catalog/products/2147483647", "/api/catalog/products/2147483647/related", "/api/catalog/categories/2147483647/facets"
    }) void missingResourcesReturnProblem(String path) {
        var response = http.getForEntity(URI.create(http.getRootUri() + path), JsonNode.class);
        assertEquals(404, response.getStatusCode().value());
        assertEquals(404, response.getBody().get("status").asInt());
        assertFalse(response.getBody().toString().contains("SELECT"));
    }
    @ParameterizedTest @ValueSource(strings = {
        "categoryId=999999", "categoryId=300", "facets=%7B%2220%22:%5B999999%5D%7D", "categoryId=130&facets=%7B%2220%22:%5B201%5D%7D", "size=101", "sort=invalid", "minPrice=2&maxPrice=1"
    }) void rejectsBadSearch(String query) {
        var response = http.getForEntity(URI.create(http.getRootUri() + "/api/catalog/products?" + query), JsonNode.class);
        assertEquals(query.startsWith("categoryId=999999") || query.equals("categoryId=300") ? 404 : 400, response.getStatusCode().value());
    }
    @ParameterizedTest @ValueSource(strings = {
        "products", "images", "section", "subsection", "brands", "departments", "categories", "productCategory"
    }) void legacyGetRemainsAvailable(String resource) {
        assertTrue(get("/api/" + resource).isArray());
    }
    @Test void multipleClassificationDoesNotDuplicateProducts() throws Exception {
        try(Connection c = owner()) {
            c.setAutoCommit(false);
            try(var s = c.createStatement()) {
                s.execute("INSERT INTO catalog.product_category VALUES(1,114,false)");
                assertEquals(1, scalar(s, "SELECT count(*) FROM catalog.matching_products(110) WHERE product_id=1"));
            }
            finally {
                c.rollback();
            }
        }
    }
    @Test void forbidsCycles() throws Exception {
        refuses("UPDATE catalog.category SET parent_id=114 WHERE id=100", "23514");
    }
    @Test void forbidsMissingParent() throws Exception {
        refuses("INSERT INTO catalog.category(name,slug,parent_id) VALUES('x','missing-parent',999999)", "23503");
    }
    @Test void forbidsSecondPrincipal() throws Exception {
        refuses("INSERT INTO catalog.product_category VALUES(1,120,true)", "23505");
    }
    @Test void publishedProductRequiresPrincipal() throws Exception {
        refuses("DELETE FROM catalog.product_category WHERE product_id=1 AND is_primary", "23514");
    }
    @Test void forbidsWrongOptionDimension() throws Exception {
        refuses("INSERT INTO catalog.product_attribute_enum VALUES(1,20,101)", "23503");
    }
    @Test void forbidsInapplicableAttribute() throws Exception {
        refuses("INSERT INTO catalog.product_attribute_number VALUES(7,30,8)", "23514");
    }
    @Test void forbidsWrongValueType() throws Exception {
        refuses("INSERT INTO catalog.product_attribute_number VALUES(1,20,8)", "23514");
    }
    @Test void forbidsExtraPrecision() throws Exception {
        refuses("UPDATE catalog.product_attribute_number SET value=3.7001 WHERE product_id=1 AND attribute_id=40", "23514");
    }
    @Test void inactiveAncestorHidesProductButKeepsLegacy() throws Exception {
        try(Connection c = owner()) {
            c.setAutoCommit(false);
            try(var s = c.createStatement()) {
                s.execute("UPDATE catalog.category SET active=false WHERE id=100");
                assertEquals(0, scalar(s, "SELECT count(*) FROM catalog.matching_products(NULL) WHERE product_id=1"));
                assertEquals(1, scalar(s, "SELECT count(*) FROM catalog.product WHERE id=1"));
            }
            finally {
                c.rollback();
            }
        }
    }
    @Test void supportsDepthBeyondLegacyLevels() throws Exception {
        try(Connection c = owner()) {
            c.setAutoCommit(false);
            try(var s = c.createStatement()) {
                for (int i = 0; i < 55; i ++) s.execute("INSERT INTO catalog.category(id,name,slug,parent_id) VALUES(" +(10000 + i) + ",'depth','depth-" + i + "'," +(i == 0 ? 100 : 9999 + i) + ")");
                assertEquals(55, scalar(s, "SELECT depth FROM catalog.category_path WHERE id=10054"));
            }
            finally {
                c.rollback();
            }
        }
    }
    @Test void runtimeCannotWriteCatalogOrPrices() {
        assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.update("UPDATE catalog.category SET name='x' WHERE id=110"));
        assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.update("UPDATE catalog.product SET base_price=0 WHERE id=1"));
        assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.execute("CREATE TEMP TABLE forbidden(id int)"));
    }
    @Test void getsDoNotIncrementAndPostUsesSameCanonicalCounter() throws Exception {
        int before = jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=1", Integer.class);
        try {
            get("/api/catalog/products/1");
            get("/api/catalog/products/1/related");
            search("categoryId", "110");
            assertEquals(before, jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=1", Integer.class));
            assertEquals(204, http.postForEntity("/api/products/1/visits", null, Void.class).getStatusCode().value());
            assertEquals(before + 1, get("/api/catalog/products/1").get("product").get("visits").asInt());
        }
        finally {
            restoreVisits(1, before);
        }
    }
    @Test void concurrentVisitsRemainAtomic() throws Exception {
        int before = jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=9001", Integer.class);
        var pool = Executors.newFixedThreadPool(10);
        try {
            List<Callable<Integer>> work = new ArrayList<>();
            for (int i = 0; i < 50; i ++) work.add(() -> http.postForEntity("/api/products/9001/visits", null, Void.class).getStatusCode().value());
            for (var response : pool.invokeAll(work)) assertEquals(204, response.get());
            assertEquals(before + 50, jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=9001", Integer.class));
            assertEquals(before + 50, get("/api/catalog/products/9001").get("product").get("visits").asInt());
        }
        finally {
            pool.shutdownNow();
            restoreVisits(9001, before);
        }
    }
    private int scalar(Statement statement, String query) throws SQLException {
        try(var result = statement.executeQuery(query)) {
            assertTrue(result.next());
            return result.getInt(1);
        }
    }
    private void restoreVisits(int id, int value) throws Exception {
        try(Connection c = owner(); var s = c.prepareStatement("UPDATE catalog.product SET visits=? WHERE id=?")) {
            s.setInt(1, value);
            s.setInt(2, id);
            assertEquals(1, s.executeUpdate());
        }
    }

    @Autowired jakarta.persistence.EntityManager entityManager;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Test
    void jpaRelationshipsUseCanonicalProductAndTypedOption() {
        var transaction = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            var metadata = entityManager.find(com.Kabum.catalog.model.CatalogProduct.class, 1);
            assertEquals(1, metadata.getId());
            assertEquals("Aurora", metadata.getManufacturer().getName());
            var value = entityManager.find(com.Kabum.catalog.model.ProductEnumValue.class,
                new com.Kabum.catalog.model.ProductEnumValue.Key(1, 20, 201));
            assertEquals("AM5", value.getOption().getLabel());
            assertEquals("Hardware", entityManager.find(com.Kabum.catalog.model.Category.class, 110).getParent().getName());
        });
    }

    @Test
    void repeatedReadsShareSnapshotWhileAnotherConnectionCommits() throws Exception {
        java.math.BigDecimal original = jdbc.queryForObject("SELECT base_price FROM catalog.product WHERE id=1", java.math.BigDecimal.class);
        var transaction = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        transaction.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_REPEATABLE_READ);
        transaction.setReadOnly(true);
        try {
            transaction.executeWithoutResult(status -> {
                String initial = repository.product(1).orElseThrow().advertisedPrice().amount();
                try (Connection c = owner(); var statement = c.prepareStatement("UPDATE catalog.product SET base_price=? WHERE id=1")) {
                    statement.setBigDecimal(1, original.add(new java.math.BigDecimal("100")));
                    assertEquals(1, statement.executeUpdate());
                } catch (Exception error) {
                    throw new IllegalStateException(error);
                }
                assertEquals(initial, repository.product(1).orElseThrow().advertisedPrice().amount());
            });
            assertEquals(original.add(new java.math.BigDecimal("100")), jdbc.queryForObject("SELECT base_price FROM catalog.product WHERE id=1", java.math.BigDecimal.class));
        } finally {
            try (Connection c = owner(); var statement = c.prepareStatement("UPDATE catalog.product SET base_price=? WHERE id=1")) {
                statement.setBigDecimal(1, original);
                assertEquals(1, statement.executeUpdate());
            }
        }
    }

    @Test
    void unknownStockIsDistinctFromUnavailable() throws Exception {
        Integer original = jdbc.queryForObject("SELECT stock_quantity FROM catalog.product WHERE id=1", Integer.class);
        try {
            ownerUpdate("UPDATE catalog.product SET stock_quantity=NULL WHERE id=1");
            assertEquals(List.of(1), ids(search("availability", "unknown")));
            assertEquals("unknown", get("/api/catalog/products/1").get("product").get("availability").asText());
        } finally {
            ownerUpdate("UPDATE catalog.product SET stock_quantity=" + original + " WHERE id=1");
        }
    }

    @Test
    void draftIsHiddenFromNewEndpointsWithoutRemovingLegacyProduct() throws Exception {
        try {
            ownerUpdate("UPDATE catalog.product SET published=false WHERE id=1");
            assertEquals(404, http.getForEntity("/api/catalog/products/1", JsonNode.class).getStatusCode().value());
            assertFalse(ids(search("categoryId", "110")).contains(1));
            assertEquals(12, get("/api/products").size());
        } finally {
            ownerUpdate("UPDATE catalog.product SET published=true WHERE id=1");
        }
    }

    @Test
    void productWithoutAnyImageReturnsEmptyCollection() throws Exception {
        String original = jdbc.queryForObject("SELECT url FROM catalog.product_image WHERE product_id=21 AND is_primary", String.class);
        int imageId = jdbc.queryForObject("SELECT id FROM catalog.product_image WHERE product_id=21 AND is_primary", Integer.class);
        try {
            ownerUpdate("DELETE FROM catalog.product_image WHERE product_id=21 AND is_primary");
            assertTrue(get("/api/catalog/products/21").get("images").isEmpty());
        } finally {
            try (Connection c = owner(); var statement = c.prepareStatement("INSERT INTO catalog.product_image(id,product_id,url,display_order,is_primary,source) VALUES("+imageId+",21,?,0,true,'PRIMARY')")) {
                statement.setString(1, original);
                assertEquals(1, statement.executeUpdate());
            }
        }
    }

    @Test
    void imageCannotReferenceMissingProduct() throws Exception {
        refuses("INSERT INTO catalog.product_image(id,product_id,url,display_order,source) VALUES(999999,999999,'/fake.png',0,'COLLECTION')", "23503");
    }

    private void ownerUpdate(String sql) throws Exception {
        try (Connection c = owner(); var statement = c.createStatement()) {
            assertEquals(1, statement.executeUpdate(sql));
        }
    }

    @Test
    void normalizedVisitsIncrementWithoutTakingStructuralLock() throws Exception {
        int original = jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=9004", Integer.class);
        long revision;
        try (Connection c = owner(); var statement = c.createStatement()) {
            assertEquals(1, statement.executeUpdate("UPDATE catalog.product SET visits=0 WHERE id=9004"));
            try (var row = statement.executeQuery("SELECT revision FROM catalog.write_guard")) {
                assertTrue(row.next());
                revision = row.getLong(1);
            }
        }
        try {
            assertEquals(0, get("/api/catalog/products/9004").get("product").get("visits").asInt());
            assertEquals(204, http.postForEntity("/api/products/9004/visits", null, Void.class).getStatusCode().value());
            assertEquals(1, jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=9004", Integer.class));
            try (Connection c = owner(); var statement = c.createStatement(); var row = statement.executeQuery("SELECT revision FROM catalog.write_guard")) {
                assertTrue(row.next());
                assertEquals(revision, row.getLong(1));
            }
        } finally {
            restoreVisits(9004, original);
        }
    }

    @Test
    void catalogProjectionDoesNotDuplicateCommercialState() {
        assertEquals("r", jdbc.queryForObject("SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass", String.class));
        assertEquals("r", jdbc.queryForObject("SELECT relkind::text FROM pg_class WHERE oid='catalog.product_image'::regclass", String.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM information_schema.columns WHERE table_schema='catalog' AND table_name='product_metadata' AND column_name IN ('base_price','base_price','visits','stock_quantity')", Integer.class));
    }

    static Stream<Arguments> invalidCatalogWrites() {
        return Stream.of(
            Arguments.of("UPDATE catalog.attribute_definition SET value_type='text' WHERE id=20", "23514"),
            Arguments.of("UPDATE catalog.attribute_definition SET unit_id=2 WHERE id=40", "23514"),
            Arguments.of("INSERT INTO catalog.product_attribute_enum VALUES(1,20,202)", "23514"),
            Arguments.of("DELETE FROM catalog.category_attribute WHERE category_id=110 AND attribute_id=30", "23514"),
            Arguments.of("UPDATE catalog.product_attribute_number SET value=6.5 WHERE product_id=1 AND attribute_id=30", "23514"),
            Arguments.of("INSERT INTO catalog.product_attribute_text VALUES(1,30,'invalid')", "23514"),
            Arguments.of("INSERT INTO catalog.product_category VALUES(1,110,false)", "23505"),
            Arguments.of("UPDATE catalog.product SET stock_quantity=-1 WHERE id=1", "23514"),
            Arguments.of("UPDATE catalog.product SET base_price='NaN'::double precision WHERE id=1", "23514"),
            Arguments.of("UPDATE catalog.product SET visits=-1 WHERE id=1", "23514"),
            Arguments.of("UPDATE catalog.product SET name='' WHERE id=1", "23514"),
            Arguments.of("DELETE FROM catalog.category WHERE id=100", "23503")
        );
    }

    @ParameterizedTest
    @MethodSource("invalidCatalogWrites")
    void rejectsInvalidCatalogMutation(String sql, String state) throws Exception {
        refuses(sql, state);
    }

    @Test
    void inactiveOptionCannotBeSelected() throws Exception {
        try {
            ownerUpdate("UPDATE catalog.attribute_option SET active=false WHERE id=201");
            var uri = UriComponentsBuilder.fromHttpUrl(http.getRootUri() + "/api/catalog/products")
                .queryParam("categoryId", "110").queryParam("facets", "{\"20\":[201]}").build().encode().toUri();
            assertEquals(400, http.getForEntity(uri, JsonNode.class).getStatusCode().value());
            assertFalse(findFacet(get("/api/catalog/categories/110/facets"), 20).get("options").toString().contains("AM5"));
        } finally {
            ownerUpdate("UPDATE catalog.attribute_option SET active=true WHERE id=201");
        }
    }

    @Test
    void multivaluedAttributeDoesNotDuplicateCardsOrOptionCounts() throws Exception {
        try {
            ownerUpdate("INSERT INTO catalog.product_attribute_enum VALUES(1,10,102)");
            var page = search("categoryId", "110", "facets", "{\"10\":[101,102]}", "includeFacets", "true");
            assertEquals(List.of(1,21,77), ids(page));
            assertEquals(1, option(findFacet(page,10),101).get("count").asInt());
            assertEquals(3, option(findFacet(page,10),102).get("count").asInt());
            assertEquals(List.of(1,77), ids(search("categoryId", "110", "facets", "{\"10\":[101,102],\"20\":[201]}")));
        } finally {
            ownerUpdate("DELETE FROM catalog.product_attribute_enum WHERE product_id=1 AND attribute_id=10 AND option_id=102");
        }
    }

    @Test
    void overlappingClassificationsReturnEachProductOnceThroughHttp() throws Exception {
        try {
            ownerUpdate("INSERT INTO catalog.product_category VALUES(1,114,false)");
            var page = search("categoryId", "110");
            assertEquals(List.of(1,21,77,9001,9002,9003,9004), ids(page));
            assertEquals(7, page.get("totalElements").asInt());
            assertEquals(List.of(1), ids(search("categoryId", "114")));
        } finally {
            ownerUpdate("DELETE FROM catalog.product_category WHERE product_id=1 AND category_id=114 AND NOT is_primary");
        }
    }

    @Test
    void facetOptionsFollowDisplayOrderInsteadOfTheirIds() throws Exception {
        try {
            ownerUpdate("UPDATE catalog.attribute_option SET display_order=2 WHERE id=201");
            ownerUpdate("UPDATE catalog.attribute_option SET display_order=0 WHERE id=203");
            List<Integer> ordered = new ArrayList<>();
            findFacet(get("/api/catalog/categories/110/facets"),20).get("options")
                .forEach(option -> ordered.add(option.get("id").asInt()));
            assertEquals(List.of(203,202,201), ordered);
        } finally {
            ownerUpdate("UPDATE catalog.attribute_option SET display_order=0 WHERE id=201");
            ownerUpdate("UPDATE catalog.attribute_option SET display_order=2 WHERE id=203");
        }
    }

    @Test
    void legacyAuditRetainsUnmappedManufacturersWithoutGuessing() throws Exception {
        try (Connection c = owner(); var statement = c.createStatement()) {
            assertEquals(4, scalar(statement,"SELECT count(*) FROM migration.audit_legacy() WHERE code='MANUFACTURER_UNMAPPED'"));
            assertEquals(4, scalar(statement,"SELECT count(*) FROM catalog.product WHERE manufacturer_id IS NULL"));
        }
    }

    @Test
    void legacyAuditDetectsConflictingBrandWithoutRewritingCatalog() throws Exception {
        try (Connection c = owner()) {
            c.setAutoCommit(false);
            try (var statement = c.createStatement()) {
                assertEquals(18, scalar(statement,"SELECT manufacturer_id FROM migration.manufacturer_alias WHERE legacy_text='Órion'"));
                assertEquals(1, statement.executeUpdate("UPDATE legacy.product SET maker='Órion' WHERE id_product=1"));
                assertEquals(1, scalar(statement,"SELECT count(*) FROM migration.audit_legacy() WHERE code='MANUFACTURER_FACET_CONFLICT' AND legacy_id=1"));
                assertEquals(5, scalar(statement,"SELECT manufacturer_id FROM catalog.product WHERE id=1"));
            } finally {
                c.rollback();
            }
        }
    }
}
