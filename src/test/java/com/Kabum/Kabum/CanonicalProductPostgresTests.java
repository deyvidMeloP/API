package com.Kabum.Kabum;

import java.math.BigDecimal;
import java.sql.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog")
@ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named="KABUM_CATALOG_EXPERIMENTAL",matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","kabum.catalog.enabled=true"})
class CanonicalProductPostgresTests {
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;

    private Connection owner() throws SQLException {
        Connection connection=DriverManager.getConnection(System.getenv("KABUM_TEST_DB_URL"),"catalog_lab_owner",environment.getRequiredProperty("KABUM_CATALOG_OWNER_PASSWORD"));
        try(var statement=connection.createStatement();var rows=statement.executeQuery("SELECT current_database(),inet_server_port(),(SELECT system_identifier::text FROM pg_control_system())")) {
            assertTrue(rows.next());assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"),rows.getString(1));assertEquals(5434,rows.getInt(2));assertEquals("7713353416774040604",rows.getString(3));
        }
        connection.setAutoCommit(false);
        return connection;
    }

    static Stream<Arguments> invalidValues() {
        return Stream.of(
            Arguments.of("UPDATE catalog.product SET base_price=-0.01 WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET base_price='NaN'::numeric WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET base_price=1000000000000 WHERE id=1","22003"),
            Arguments.of("UPDATE catalog.product SET discount_percent=-0.01 WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET base_price=999999999999.999999,discount_percent=0 WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET discount_percent=100.000001 WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET visits=NULL WHERE id=1","23502"),
            Arguments.of("UPDATE catalog.product SET visits=9007199254740992 WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET stock_quantity=-1 WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET sku=' ' WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET slug='invalid slug' WHERE id=1","23514"),
            Arguments.of("UPDATE catalog.product SET manufacturer_id=2147483647 WHERE id=1","23503"),
            Arguments.of("UPDATE catalog.product_image SET url=' ' WHERE id=101","23514"),
            Arguments.of("INSERT INTO catalog.product_image(product_id,url,display_order,source,is_primary) VALUES(1,'/other.png',99,'PRIMARY',true)","23505"),
            Arguments.of("INSERT INTO catalog.product_image(product_id,url,display_order,source) VALUES(1,'/other.png',0,'COLLECTION')","23505"),
            Arguments.of("INSERT INTO catalog.product_image(product_id,url,display_order,source) VALUES(2147483647,'/other.png',0,'COLLECTION')","23503")
        );
    }

