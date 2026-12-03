package com.Kabum.Kabum;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.sql.*;
import java.text.Normalizer;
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
import org.springframework.web.util.UriComponentsBuilder;
import static org.junit.jupiter.api.Assertions.*;

@Tag("postgres") @Tag("catalog") @ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named="KABUM_CATALOG_EXPERIMENTAL",matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","kabum.catalog.enabled=true"})
class CatalogSearchPostgresTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired TestRestTemplate http;
    @Autowired Environment environment;
    @BeforeEach void destination() {
        assertEquals(5434,jdbc.queryForObject("SELECT inet_server_port()",Integer.class));
        assertEquals("127.0.0.1",jdbc.queryForObject("SELECT host(inet_server_addr())",String.class));
        assertEquals("kabum_catalog_model_20261128",jdbc.queryForObject("SELECT current_setting('cluster_name')",String.class));
        assertEquals("kabum_test",jdbc.queryForObject("SELECT current_database()",String.class));
        assertEquals("kabum_test",jdbc.queryForObject("SELECT current_user",String.class));
        assertEquals("validate",environment.getProperty("spring.jpa.hibernate.ddl-auto"));
    }
    private URI uri(String endpoint,String...pairs) {
        var b=UriComponentsBuilder.fromUriString(http.getRootUri()+"/api/catalog/"+endpoint);
        for(int i=0;i<pairs.length;i+=2)b.queryParam(pairs[i],pairs[i+1]);
        return b.build().encode().toUri();
    }
    private JsonNode page(String...pairs) {
        var response=http.getForEntity(uri("products",pairs),JsonNode.class);
        assertEquals(200,response.getStatusCode().value(),()->String.valueOf(response.getBody()));
        return response.getBody();
    }
    private List<Integer> ids(JsonNode values) {
        List<Integer> result=new ArrayList<>();values.forEach(v->result.add(v.get("id").asInt()));return result;
    }
    private String normalize(String value) {
        return Normalizer.normalize(value,Normalizer.Form.NFKD).replaceAll("[\u0300-\u036f]", "").toLowerCase(Locale.ROOT).replaceAll("\\s+"," ").strip();
    }
    private List<Integer> oracle(String q) {
        var rows=jdbc.queryForList("SELECT p.id_product AS id,p.name_product AS name,m.name AS manufacturer FROM public.product p JOIN catalog.product_metadata pm ON pm.id=p.id_product JOIN catalog.product_category pc ON pc.product_id=p.id_product AND pc.is_primary JOIN catalog.category_path cp ON cp.id=pc.category_id LEFT JOIN catalog.manufacturer m ON m.id=pm.manufacturer_id WHERE pm.published AND cp.visible ORDER BY p.id_product");
        String[] terms=normalize(q).split(" ");
        return rows.stream().filter(row->Arrays.stream(terms).allMatch(term->normalize((String)row.get("name")).contains(term)||row.get("manufacturer")!=null&&normalize((String)row.get("manufacturer")).contains(term))).map(row->(Integer)row.get("id")).toList();
    }
    @ParameterizedTest @ValueSource(strings={"processador","PROCESSADOR","orion","Órion","aurora","Processador Aurora","東京","😀","50%","USB/C","_","!","' OR 1=1 --","sem-correspondencia-xyz"})
    void textMatchesIndependentOracle(String q) {
        var page=page("q",q,"sort","id","size","100","includeFacets","true");
        assertEquals(oracle(q),ids(page.get("content")));
        assertEquals(oracle(q).size(),page.get("totalElements").asInt());
        assertEquals(q,page.get("appliedFilters").get("q").asText());
        assertEquals(1,page.get("facets").size());
    }
    @Test void emptyQueryRetainsPreviousCatalog() {
        assertEquals(12,page("q","  ").get("totalElements").asInt());
        assertEquals("id",page("q","  ").get("sort").asText());
    }
    @Test void paginationRetainsTextAndStableIdOrdering() {
        var all=oracle("Aurora");List<Integer> collected=new ArrayList<>();
        for(int i=0;i<(all.size()+1)/2;i++) {
            var p=page("q","Aurora","sort","id","size","2","page",String.valueOf(i));
            assertEquals(all.size(),p.get("totalElements").asInt());collected.addAll(ids(p.get("content")));
        }
        assertEquals(all,collected);
    }
    @Test void textRemainsInDisjunctiveCounts() {
        var p=page("q","Aurora","categoryId","110","facets","{\"20\":[201],\"10\":[102]}","includeFacets","true");
        assertEquals(List.of(77),ids(p.get("content")));
        for(var facet:p.get("facets"))if(facet.path("attributeId").asInt()==20)for(var option:facet.get("options"))if(option.get("id").asInt()==202)assertEquals(0,option.get("count").asInt());
    }
    @Test void combinesOrAndNumericManufacturerPriceAndStock() {
        assertEquals(List.of(21,77),ids(page("q","Processador","categoryId","110","sort","id","facets","{\"20\":[201,202],\"10\":[102]}").get("content")));
        assertEquals(List.of(77),ids(page("q","Aurora","categoryId","110","manufacturerId","5","ranges","{\"30\":{\"min\":\"8\"}}","minPrice","400","availability","in-stock").get("content")));
    }
    @Test void rejectsGlobalTechnicalFacetsUntilCategoryRefinement() {
        assertEquals(400,http.getForEntity(uri("products","q","Aurora","facets","{\"20\":[201]}"),JsonNode.class).getStatusCode().value());
    }
    @Test void suggestionsMatchFirstRankedProductsWithoutAggregation() {
        var full=page("q","Processador","size","2");
        var response=http.getForEntity(uri("products/suggestions","q","Processador","limit","2"),JsonNode.class);
        assertEquals(200,response.getStatusCode().value());
        assertTrue(response.getBody().isArray());assertEquals(ids(full.get("content")),ids(response.getBody()));
    }
    @Test void suggestionsEmptyIsSuccessful() {
        var response=http.getForEntity(uri("products/suggestions","q","never-found-xyz"),JsonNode.class);
        assertEquals(200,response.getStatusCode().value());assertEquals(0,response.getBody().size());
    }
    @Test void rejectsInvalidSuggestionsAndRepeatedQueries() {
        assertEquals(400,http.getForEntity(uri("products/suggestions","q","x"),JsonNode.class).getStatusCode().value());
        assertEquals(400,http.getForEntity(uri("products/suggestions","q","Aurora","limit","9"),JsonNode.class).getStatusCode().value());
        assertEquals(400,http.getForEntity(uri("products","q","Aurora","q","Órion"),JsonNode.class).getStatusCode().value());
    }
    private Connection owner() throws SQLException {
        var c=DriverManager.getConnection("jdbc:postgresql://127.0.0.1:5434/kabum_test","catalog_lab_owner",environment.getRequiredProperty("KABUM_CATALOG_OWNER_PASSWORD"));
        try(var s=c.createStatement();var rs=s.executeQuery("SELECT current_setting('cluster_name'),inet_server_port(),current_database()")){assertTrue(rs.next());assertEquals("kabum_catalog_model_20261128",rs.getString(1));assertEquals(5434,rs.getInt(2));assertEquals("kabum_test",rs.getString(3));}return c;
    }
    @Test void exactPrefixPhraseThenManufacturerRelevanceHasIdTieBreak() throws Exception {
        try(var c=owner()) {
            var old=new LinkedHashMap<Integer,String>();
            try(var s=c.createStatement();var rs=s.executeQuery("SELECT id_product,name_product FROM public.product WHERE id_product IN(1,21,77) ORDER BY id_product")){while(rs.next())old.put(rs.getInt(1),rs.getString(2));}
            try {
                try(var s=c.createStatement()){s.executeUpdate("UPDATE public.product SET name_product=CASE id_product WHEN 1 THEN 'QueryModel' WHEN 21 THEN 'QueryModel modelo' WHEN 77 THEN 'modelo QueryModel' END WHERE id_product IN(1,21,77)");}
                var ids=ids(page("q","QueryModel").get("content"));
                assertEquals(List.of(1,21,77),ids.subList(0,3));
                assertEquals(ids,ids(page("q","QueryModel").get("content")));
            } finally {
                try(var s=c.prepareStatement("UPDATE public.product SET name_product=? WHERE id_product=?")){for(var entry:old.entrySet()){s.setString(1,entry.getValue());s.setInt(2,entry.getKey());s.executeUpdate();}}
            }
        }
    }
    @Test void unpublishedProductsStayAbsentFromBothContracts() throws Exception {
        try(var c=owner()) {
            try { try(var s=c.createStatement()){s.executeUpdate("UPDATE catalog.product_metadata SET published=false WHERE id=1");}
                assertFalse(ids(page("q","Aurora","sort","id").get("content")).contains(1));
                var suggestions=http.getForEntity(uri("products/suggestions","q","Aurora","limit","8"),JsonNode.class);
                assertEquals(200,suggestions.getStatusCode().value());assertFalse(ids(suggestions.getBody()).contains(1));
            } finally { try(var s=c.createStatement()){s.executeUpdate("UPDATE catalog.product_metadata SET published=true WHERE id=1");} }
        }
    }
    @Test void hiddenPrimaryCategoryExcludesGlobalSearchAndSuggestions() throws Exception {
        try(var c=owner()) {
            try {
                try(var statement=c.createStatement()){statement.executeUpdate("UPDATE catalog.category SET active=false WHERE id=110");}
                assertEquals(List.of(35,90),ids(page("q","Aurora","sort","id").get("content")));
                var response=http.getForEntity(uri("products/suggestions","q","Aurora","limit","8"),JsonNode.class);
                assertEquals(200,response.getStatusCode().value());
                assertEquals(List.of(35,90),ids(response.getBody()));
            } finally {
                try(var statement=c.createStatement()){statement.executeUpdate("UPDATE catalog.category SET active=true WHERE id=110");}
            }
        }
    }

}
