package com.Kabum.Kabum;

import com.Kabum.catalog.api.*;
import com.Kabum.catalog.query.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.*;
import java.util.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.LinkedMultiValueMap;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog") @ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named="KABUM_CATALOG_EXPERIMENTAL",matches="true")
@SpringBootTest(properties={"kabum.catalog.enabled=true"})
class CatalogSearchOptimizationTests {
    @Autowired DataSource source;
    @Autowired Environment environment;
    @Autowired CatalogQueryService service;
    private final ObjectMapper mapper = new ObjectMapper();
    private final CatalogFilterParser parser = new CatalogFilterParser(mapper);

    @BeforeEach void destination() {
        var jdbc = new NamedParameterJdbcTemplate(source).getJdbcTemplate();
        assertEquals(5434,jdbc.queryForObject("SELECT inet_server_port()",Integer.class));
        assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"),jdbc.queryForObject("SELECT current_database()",String.class));
        assertEquals("kabum_catalog_model_20261128",jdbc.queryForObject("SELECT current_setting('cluster_name')",String.class));
        assertEquals("validate",environment.getProperty("spring.jpa.hibernate.ddl-auto"));
    }

    private LinkedMultiValueMap<String,String> parameters(String...pairs) {
        var result = new LinkedMultiValueMap<String,String>();
        for (int i=0;i<pairs.length;i+=2) result.add(pairs[i],pairs[i+1]);
        return result;
    }

    private Connection owner() throws SQLException {
        var connection = DriverManager.getConnection(System.getenv("KABUM_TEST_DB_URL"),"catalog_lab_owner",environment.getRequiredProperty("KABUM_CATALOG_OWNER_PASSWORD"));
        try(var statement=connection.createStatement();var rows=statement.executeQuery("SELECT inet_server_port(),current_database(),current_setting('cluster_name')")) {
            assertTrue(rows.next());assertEquals(5434,rows.getInt(1));assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"),rows.getString(2));assertEquals("kabum_catalog_model_20261128",rows.getString(3));
        }
        return connection;
    }

    static class TraceJdbc extends NamedParameterJdbcTemplate {
        final List<String> queries = new ArrayList<>();
        Runnable afterCandidates;
        TraceJdbc(DataSource source) { super(source); }
        @Override public <T> List<T> query(String sql,SqlParameterSource parameters,RowMapper<T> mapper) {
            queries.add(sql);
            List<T> result=super.query(sql,parameters,mapper);
            if(sql.startsWith("WITH base") && afterCandidates!=null) afterCandidates.run();
            return result;
        }
    }

    private TransactionTemplate transaction() {
        var transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        transaction.setReadOnly(true);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        return transaction;
    }

    @Test void completePageComputesCandidatesOnce() {
        var jdbc = new TraceJdbc(source);
        var traced = new CatalogQueryService(new CatalogQueryRepository(jdbc,mapper));
        var page=transaction().execute(status->traced.search(parser.parse(parameters("q","Aurora")),true));
        assertEquals(4,page.totalElements());
        assertEquals(1,jdbc.queries.stream().filter(sql->sql.startsWith("WITH base")).count());
        assertEquals(4,page.content().size());
        assertFalse(jdbc.queries.stream().filter(sql->sql.startsWith("WITH base")).findFirst().orElseThrow().contains("selected_enum"));
    }

    @Test void suggestionsAvoidPageAndFacetPipeline() {
        var jdbc = new TraceJdbc(source);
        var traced = new CatalogQueryService(new CatalogQueryRepository(jdbc,mapper));
        var values=transaction().execute(status->traced.suggestions(parser.suggestions(parameters("q","Processador","limit","2"))));
        assertEquals(List.of(1,21),values.stream().map(value->value.id()).toList());
        assertTrue(jdbc.queries.stream().noneMatch(sql->sql.contains("candidates")||sql.contains("facet_rows")||sql.contains("product_attribute_")||sql.contains("OFFSET")));
        assertTrue(jdbc.queries.stream().anyMatch(sql->sql.contains("LIMIT :remaining")));
    }

