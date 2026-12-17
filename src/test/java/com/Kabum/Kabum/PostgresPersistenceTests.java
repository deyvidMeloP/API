package com.Kabum.Kabum;

import com.Kabum.Kabum.Entity.Product;
import com.Kabum.Kabum.Repository.*;
import com.Kabum.Kabum.Service.ProductVisitService;
import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres")
@ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named = "KABUM_ISOLATED_DATABASE", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
class PostgresPersistenceTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired ProductRepo products;
    @Autowired ImagesRepo images;
    @Autowired BrandsRepo brands;
    @Autowired DepartmentsRepo departments;
    @Autowired SectionRepo sections;
    @Autowired SubsectionRepo subsections;
    @Autowired CategoriesRepo categories;
    @Autowired ProductCategoryRepo productCategories;
    @Autowired ProductVisitService service;
    @Autowired TestRestTemplate http;
    @Autowired Environment environment;
    @Autowired PlatformTransactionManager transactions;

    @BeforeEach
    void verifyIsolatedDestination() {
        assertEquals("kabum_test", jdbc.queryForObject("select current_database()", String.class));
        assertEquals("kabum_test", jdbc.queryForObject("select current_user", String.class));
        assertEquals("127.0.0.1", jdbc.queryForObject("select host(inet_server_addr())", String.class));
        assertEquals(5433, jdbc.queryForObject("select inet_server_port()", Integer.class));
        assertEquals(required("KABUM_TEST_CLUSTER_NAME"), jdbc.queryForObject("select current_setting('cluster_name')", String.class));
        assertEquals("validate", environment.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals("never", environment.getProperty("spring.sql.init.mode"));
    }

    private String required(String name) {
        String value = environment.getProperty(name);
        assertNotNull(value, "Configuração exclusiva de teste ausente: " + name);
        assertFalse(value.isBlank());
        return value;
    }

    private Connection ownerConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(required("KABUM_TEST_DB_URL"), "kabum_owner", required("KABUM_TEST_SCHEMA_OWNER_PASSWORD"));
        try {
            try (PreparedStatement check = connection.prepareStatement("select current_database(), current_user, current_setting('cluster_name'), host(inet_server_addr()), inet_server_port()"); ResultSet row = check.executeQuery()) {
                assertTrue(row.next());
                assertEquals("kabum_test", row.getString(1));
                assertEquals("kabum_owner", row.getString(2));
                assertEquals(required("KABUM_TEST_CLUSTER_NAME"), row.getString(3));
                assertEquals("127.0.0.1", row.getString(4));
                assertEquals(5433, row.getInt(5));
            }
            return connection;
        } catch (Throwable failure) {
            connection.close();
            throw failure;
        }
    }

    private void ownerUpdate(String sql, Object... values) throws SQLException {
        try (Connection connection = ownerConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int index = 0; index < values.length; index++) statement.setObject(index + 1, values[index]);
                statement.executeUpdate();
            }
        }
    }

    static Stream<Arguments> resources() {
        return Stream.of(Arguments.of("products", 12), Arguments.of("images", 5), Arguments.of("brands", 2),
            Arguments.of("departments", 8), Arguments.of("section", 2), Arguments.of("subsection", 4),
            Arguments.of("categories", 14), Arguments.of("productCategory", 11));
    }

    @ParameterizedTest
    @MethodSource("resources")
    void readsEveryResourceFromPostgresql(String resource, int expected) {
        var response = http.getForEntity("/api/" + resource, JsonNode.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isArray());
        assertEquals(expected, response.getBody().size());
    }

    @Test
    void repositoriesReadTheirRealTablesAndMissingIds() {
        assertEquals(List.of(12L, 5L, 2L, 8L, 2L, 4L, 14L, 11L), List.of(products.count(), images.count(), brands.count(), departments.count(), sections.count(), subsections.count(), categories.count(), productCategories.count()));
        assertEquals(7, products.findById(7).orElseThrow().getIdProduct());
        assertEquals(1, images.findById(109).orElseThrow().getProductId());
        assertEquals("Aurora", brands.findById(5).orElseThrow().getBrName());
        assertEquals(50, departments.findById(140).orElseThrow().getProductId());
        assertEquals("HARDWARE", sections.findById(10).orElseThrow().getName());
        assertEquals(420, subsections.findById(421).orElseThrow().getParentId());
        assertEquals(1000, categories.findById(1050).orElseThrow().getParentId());
        assertEquals(77, productCategories.findById(32).orElseThrow().getIdProduct());
        for (var repository : List.of(products, images, brands, departments, sections, subsections, categories, productCategories)) assertFalse(repository.existsById(-999));
        assertTrue(products.findById(-999).isEmpty());
    }

    @Test
    void legacyNullCanBeReadWithoutChangingStorage() throws Exception {
        ownerUpdate("update product set visits_product=null where id_product=9004");
        assertNull(jdbc.queryForObject("select visits_product from product where id_product=9004", Integer.class));
        Product product = products.findById(9004).orElseThrow();
        assertEquals(0, product.getVisits());
        assertNull(jdbc.queryForObject("select visits_product from product where id_product=9004", Integer.class));
        var response = http.getForEntity("/api/products", JsonNode.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        JsonNode item = Stream.of(response.getBody()).flatMap(node -> java.util.stream.StreamSupport.stream(node.spliterator(), false)).filter(node -> node.path("idProduct").asInt() == 9004).findFirst().orElseThrow();
        assertTrue(item.path("visits").isInt());
        assertEquals(0, item.path("visits").asInt());
    }

    @Test
    void coalesceIncrementsLegacyNullWithoutMaterializingItFirst() throws Exception {
        ownerUpdate("update product set visits_product=null where id_product=9004");
        try {
            service.registerProductVisit(9004);
            assertEquals(1, jdbc.queryForObject("select visits_product from product where id_product=9004", Integer.class));
            assertEquals(1, products.findById(9004).orElseThrow().getVisits());
        } finally {
            ownerUpdate("update product set visits_product=null where id_product=9004");
        }
    }

    @Test
    void ownerPersistsCommittedRowAndRuntimeRepositoryReadsIt() throws Exception {
        ownerUpdate("insert into product (id_product,name_product,price,stock_quantity,discount,visits_product,sc_id,sbc_id) values (9901,?,1234.56,3,7.25,0,10,101)", "Teste Café 50% / 東京 😀");
        try {
            Product row = products.findById(9901).orElseThrow();
            assertEquals("Teste Café 50% / 東京 😀", row.getName_Product());
            assertEquals(0, new java.math.BigDecimal("1234.56").compareTo(row.getPrice()));
            assertEquals(7.25, row.getDiscount());
            assertEquals(3, row.getStock_Quantity());
            assertNull(row.getMaker());
            assertNull(row.getDelivery());
            assertNull(row.getImageUrl());
        } finally {
            ownerUpdate("delete from product where id_product=9901");
        }
        assertTrue(products.findById(9901).isEmpty());
    }

    @Test
    void nullableWrapperFieldsRoundTripAsSqlNull() throws Exception {
        ownerUpdate("insert into product (id_product,name_product,visits_product,sc_id,sbc_id) values (9902,'Nullable fixture',0,10,101)");
        try {
            Product row = products.findById(9902).orElseThrow();
            assertNull(row.getPrice());
            assertNull(row.getStock_Quantity());
            assertNull(row.getDiscount());
            assertNull(row.getImageUrl());
        } finally {
            ownerUpdate("delete from product where id_product=9902");
        }
    }

    @Test
    void transactionalVisitCanBeRolledBack() {
        int initial = jdbc.queryForObject("select visits_product from product where id_product=9001", Integer.class);
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            service.registerProductVisit(9001);
            assertEquals(initial + 1, jdbc.queryForObject("select visits_product from product where id_product=9001", Integer.class));
            status.setRollbackOnly();
        });
        assertEquals(initial, jdbc.queryForObject("select visits_product from product where id_product=9001", Integer.class));
    }

    @Test
    void ownerTransactionRollbackDoesNotPublishRow() throws Exception {
        try (Connection connection = ownerConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("insert into product (id_product,name_product,visits_product) values (9903,'Rollback fixture',0)")) {
                assertEquals(1, statement.executeUpdate());
            }
            connection.rollback();
        }
        assertTrue(products.findById(9903).isEmpty());
    }

    @Test
    void relationshipsAreConsistentAndIdsAreSparse() {
        assertEquals(0, jdbc.queryForObject("select count(*) from product_category pc left join product p on p.id_product=pc.id_product left join categories c on c.ct_id=pc.ct_id where p.id_product is null or c.ct_id is null", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from categories c left join categories parent on parent.ct_id=c.parent_id where c.parent_id<>0 and parent.ct_id is null", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from images i left join product p on p.id_product=i.product_id where p.id_product is null", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from product p left join section s on s.sc_id=p.sc_id left join subsection sub on sub.sbc_id=p.sbc_id where s.sc_id is null or sub.sbc_id is null or sub.sc_id<>p.sc_id", Integer.class));
        assertEquals(List.of(1, 77), jdbc.queryForList("select id_product from product_category where ct_id=1010 order by id_product", Integer.class));
        assertEquals(List.of(21, 77), jdbc.queryForList("select id_product from product_category where ct_id=2090 order by id_product", Integer.class));
        assertEquals(2, images.findAll().stream().filter(image -> image.getProductId() == 1).count());
        assertEquals(0, images.findAll().stream().filter(image -> image.getProductId() == 21).count());
        assertEquals(0, products.findById(7).orElseThrow().getStock_Quantity());
    }

    @Test
    void floatingPointMappingKeepsCurrentValuesButIsNotExactDecimalArithmetic() {
        assertEquals(0, new java.math.BigDecimal("1234.56").compareTo(products.findById(7).orElseThrow().getPrice()));
        assertFalse(jdbc.queryForObject("select (0.1::double precision+0.2::double precision)=0.3::double precision", Boolean.class));
    }

    @Test
    void runtimeHasOnlyReadAndVisitColumnPrivileges() {
        Map<String, Object> role = jdbc.queryForMap("select rolsuper,rolcreatedb,rolcreaterole,rolreplication,rolbypassrls from pg_roles where rolname=current_user");
        assertTrue(role.values().stream().allMatch(value -> Boolean.FALSE.equals(value)));
        assertFalse(jdbc.queryForObject("select pg_has_role(current_user,'kabum_owner','MEMBER')", Boolean.class));
        assertFalse(jdbc.queryForObject("select has_database_privilege(current_user,current_database(),'CREATE') or has_database_privilege(current_user,current_database(),'TEMP')", Boolean.class));
        assertFalse(jdbc.queryForObject("select has_schema_privilege(current_user,'public','CREATE')", Boolean.class));
        assertTrue(jdbc.queryForObject("select has_column_privilege(current_user,'product','visits_product','UPDATE')", Boolean.class));
        assertFalse(jdbc.queryForObject("select has_column_privilege(current_user,'product','price','UPDATE')", Boolean.class));
        assertFalse(jdbc.queryForObject("select has_table_privilege(current_user,'product','INSERT') or has_table_privilege(current_user,'product','DELETE') or has_table_privilege(current_user,'product','TRUNCATE')", Boolean.class));
        assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.update("update product set price=0 where id_product=1"));
        assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.execute("create table forbidden_fixture (id integer)"));
        assertThrows(org.springframework.dao.DataAccessException.class, () -> products.saveAndFlush(new Product(9904, "Forbidden fixture", java.math.BigDecimal.ONE, 1, java.math.BigDecimal.ZERO, "Fixture", "Fixture", "", 0L, 10, 101)));
        assertFalse(products.existsById(9904));
    }

    @Test
    void realVisitHttpErrorsDoNotChangeExistingProduct() {
        int initial = jdbc.queryForObject("select visits_product from product where id_product=9001", Integer.class);
        assertEquals(HttpStatus.NOT_FOUND, http.postForEntity("/api/products/999999/visits", null, Void.class).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, http.postForEntity("/api/products/not-an-id/visits", null, Void.class).getStatusCode());
        assertEquals(initial, jdbc.queryForObject("select visits_product from product where id_product=9001", Integer.class));
    }
}
