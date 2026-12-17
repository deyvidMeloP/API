package com.Kabum.Kabum;

import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.core.io.ClassPathResource;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog")
@EnabledIfEnvironmentVariable(named="KABUM_CATALOG_EXPERIMENTAL",matches="true")
class CatalogPhysicalMigrationTests {
    static void requirePhysicalMigrationTarget(String target) {
        if (!"kabum_physical_20261216".equals(target)) throw new IllegalStateException("Suíte de migração física não pode usar a seleção comercial");
    }

    private Connection owner() throws Exception {
        requirePhysicalMigrationTarget(System.getenv().getOrDefault("KABUM_CATALOG_PHYSICAL_DATABASE", "kabum_physical_20261216"));
        Connection connection=DriverManager.getConnection("jdbc:postgresql://127.0.0.1:5434/kabum_physical_rollback_20261216","catalog_lab_owner",System.getenv("KABUM_CATALOG_OWNER_PASSWORD"));
        try(var statement=connection.createStatement();var rows=statement.executeQuery("SELECT current_database(),current_setting('cluster_name'),inet_server_port(),(SELECT system_identifier::text FROM pg_control_system())")) {
            assertTrue(rows.next());assertEquals("kabum_physical_rollback_20261216",rows.getString(1));assertEquals("kabum_catalog_model_20261128",rows.getString(2));assertEquals(5434,rows.getInt(3));assertEquals("7713353416774040604",rows.getString(4));
        }
        return connection;
    }

    private String script(String name) throws Exception {
        return new ClassPathResource("catalog/"+name).getContentAsString(StandardCharsets.UTF_8);
    }

    private String scalar(Connection connection,String sql) throws Exception {
        try(var statement=connection.createStatement();var rows=statement.executeQuery(sql)){assertTrue(rows.next());return rows.getString(1);}
    }

    static Stream<Arguments> incompatibleSources() {
        return Stream.of(
            Arguments.of("UPDATE public.product SET price=0.1234567 WHERE id_product=1"),
            Arguments.of("UPDATE public.images SET image_id=-1 WHERE image_id=101"),
            Arguments.of("UPDATE public.product SET price=1000000000000 WHERE id_product=1"),
            Arguments.of("UPDATE public.product SET discount=7.1234567 WHERE id_product=1"),
            Arguments.of("UPDATE public.product SET discount=-1 WHERE id_product=1"),
            Arguments.of("UPDATE public.product SET discount=101 WHERE id_product=1"),
            Arguments.of("UPDATE public.product SET discount='NaN'::float8 WHERE id_product=1"),
            Arguments.of("UPDATE public.product SET discount='Infinity'::float8 WHERE id_product=1")
        );
    }

