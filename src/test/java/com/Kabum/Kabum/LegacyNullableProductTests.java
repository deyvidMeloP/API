package com.Kabum.Kabum;

import com.Kabum.Kabum.Entity.Product;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LegacyNullableProductTests {
    @Test void nullableLegacyIdsRemainJsonNull() throws Exception {
        Product product = new Product();
        product.setId_Product(50000);
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsBytes(product));
        assertEquals(Integer.class, Product.class.getDeclaredField("scId").getType());
        assertEquals(Integer.class, Product.class.getDeclaredField("sbcId").getType());
        assertNull(product.getScId());
        assertNull(product.getSbcId());
        assertTrue(json.has("scId"));
        assertTrue(json.has("sbcId"));
        assertTrue(json.get("scId").isNull());
        assertTrue(json.get("sbcId").isNull());
    }

    @Test void existingLegacyIdsRemainJsonNumbers() throws Exception {
        Product product = new Product();
        product.setScId(12);
        product.setSbcId(34);
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsBytes(product));
        assertEquals(12, json.get("scId").intValue());
        assertEquals(34, json.get("sbcId").intValue());
        assertTrue(json.get("scId").isIntegralNumber());
        assertTrue(json.get("sbcId").isIntegralNumber());
    }
}
