package com.Kabum.Kabum;

import com.Kabum.catalog.api.CatalogRequestException;
import com.Kabum.catalog.query.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import static com.Kabum.catalog.api.CatalogDtos.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogProductDetailTests {
    private final CatalogQueryRepository repository = mock(CatalogQueryRepository.class);
    private final CatalogQueryService service = new CatalogQueryService(repository);
    private ProductCard product(String url) {
        return new ProductCard(1, "Produto 東京 😀", "product-1", url, new Price("149.95", "BRL", "BASE", "10"), new Price("134.96", "BRL", "ADVERTISED_CASH", "10"), "unknown", null, null, 0, new CategorySummary(110, "Categoria", "categoria", 100, 0, null), com.Kabum.catalog.pricing.CatalogPaymentPolicy.demo().quote(new java.math.BigDecimal("149.95"), new java.math.BigDecimal("134.96"), null));
    }
    @BeforeEach void setup() { when(repository.product(1)).thenReturn(Optional.of(product("/primary.png"))); }
    @Test void descriptionIsIndependentPlainText() {
        String value = "Texto de teste\n<script>alert('x')</script> % 東京 😀";
        when(repository.description(1)).thenReturn(value);
        assertEquals(value, service.detail(1).description());
        verify(repository).attributes(1);
        verify(repository).description(1);
    }
    @Test void missingDescriptionRemainsNull() { assertNull(service.detail(1).description()); }
    @Test void collectionOrderAndDuplicatesArePreservedForTheGallery() {
        var images = List.of(new ProductImage(8,"/b.png",0,"COLLECTION"),new ProductImage(9,"/a.png",1,"COLLECTION"),new ProductImage(10,"/b.png",2,"COLLECTION"));
        when(repository.images(1)).thenReturn(images);
        assertEquals(images,service.detail(1).images());
    }
    @Test void absentCollectionUsesPrimaryImage() {
        assertEquals(List.of(new ProductImage(null,"/primary.png",0,"PRIMARY")),service.detail(1).images());
    }
    @Test void missingAllImagesStaysEmpty() {
        when(repository.product(1)).thenReturn(Optional.of(product(null)));
        assertTrue(service.detail(1).images().isEmpty());
    }
    @Test void missingProductDoesNotReadDescriptionOrImages() {
        when(repository.product(1)).thenReturn(Optional.empty());
        assertThrows(CatalogRequestException.class,()->service.detail(1));
        verify(repository,never()).description(anyInt());
        verify(repository,never()).images(anyInt());
    }
    @Test void jsonKeepsDecimalStringsAndNullableDescription() throws Exception {
        var json = new ObjectMapper().valueToTree(service.detail(1));
        assertEquals("134.96",json.path("product").path("advertisedPrice").path("amount").asText());
        assertTrue(json.has("description"));
        assertTrue(json.get("description").isNull());
    }
}