    @ParameterizedTest @MethodSource("invalidValues")
    void refusesInvalidCanonicalData(String sql,String state) throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            try {assertEquals(state,assertThrows(SQLException.class,()->statement.executeUpdate(sql)).getSQLState());}
            finally {connection.rollback();}
        }
    }

    @ParameterizedTest @CsvSource({"149.95,10,134.96","0.000001,0,0.00","999999999999.999999,10,900000000000.00","1.005,0,1.01","1,100,0.00","1.123456,7.123456,1.04"})
    void generatedCashPriceUsesExactDecimals(String price,String discount,String expected) throws Exception {
        try(var connection=owner();var statement=connection.prepareStatement("UPDATE catalog.product SET base_price=?,discount_percent=? WHERE id=1 RETURNING base_price,discount_percent,advertised_price")) {
            try {statement.setBigDecimal(1,new BigDecimal(price));statement.setBigDecimal(2,new BigDecimal(discount));try(var rows=statement.executeQuery()) {assertTrue(rows.next());assertEquals(0,new BigDecimal(price).compareTo(rows.getBigDecimal(1)));assertEquals(0,new BigDecimal(discount).compareTo(rows.getBigDecimal(2)));assertEquals(expected,rows.getBigDecimal(3).toPlainString());}}
            finally {connection.rollback();}
        }
    }

    @Test void nullPriceStaysNullAndNullDiscountRetainsZeroDiscountSemantics() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            try {statement.executeUpdate("UPDATE catalog.product SET base_price=NULL,discount_percent=NULL WHERE id=1");try(var rows=statement.executeQuery("SELECT advertised_price FROM catalog.product WHERE id=1")){assertTrue(rows.next());assertNull(rows.getBigDecimal(1));}
                statement.executeUpdate("UPDATE catalog.product SET base_price=149.95 WHERE id=1");try(var rows=statement.executeQuery("SELECT advertised_price FROM catalog.product WHERE id=1")){assertTrue(rows.next());assertEquals("149.95",rows.getBigDecimal(1).toPlainString());}}
            finally {connection.rollback();}
        }
    }

    @Test void identityAdvancesPastPreservedIdsAndNamesMayRepeat() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            try {try(var rows=statement.executeQuery("INSERT INTO catalog.product(name,slug) VALUES('Processador Aurora 100','identity-proof') RETURNING id")){assertTrue(rows.next());assertTrue(rows.getInt(1)>9004);}}
            finally {connection.rollback();}
        }
    }

    @Test void skuIsOptionalAndUniqueWhenProvided() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            try {statement.executeUpdate("UPDATE catalog.product SET sku='INTERNAL-PROOF' WHERE id=1");assertEquals("23505",assertThrows(SQLException.class,()->statement.executeUpdate("UPDATE catalog.product SET sku='INTERNAL-PROOF' WHERE id=7")).getSQLState());}
            finally {connection.rollback();}
        }
    }

    @Test void visitCapacityIsLargerThanIntegerAndOverflowCannotWrap() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            try {statement.executeUpdate("UPDATE catalog.product SET visits=2147483647 WHERE id=9001");try(var rows=statement.executeQuery("SELECT catalog.increment_product_visits(9001)")){assertTrue(rows.next());assertEquals(1,rows.getInt(1));}try(var rows=statement.executeQuery("SELECT visits FROM catalog.product WHERE id=9001")){assertTrue(rows.next());assertEquals(2147483648L,rows.getLong(1));}
                statement.executeUpdate("UPDATE catalog.product SET visits=9007199254740991 WHERE id=9001");assertEquals("23514",assertThrows(SQLException.class,()->statement.executeQuery("SELECT catalog.increment_product_visits(9001)")).getSQLState());}
            finally {connection.rollback();}
        }
    }

    @Test void runtimeCanOnlyReadAndIncrement() {
        assertFalse(jdbc.queryForObject("SELECT has_table_privilege(current_user,'catalog.product','UPDATE')",Boolean.class));
        assertFalse(jdbc.queryForObject("SELECT has_table_privilege(current_user,'catalog.product_image','INSERT')",Boolean.class));
        assertFalse(jdbc.queryForObject("SELECT has_schema_privilege(current_user,'catalog','CREATE')",Boolean.class));
        assertFalse(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM pg_proc p CROSS JOIN LATERAL aclexplode(coalesce(p.proacl,acldefault('f',p.proowner))) a WHERE p.oid='catalog.increment_product_visits(integer)'::regprocedure AND a.grantee=0 AND a.privilege_type='EXECUTE')",Boolean.class));
    }

    @Test void structuralGuardRejectsAStaleConcurrentAttributeAssignment() throws Exception {
        int attribute=8809601;
        try(var setup=owner();var statement=setup.createStatement()) {
            statement.executeUpdate("INSERT INTO catalog.attribute_definition(id,code,name,value_type,numeric_scale) VALUES("+attribute+",'concurrency_proof','Concurrency proof','number',0)");
            statement.executeUpdate("INSERT INTO catalog.category_attribute(category_id,attribute_id) VALUES(110,"+attribute+")");
            setup.commit();
        }
        var pool=java.util.concurrent.Executors.newSingleThreadExecutor();
        try(var first=owner();var second=owner();var a=first.createStatement();var b=second.createStatement()) {
            second.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            int secondPid;
            try(var rows=b.executeQuery("SELECT pg_backend_pid(),count(*) OVER() FROM catalog.category_attribute WHERE attribute_id="+attribute)){assertTrue(rows.next());secondPid=rows.getInt(1);}
            a.executeUpdate("DELETE FROM catalog.category_attribute WHERE attribute_id="+attribute);
            var write=pool.submit(()->{try {b.executeUpdate("INSERT INTO catalog.product_attribute_number VALUES(1,"+attribute+",1)");second.commit();return "committed";}catch(SQLException error){second.rollback();return error.getSQLState();}});
            boolean blocked=false;
            long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
            while(System.nanoTime()<deadline) {
                try(var rows=a.executeQuery("SELECT cardinality(pg_blocking_pids("+secondPid+"))>0")){assertTrue(rows.next());blocked=rows.getBoolean(1);}
                if(blocked)break;
                Thread.sleep(20);
            }
            assertTrue(blocked);
            first.commit();
            assertEquals("40001",write.get(10,java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM catalog.product_attribute_number WHERE attribute_id=?",Integer.class,attribute));
        } finally {
            pool.shutdownNow();
            try(var cleanup=owner();var statement=cleanup.createStatement()) {
                statement.executeUpdate("DELETE FROM catalog.product_attribute_number WHERE attribute_id="+attribute);
                statement.executeUpdate("DELETE FROM catalog.category_attribute WHERE attribute_id="+attribute);
                statement.executeUpdate("DELETE FROM catalog.attribute_definition WHERE id="+attribute);
                cleanup.commit();
            }
        }
    }

    @Autowired org.springframework.boot.test.web.client.TestRestTemplate http;

    @Test void httpVisitAndDetailPreserveCounterAboveIntegerCapacity() throws Exception {
        long original=jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=9001",Long.class);
        try {
            try(var connection=owner();var statement=connection.createStatement()){statement.executeUpdate("UPDATE catalog.product SET visits=2147483647 WHERE id=9001");connection.commit();}
            assertEquals(204,http.postForEntity("/api/products/9001/visits",null,Void.class).getStatusCode().value());
            var response=http.getForEntity("/api/catalog/products/9001",com.fasterxml.jackson.databind.JsonNode.class);
            assertEquals(200,response.getStatusCode().value());
            assertEquals(2147483648L,response.getBody().get("product").get("visits").asLong());
            assertEquals(2147483648L,jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=9001",Long.class));
        } finally {
            try(var connection=owner();var statement=connection.createStatement()){statement.executeUpdate("UPDATE catalog.product SET visits="+original+" WHERE id=9001");connection.commit();}
        }
    }
}