    @ParameterizedTest @MethodSource("incompatibleSources")
    void preflightRejectsUnrepresentableSourceWithoutRounding(String mutation) throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            connection.setAutoCommit(false);
            try {statement.executeUpdate(mutation);String preflight=script("10-physical-preflight.sql");assertEquals("22003",assertThrows(SQLException.class,()->statement.execute(preflight)).getSQLState());}
            finally {connection.rollback();}
            assertEquals("v",scalar(connection,"SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass"));
        }
    }

    @Test void failureAfterCopyRollsBackAllDdlAndData() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            String before=scalar(connection,"SELECT md5(string_agg(row_to_json(p)::text,'' ORDER BY id_product)) FROM public.product p");
            String migration=script("11-canonical-product.sql").replace("CREATE TABLE compatibility.product_record", "DO $$ BEGIN RAISE EXCEPTION 'Deliberate migration failure'; END $$; CREATE TABLE compatibility.product_record");
            assertThrows(SQLException.class,()->statement.execute(migration));
            statement.execute("ROLLBACK");
            assertEquals(before,scalar(connection,"SELECT md5(string_agg(row_to_json(p)::text,'' ORDER BY id_product)) FROM public.product p"));
            assertEquals("v",scalar(connection,"SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass"));
            assertNull(scalar(connection,"SELECT to_regnamespace('compatibility')::text"));
        }
    }

    @Test void migrationAndRecoveryKeepCurrentVisits() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            long initial=Long.parseLong(scalar(connection,"SELECT visits_product FROM public.product WHERE id_product=9001"));
            try {
                statement.execute(script("11-canonical-product.sql"));statement.execute(script("12-decimal-query-functions.sql"));
                statement.execute("SELECT catalog.increment_product_visits(9001) FROM generate_series(1,7)");
                statement.execute(script("13-recover-previous-model.sql"));
                assertEquals(initial+7,Long.parseLong(scalar(connection,"SELECT visits_product FROM public.product WHERE id_product=9001")));
            } finally {
                statement.execute("ROLLBACK");
                if("r".equals(scalar(connection,"SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass")))statement.execute(script("13-recover-previous-model.sql"));
                statement.executeUpdate("UPDATE public.product SET visits_product="+initial+" WHERE id_product=9001");
            }
        }
    }

    @Test void migrationKeepsEveryImageUrlAndAdditionalImageIdentity() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            try {
                statement.executeUpdate("INSERT INTO public.images(image_id,product_id,image_url) SELECT 8808001,1,imageurl FROM public.product WHERE id_product=1");
                statement.executeUpdate("INSERT INTO public.images(image_id,product_id,image_url) SELECT 8808002,1,imageurl FROM public.product WHERE id_product=1");
                statement.execute(script("11-canonical-product.sql"));statement.execute(script("12-decimal-query-functions.sql"));
                assertEquals("4",scalar(connection,"SELECT count(*) FROM catalog.product_image WHERE product_id=1 AND url=(SELECT url FROM catalog.product_image WHERE product_id=1 AND is_primary)"));
                assertEquals("4",scalar(connection,"SELECT count(*) FROM catalog.product_image WHERE id IN(101,109,8808001,8808002) AND source='COLLECTION'"));
                statement.execute(script("14-validate-physical-model.sql"));
            } finally {
                statement.execute("ROLLBACK");
                if("r".equals(scalar(connection,"SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass")))statement.execute(script("13-recover-previous-model.sql"));
                statement.executeUpdate("DELETE FROM public.images WHERE image_id IN(8808001,8808002)");
            }
        }
    }

    @Test void migrationPreservesNullMoneyAndUnknownStockAndNormalizesNullVisits() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            String price=scalar(connection,"SELECT price::text FROM public.product WHERE id_product=1");
            String discount=scalar(connection,"SELECT discount::text FROM public.product WHERE id_product=1");
            String stock=scalar(connection,"SELECT stock_quantity::text FROM public.product WHERE id_product=1");
            String visits=scalar(connection,"SELECT visits_product::text FROM public.product WHERE id_product=1");
            try {
                statement.executeUpdate("UPDATE public.product SET price=NULL,discount=NULL,stock_quantity=NULL,visits_product=NULL WHERE id_product=1");
                statement.execute(script("11-canonical-product.sql"));statement.execute(script("12-decimal-query-functions.sql"));
                assertEquals("true",scalar(connection,"SELECT (base_price IS NULL AND discount_percent IS NULL AND advertised_price IS NULL AND stock_quantity IS NULL AND visits=0)::text FROM catalog.product WHERE id=1"));
            } finally {
                statement.execute("ROLLBACK");
                if("r".equals(scalar(connection,"SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass")))statement.execute(script("13-recover-previous-model.sql"));
                statement.executeUpdate("UPDATE public.product SET price="+price+",discount="+discount+",stock_quantity="+stock+",visits_product="+visits+" WHERE id_product=1");
            }
        }
    }

    @Test void failedFunctionCutCanRecoverCommittedPhysicalCutWithoutLosingVisits() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            long initial=Long.parseLong(scalar(connection,"SELECT visits_product FROM public.product WHERE id_product=9001"));
            try {
                statement.execute(script("11-canonical-product.sql"));
                String functionCut=script("12-decimal-query-functions.sql").replace("CREATE OR REPLACE FUNCTION catalog.matching_products", "DO $$ BEGIN RAISE EXCEPTION 'Deliberate function-cut failure'; END $$; CREATE OR REPLACE FUNCTION catalog.matching_products");
                assertThrows(SQLException.class,()->statement.execute(functionCut));
                statement.execute("ROLLBACK");
                assertEquals("r",scalar(connection,"SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass"));
                assertNotNull(scalar(connection,"SELECT to_regprocedure('catalog.matching_products(integer,boolean,jsonb,jsonb,double precision,double precision,integer[],text,integer)')::text"));
                statement.execute("SELECT catalog.increment_product_visits(9001) FROM generate_series(1,7)");
                statement.execute(script("13-recover-previous-model.sql"));
                assertEquals(initial+7,Long.parseLong(scalar(connection,"SELECT visits_product FROM public.product WHERE id_product=9001")));
            } finally {
                statement.execute("ROLLBACK");
                if("r".equals(scalar(connection,"SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass")))statement.execute(script("13-recover-previous-model.sql"));
                statement.executeUpdate("UPDATE public.product SET visits_product="+initial+" WHERE id_product=9001");
            }
        }
    }

    @Test void functionCutRefusesPreviousPhysicalSourceBeforeChangingSignatures() throws Exception {
        try(var connection=owner();var statement=connection.createStatement()) {
            assertThrows(SQLException.class,()->statement.execute(script("12-decimal-query-functions.sql")));
            statement.execute("ROLLBACK");
            assertEquals("v",scalar(connection,"SELECT relkind::text FROM pg_class WHERE oid='catalog.product'::regclass"));
            assertNotNull(scalar(connection,"SELECT to_regprocedure('catalog.matching_products(integer,boolean,jsonb,jsonb,double precision,double precision,integer[],text,integer)')::text"));
            assertNotNull(scalar(connection,"SELECT to_regclass('catalog.product_metadata')::text"));
        }
    }
}
