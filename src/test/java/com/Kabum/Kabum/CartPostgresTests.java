package com.Kabum.Kabum;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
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
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"server.address=127.0.0.1","kabum.catalog.enabled=true"})
class CartPostgresTests {
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired Environment environment;
    Connection owner() throws Exception {
        assertEquals("kabum_cart_20261218",environment.getRequiredProperty("kabum.catalog.physical-database"));
        assertEquals("jdbc:postgresql://127.0.0.1:5434/kabum_cart_20261218",System.getenv("KABUM_TEST_DB_URL"));
        var c=DriverManager.getConnection(System.getenv("KABUM_TEST_DB_URL"),"catalog_lab_owner",environment.getRequiredProperty("KABUM_CATALOG_OWNER_PASSWORD"));
        try(var s=c.createStatement();var rows=s.executeQuery("SELECT current_database(),inet_server_port(),(SELECT system_identifier::text FROM pg_control_system())")){assertTrue(rows.next());assertEquals("kabum_cart_20261218",rows.getString(1));assertEquals(5434,rows.getInt(2));assertEquals("7713353416774040604",rows.getString(3));}return c;
    }
    JsonNode quote(int id,int quantity) { var x=http.postForEntity("/api/catalog/cart/quote",Map.of("items",List.of(Map.of("productId",id,"quantity",quantity))),JsonNode.class);assertEquals(200,x.getStatusCode().value());return x.getBody(); }
    void update(Connection c,BigDecimal price,Integer stock) throws Exception {try(var s=c.prepareStatement("UPDATE catalog.product SET base_price=?,discount_percent=10,stock_quantity=? WHERE id=1")){s.setObject(1,price);s.setObject(2,stock);assertEquals(1,s.executeUpdate());}}
    void restore(Connection c,Map<String,Object> row) throws Exception {try(var s=c.prepareStatement("UPDATE catalog.product SET base_price=?,discount_percent=?,stock_quantity=? WHERE id=1")){s.setObject(1,row.get("base_price"));s.setObject(2,row.get("discount_percent"));s.setObject(3,row.get("stock_quantity"));assertEquals(1,s.executeUpdate());}}
    @Test void exactAggregateUsesUnitRoundedPixAndCentDistribution() throws Exception {
        try(var c=owner()){var old=jdbc.queryForMap("SELECT base_price,discount_percent,stock_quantity FROM catalog.product WHERE id=1");try{update(c,new BigDecimal("149.95"),10);var q=quote(1,3);assertEquals("COMPLETE",q.path("status").asText());assertEquals("404.88",q.at("/totals/advertised/amount").asText());assertEquals("384.63",q.at("/totals/pix/amount").asText());for(var p:q.at("/totals/card/plans")){BigDecimal sum=new BigDecimal("0.00");for(var g:p.path("groups"))sum=sum.add(new BigDecimal(g.at("/amount/amount").asText()).multiply(BigDecimal.valueOf(g.path("quantity").asInt())));assertEquals(new BigDecimal("404.88"),sum);}assertEquals(10,q.at("/totals/card/plans").size());}finally{restore(c,old);}}
    }
    @Test void hiddenAndAbsentAreIndistinguishableExceptRequestedIdentity() {for(int id:new int[]{50000,2147483647}){var q=quote(id,2);assertEquals("BLOCKED",q.path("status").asText());var line=q.path("items").get(0);assertEquals("UNAVAILABLE",line.path("status").asText());assertTrue(line.path("product").isNull());assertTrue(line.path("maxQuantity").isNull());assertTrue(q.path("totals").isNull());}}
    @ParameterizedTest @CsvSource({"NULL,5,NO_PRICE","0,5,ZERO_PRICE","10,0,OUT_OF_STOCK","10,NULL,UNKNOWN_STOCK"})
    void unavailableStatesNeverProducePurchasableTotals(String price,String stock,String status) throws Exception {try(var c=owner()){var old=jdbc.queryForMap("SELECT base_price,discount_percent,stock_quantity FROM catalog.product WHERE id=1");try{update(c,price.equals("NULL")?null:new BigDecimal(price),stock.equals("NULL")?null:Integer.valueOf(stock));var q=quote(1,1);assertEquals(status,q.at("/items/0/status").asText());assertTrue(q.path("totals").isNull());}finally{restore(c,old);}}}
    @Test void refreshReadsChangedStockAndPriceWithoutClamping() throws Exception {try(var c=owner()){var old=jdbc.queryForMap("SELECT base_price,discount_percent,stock_quantity FROM catalog.product WHERE id=1");try{update(c,new BigDecimal("149.95"),2);var q=quote(1,3);assertEquals("QUANTITY_EXCEEDS_STOCK",q.at("/items/0/status").asText());assertEquals(3,q.at("/items/0/quantity").asInt());assertEquals(2,q.at("/items/0/maxQuantity").asInt());update(c,new BigDecimal("200"),10);q=quote(1,3);assertEquals("COMPLETE",q.path("status").asText());assertEquals("540.00",q.at("/totals/advertised/amount").asText());}finally{restore(c,old);}}}
    @Test void quotesNeverChangeAnyProductFieldOrVisits() {String before=jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text,E'\n' ORDER BY id)) FROM catalog.product p",String.class);for(int i=0;i<10;i++)quote(50001,2);assertEquals(before,jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text,E'\n' ORDER BY id)) FROM catalog.product p",String.class));}
    @Test void clientMoneyAndDuplicateQuantitiesAreRejected() {for(var body:List.of(Map.of("items",List.of(Map.of("productId",1,"quantity",1,"price","0.01"))),Map.of("items",List.of(Map.of("productId",1,"quantity",1),Map.of("productId",1,"quantity",2))))){assertEquals(400,http.postForEntity("/api/catalog/cart/quote",body,JsonNode.class).getStatusCode().value());}}
    @Test void twentyItemsAreBoundedAndTwentyOneRejected() {var ids=jdbc.queryForList("SELECT id FROM catalog.product WHERE published ORDER BY id LIMIT 21",Integer.class);for(int n:new int[]{20,21}){var body=Map.of("items",ids.subList(0,n).stream().map(id->Map.of("productId",id,"quantity",1)).toList());var q=http.postForEntity("/api/catalog/cart/quote",body,JsonNode.class);assertEquals(n==20?200:400,q.getStatusCode().value());if(n==20)assertEquals(20,q.getBody().path("items").size());}}
    @Test void runtimeStillCannotWriteInventory() {assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.update("UPDATE catalog.product SET stock_quantity=stock_quantity WHERE id=1"));}
}