    @Test void storedNamesMatchNormalizationAndAreGenerated() {
        var jdbc=new NamedParameterJdbcTemplate(source).getJdbcTemplate();
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM catalog.product WHERE search_name IS DISTINCT FROM catalog.search_normalize(name)",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM catalog.manufacturer WHERE search_name IS DISTINCT FROM catalog.search_normalize(name)",Integer.class));
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM pg_attribute WHERE attgenerated='s' AND attname='search_name' AND attrelid IN('catalog.product'::regclass,'catalog.manufacturer'::regclass)",Integer.class));
    }

    @Test void insertedNameIsNormalizedAndRollbackRemovesIt() throws Exception {
        try(var connection=owner()) {
            connection.setAutoCommit(false);
            try(var statement=connection.prepareStatement("INSERT INTO catalog.product(id,name,base_price,slug) VALUES(8800101,?,9.99,'normalization-test') RETURNING search_name")) {
                statement.setString(1,"ÓRION  東京 😀 50%_!");
                try(var rows=statement.executeQuery()) { assertTrue(rows.next());assertEquals("orion 東京 😀 50%_!",rows.getString(1)); }
            } finally { connection.rollback(); }
            try(var statement=connection.createStatement();var rows=statement.executeQuery("SELECT count(*) FROM catalog.product WHERE id=8800101")) {assertTrue(rows.next());assertEquals(0,rows.getInt(1));}
        }
    }

    @Test void ownerCannotOverrideDerivedName() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            SQLException error=assertThrows(SQLException.class,()->statement.executeUpdate("UPDATE catalog.product SET search_name='divergente' WHERE id=1"));
            assertEquals("428C9",error.getSQLState());
        }
    }

    @Test void changedNameAndManufacturerBecomeSearchableWithoutDualWrite() throws Exception {
        try(var connection=owner()) {
            String name,maker;
            try(var statement=connection.createStatement();var rows=statement.executeQuery("SELECT p.name,m.name FROM catalog.product p JOIN catalog.manufacturer m ON m.id=5 WHERE p.id=1")) {assertTrue(rows.next());name=rows.getString(1);maker=rows.getString(2);}
            try {
                try(var statement=connection.prepareStatement("UPDATE catalog.product SET name=? WHERE id=1")) {statement.setString(1,"Optimizado Órion_%! 東京 😀");statement.executeUpdate();}
                try(var statement=connection.prepareStatement("UPDATE catalog.manufacturer SET name=? WHERE id=5")) {statement.setString(1,"Marca Renovada 東京");statement.executeUpdate();}
                var page=service.search(parser.parse(parameters("q","Optimizado orion_%! 東京 😀")),true);
                assertEquals(List.of(1),page.content().stream().map(value->value.id()).toList());
                var suggestions=service.suggestions(parser.suggestions(parameters("q","Renovada 東京")));
                assertEquals(List.of(1,35,77,90),suggestions.stream().map(value->value.id()).toList());
            } finally {
                try(var statement=connection.prepareStatement("UPDATE catalog.product SET name=? WHERE id=1")) {statement.setString(1,name);statement.executeUpdate();}
                try(var statement=connection.prepareStatement("UPDATE catalog.manufacturer SET name=? WHERE id=5")) {statement.setString(1,maker);statement.executeUpdate();}
            }
        }
    }

    @Test void hydrationAndAggregatesShareRepeatableReadSnapshot() throws Exception {
        try(var connection=owner()) {
            java.math.BigDecimal original;
            try(var statement=connection.createStatement();var rows=statement.executeQuery("SELECT base_price FROM catalog.product WHERE id=1")) {assertTrue(rows.next());original=rows.getBigDecimal(1);}
            var jdbc=new TraceJdbc(source);
            jdbc.afterCandidates=()->{
                try(var statement=connection.createStatement()){statement.executeUpdate("UPDATE catalog.product SET base_price=999.99 WHERE id=1");}
                catch(SQLException error){throw new IllegalStateException(error);}
            };
            try {
                var traced=new CatalogQueryService(new CatalogQueryRepository(jdbc,mapper));
                var page=transaction().execute(status->traced.search(parser.parse(parameters("q","Aurora","categoryId","110")),true));
                assertEquals("178.99",page.content().stream().filter(value->value.id()==1).findFirst().orElseThrow().advertisedPrice().amount());
                assertEquals("178.99",page.priceBounds().minimum());
                assertEquals("894.99",service.detail(1).product().advertisedPrice().amount());
            } finally {
                try(var statement=connection.prepareStatement("UPDATE catalog.product SET base_price=? WHERE id=1")) {statement.setObject(1,original);statement.executeUpdate();}
            }
        }
    }

    @Test void queryAndSuggestionDoNotWriteVisits() {
        var jdbc=new NamedParameterJdbcTemplate(source).getJdbcTemplate();
        Integer before=jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=1",Integer.class);
        service.search(parser.parse(parameters("q","Aurora")),true);
        service.suggestions(parser.suggestions(parameters("q","Aurora")));
        assertEquals(before,jdbc.queryForObject("SELECT visits FROM catalog.product WHERE id=1",Integer.class));
    }
}
