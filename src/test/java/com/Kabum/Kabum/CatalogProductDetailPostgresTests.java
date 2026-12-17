package com.Kabum.Kabum;

import java.sql.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import com.Kabum.catalog.query.CatalogQueryService;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog") @ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named="KABUM_CATALOG_EXPERIMENTAL", matches="true")
@SpringBootTest(properties={"kabum.catalog.enabled=true"})
class CatalogProductDetailPostgresTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired Environment environment;
    @Autowired CatalogQueryService service;
    @BeforeEach void isolated() {
        assertEquals("127.0.0.1",jdbc.queryForObject("SELECT host(inet_server_addr())",String.class));
        assertEquals(5434,jdbc.queryForObject("SELECT inet_server_port()",Integer.class));
        assertEquals("kabum_catalog_model_20261128",jdbc.queryForObject("SELECT current_setting('cluster_name')",String.class));
        assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"),jdbc.queryForObject("SELECT current_database()",String.class));
        assertEquals("kabum_test",jdbc.queryForObject("SELECT current_user",String.class));
        assertEquals("validate",environment.getProperty("spring.jpa.hibernate.ddl-auto"));
    }
    private Connection owner() throws Exception {
        var c=DriverManager.getConnection(System.getenv("KABUM_TEST_DB_URL"),"catalog_lab_owner",environment.getRequiredProperty("KABUM_CATALOG_OWNER_PASSWORD"));
        try(var s=c.createStatement();var r=s.executeQuery("SELECT current_setting('cluster_name'),current_database(),inet_server_port()")) {
            assertTrue(r.next());assertEquals("kabum_catalog_model_20261128",r.getString(1));assertEquals(environment.getProperty("kabum.catalog.physical-database", "kabum_physical_20261216"),r.getString(2));assertEquals(5434,r.getInt(3));
        }
        return c;
    }
    @Test void defaultDescriptionIsNullWithoutFillingCommercialCopy() { assertNull(service.detail(1).description()); }
    @Test void committedDescriptionIsReadAndRestored() throws Exception {
        String value="Descrição exclusiva de teste\nTexto <b>literal</b>, %, 東京 😀";
        try(var c=owner()) {
            String before;try(var s=c.createStatement();var r=s.executeQuery("SELECT description FROM catalog.product WHERE id=1")){r.next();before=r.getString(1);}
            try {
                for(String content : java.util.List.of(value, "😀".repeat(20000))) {
                    try(var s=c.prepareStatement("UPDATE catalog.product SET description=? WHERE id=1")){s.setString(1,content);assertEquals(1,s.executeUpdate());}
                    assertEquals(content,service.detail(1).description());
                    try(var s=c.createStatement();var rows=s.executeQuery("SELECT length(description) FROM catalog.product WHERE id=1")) {
                        assertTrue(rows.next());assertEquals(content.codePointCount(0,content.length()),rows.getInt(1));
                    }
                }
            } finally {try(var s=c.prepareStatement("UPDATE catalog.product SET description=? WHERE id=1")){s.setString(1,before);s.executeUpdate();}}
        }
    }
    @Test void descriptionRuntimeIsReadOnly() {
        assertFalse(jdbc.queryForObject("SELECT has_column_privilege(current_user,'catalog.product','description','UPDATE')",Boolean.class));
        assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.update("UPDATE catalog.product SET description='forbidden' WHERE id=1"));
    }
    @Test void whitespaceDescriptionIsRejected() throws Exception { refuses("   "); }
    @Test void oversizedDescriptionIsRejected() throws Exception { refuses("x".repeat(20001)); }
    private void refuses(String value) throws Exception {
        try(var c=owner()) {c.setAutoCommit(false);try(var s=c.prepareStatement("UPDATE catalog.product SET description=? WHERE id=1")){s.setString(1,value);assertEquals("23514",assertThrows(SQLException.class,s::executeUpdate).getSQLState());}finally{c.rollback();}}
    }
}
