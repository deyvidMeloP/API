package com.Kabum.Kabum;

import com.Kabum.catalog.api.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CatalogFilterParserTests {
    private final CatalogFilterParser parser = new CatalogFilterParser(new ObjectMapper());
    @Test void defaultsAreExplicit() {
        var f = parser.parse(new LinkedMultiValueMap<>());
        assertNull(f.categoryId());
        assertTrue(f.includeDescendants());
        assertEquals("id", f.sort());
        assertEquals(0, f.page());
        assertEquals(24, f.size());
        assertTrue(f.enumSelections().isEmpty());
    }
    @Test void preservesDecimalsAndDeduplicatesSelections() {
        var p = new LinkedMultiValueMap<String, String>();
        p.set("minPrice", "179.99");
        p.set("ranges", "{\"30\":{\"min\":\"8.125\"}}");
        p.set("facets", "{\"20\":[201,202,201]}");
        p.add("manufacturerId", "18");
        p.add("manufacturerId", "5");
        p.add("manufacturerId", "18");
        var f = parser.parse(p);
        assertEquals("179.99", f.minPrice());
        assertEquals("8.125", f.numericRanges().get(30).min());
        assertEquals(List.of(201, 202), f.enumSelections().get(20));
        assertEquals(List.of(5, 18), f.manufacturerIds());
        assertThrows(UnsupportedOperationException.class, () -> f.enumSelections().clear());
    }
    @Test void maximumPageDoesNotOverflowParser() {
        var p = new LinkedMultiValueMap<String, String>();
        p.set("page", "2147483647");
        assertEquals(Integer.MAX_VALUE, parser.parse(p).page());
    }
    @Test void rejectsRepeatedScalar() {
        var p = new LinkedMultiValueMap<String, String>();
        p.add("page", "0");
        p.add("page", "1");
        assertThrows(CatalogRequestException.class, () -> parser.parse(p));
    }
    static Stream<String[]> invalidInputs() {
        return Stream.of(new String[] {
            "unknown", "1"
        }, new String[] {
            "page", "-1"
        }, new String[] {
            "size", "0"
        }, new String[] {
            "size", "101"
        }, new String[] {
            "page", "2147483648"
        }, new String[] {
            "includeDescendants", "yes"
        }, new String[] {
            "includeFacets", "1"
        }, new String[] {
            "categoryId", "0"
        }, new String[] {
            "manufacturerId", "1,2"
        }, new String[] {
            "minPrice", "NaN"
        }, new String[] {
            "minPrice", "Infinity"
        }, new String[] {
            "minPrice", "1e2"
        }, new String[] {
            "minPrice", "-0.01"
        }, new String[] {
            "maxPrice", "1.001"
        }, new String[] {
            "sort", "price;DROP TABLE product"
        }, new String[] {
            "availability", "yes"
        }, new String[] {
            "facets", "[]"
        }, new String[] {
            "facets", "{\"20\":[]}"
        }, new String[] {
            "facets", "{\"20\":[\"201\"]}"
        }, new String[] {
            "facets", "{\"20\":[0]}"
        }, new String[] {
            "facets", "{\"2147483648\":[1]}"
        }, new String[] {
            "facets", "{\"20\":[201],\"20\":[202]}"
        }, new String[] {
            "facets", "{} {}"
        }, new String[] {
            "ranges", "{\"30\":{}}"
        }, new String[] {
            "ranges", "{\"30\":{\"min\":8}}"
        }, new String[] {
            "ranges", "{\"30\":{\"max\":\"2\",\"min\":\"3\"}}"
        }, new String[] {
            "ranges", "{\"30\":{\"min\":\"1.0000001\"}}"
        }, new String[] {
            "ranges", "{\"30\":{\"bad\":\"1\"}}"
        });
    }
    @ParameterizedTest @MethodSource("invalidInputs") void rejectsInvalidInputs(String key, String value) {
        var p = new LinkedMultiValueMap<String, String>();
        p.set(key, value);
        var e = assertThrows(CatalogRequestException.class, () -> parser.parse(p));
        assertEquals(400, e.status());
    }
    @Test void rejectsReversedPrices() {
        var p = new LinkedMultiValueMap<String, String>();
        p.set("minPrice", "2.00");
        p.set("maxPrice", "1.00");
        assertThrows(CatalogRequestException.class, () -> parser.parse(p));
    }
    @Test void rejectsDimensionWithTwoTypes() {
        var p = new LinkedMultiValueMap<String, String>();
        p.set("facets", "{\"20\":[201]}");
        p.set("ranges", "{\"20\":{\"min\":\"1\"}}");
        assertThrows(CatalogRequestException.class, () -> parser.parse(p));
    }
    @Test void boundsInputSize() {
        var p = new LinkedMultiValueMap<String, String>();
        p.set("facets", " ".repeat(16385));
        assertThrows(CatalogRequestException.class, () -> parser.parse(p));
    }
}
