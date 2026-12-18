package com.Kabum.Kabum;

import com.Kabum.catalog.api.*;
import com.Kabum.catalog.api.CatalogDtos.*;
import com.Kabum.catalog.cart.*;
import com.Kabum.catalog.cart.CartDtos.*;
import com.Kabum.catalog.pricing.CatalogPaymentPolicy;
import com.Kabum.catalog.query.CatalogQueryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CartTests {
    CatalogQueryRepository repository;
    CatalogPaymentPolicy policy;
    CartService service;
    @BeforeEach void setup() { repository=mock(CatalogQueryRepository.class); policy=CatalogPaymentPolicy.demo(); service=new CartService(repository,policy); }
    ProductCard product(int id,String price,Integer stock) {
        BigDecimal advertised=price==null?null:new BigDecimal(price);
        return new ProductCard(id,"Produto "+id,"p-"+id,null,new Price("149.95","BRL","BASE","10"),new Price(price,"BRL","ADVERTISED_CASH","10"),stock==null?"unknown":stock==0?"out-of-stock":"in-stock",stock,null,7,new CategorySummary(1,"Categoria","categoria",null,0,null),policy.quote(new BigDecimal("149.95"),advertised,stock));
    }
    @Test void emptySkipsDatabase() { var q=service.quote(List.of()); assertEquals("EMPTY",q.status());assertNull(q.totals());verifyNoInteractions(repository); }
    @Test void duplicatesAreRejectedBeforeDatabase() { assertThrows(CatalogRequestException.class,()->service.quote(List.of(new Item(1,1),new Item(1,2))));verifyNoInteractions(repository); }
    @Test void moreThanTwentyIsRejected() { assertThrows(CatalogRequestException.class,()->service.quote(java.util.stream.IntStream.rangeClosed(1,21).mapToObj(i->new Item(i,1)).toList()));verifyNoInteractions(repository); }
    @ParameterizedTest @ValueSource(ints={-1,0,100,Integer.MAX_VALUE}) void quantityLimits(int quantity) { assertThrows(CatalogRequestException.class,()->service.quote(List.of(new Item(1,quantity))));verifyNoInteractions(repository); }
    @ParameterizedTest @ValueSource(ints={-1,0}) void positiveIds(int id) { assertThrows(CatalogRequestException.class,()->service.quote(List.of(new Item(id,1)))); }
    @Test void multiplicationUsesRoundedUnitPixAndCardPlanUsesAggregate() {
        when(repository.cartProducts(List.of(1))).thenReturn(List.of(product(1,"134.96",50)));
        var q=service.quote(List.of(new Item(1,3)));assertEquals("COMPLETE",q.status());assertEquals("404.88",q.totals().advertised().amount());assertEquals("384.63",q.totals().pix().amount());assertEquals("404.88",q.totals().card().total().amount());
        for(var plan:q.totals().card().plans())assertEquals(new BigDecimal("404.88"),plan.groups().stream().map(g->new BigDecimal(g.amount().amount()).multiply(BigDecimal.valueOf(g.quantity()))).reduce(new BigDecimal("0.00"),BigDecimal::add));
        assertEquals(10,q.totals().card().plans().size());verify(repository,times(1)).cartProducts(List.of(1));verifyNoMoreInteractions(repository);
    }
    @Test void absentOrHiddenProductRevealsNoFields() { when(repository.cartProducts(List.of(99))).thenReturn(List.of());var q=service.quote(List.of(new Item(99,2)));assertEquals("BLOCKED",q.status());assertNull(q.totals());var line=q.items().get(0);assertEquals("UNAVAILABLE",line.status());assertNull(line.product());assertNull(line.maxQuantity());assertNull(line.advertisedTotal()); }
    @Test void overstockIsPreservedAndNotSilentlyClamped() { when(repository.cartProducts(List.of(1))).thenReturn(List.of(product(1,"134.96",2)));var q=service.quote(List.of(new Item(1,3)));assertEquals(3,q.items().get(0).quantity());assertEquals(2,q.items().get(0).maxQuantity());assertEquals("QUANTITY_EXCEEDS_STOCK",q.items().get(0).status());assertNull(q.totals()); }
    @Test void mixedInvalidCartHasNoMisleadingPartialTotal() { when(repository.cartProducts(List.of(1,2))).thenReturn(List.of(product(1,"134.96",50)));var q=service.quote(List.of(new Item(1,1),new Item(2,1)));assertNotNull(q.items().get(0).advertisedTotal());assertNull(q.totals()); }
    @Test void monetaryCapacityBeyondProductLimitRemainsExact() { var ids=java.util.stream.IntStream.rangeClosed(1,20).boxed().toList();when(repository.cartProducts(ids)).thenReturn(ids.stream().map(id->product(id,"999999999999.99",99)).toList());var q=service.quote(ids.stream().map(id->new Item(id,99)).toList());assertEquals("1979999999999980.20",q.totals().advertised().amount());assertEquals("1979999999999980.20",q.totals().card().total().amount());verify(repository,times(1)).cartProducts(ids); }
    @Test void noPriceZeroAndUnknownNeverBecomeReady() { for(var p:List.of(product(1,null,5),product(1,"0.00",5),product(1,"10.00",null),product(1,"10.00",0))){when(repository.cartProducts(List.of(1))).thenReturn(List.of(p));var q=service.quote(List.of(new Item(1,1)));assertEquals("BLOCKED",q.status());assertNull(q.totals());assertNull(q.items().get(0).advertisedTotal());} }
    MockMvc mvc() { return MockMvcBuilders.standaloneSetup(new CartController(service,new ObjectMapper())).setControllerAdvice(new CatalogExceptionHandler()).build(); }
    @ParameterizedTest @ValueSource(strings={"{}","null","[]","{\"items\":[],\"price\":1}","{\"items\":[{\"productId\":1,\"quantity\":1,\"amount\":\"0.01\"}]}","{\"items\":[{\"productId\":1.1,\"quantity\":1}]}","{\"items\":[{\"productId\":1,\"quantity\":1.0}]}","{\"items\":[{\"productId\":1,\"quantity\":\"1\"}]}","{\"items\":[{\"productId\":1,\"quantity\":null}]}","{\"items\":[],\"items\":[]}","{"})
    void untrustedBodyRejected(String body) throws Exception { mvc().perform(post("/api/catalog/cart/quote").contentType("application/json").content(body)).andExpect(status().isBadRequest());verifyNoInteractions(repository); }
    @Test void bodyBoundedBeforeParsing() throws Exception { mvc().perform(post("/api/catalog/cart/quote").contentType("application/json").content(" ".repeat(8193))).andExpect(status().isBadRequest()); }
    @Test void readOnlyPostEmptyIsAccepted() throws Exception { mvc().perform(post("/api/catalog/cart/quote").contentType("application/json").content("{\"items\":[]}")).andExpect(status().isOk()); }
    @Test void trailingJsonDocumentIsRejected() throws Exception { mvc().perform(post("/api/catalog/cart/quote").contentType("application/json").content("{\"items\":[]}{\"price\":\"0.01\"}")).andExpect(status().isBadRequest());verifyNoInteractions(repository); }
}
