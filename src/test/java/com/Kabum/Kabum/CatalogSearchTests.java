package com.Kabum.Kabum;

import com.Kabum.catalog.api.*;
import com.Kabum.catalog.query.CatalogQueryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Types;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.util.LinkedMultiValueMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.mockito.ArgumentCaptor;

class CatalogSearchTests {
    private final CatalogFilterParser parser = new CatalogFilterParser(new ObjectMapper());
    private LinkedMultiValueMap<String,String> query(String q) {
        var values = new LinkedMultiValueMap<String,String>();
        values.set("q", q);
        return values;
    }
    @Test void absentAndBlankKeepPreviousDefaults() {
        assertNull(parser.parse(new LinkedMultiValueMap<>()).q());
        assertNull(parser.parse(query("  \t ")).q());
        assertEquals("id", parser.parse(query(" ")).sort());
    }
    @Test void normalizesUnicodeAndWhitespaceWithoutChangingDisplayedCase() {
        var f = parser.parse(query("  Ｒｙｚｅｎ\t Órion\n東京 😀  "));
        assertEquals("Ryzen Órion 東京 😀", f.q());
        assertEquals("relevance", f.sort());
    }
    @Test void acceptsCodePointBoundary() {
        assertEquals(120, parser.parse(query("😀".repeat(120))).q().codePointCount(0,240));
        assertThrows(CatalogRequestException.class, () -> parser.parse(query("😀".repeat(121))));
    }
    @ParameterizedTest @ValueSource(strings={"a b c d e f g h i", "bad\u0000query", "bad\u200Dquery", "\uD800"})
    void rejectsUnsafeOrExcessiveTerms(String q) {
        assertEquals(400, assertThrows(CatalogRequestException.class, () -> parser.parse(query(q))).status());
    }
    @Test void boundsRawInputBeforeNormalization() {
        assertThrows(CatalogRequestException.class, () -> parser.parse(query(" ".repeat(513))));
        assertThrows(CatalogRequestException.class, () -> parser.parse(query("a".repeat(121))));
    }
    @Test void rejectsRepeatedQuery() {
        var p = query("ryzen"); p.add("q","intel");
        assertThrows(CatalogRequestException.class, () -> parser.parse(p));
    }
    @Test void keepsLiteralOperatorsAndPunctuation() {
        assertEquals("50%_ + USB/C & 'OR' --", parser.parse(query("50%_ + USB/C & 'OR' --")).q());
    }
    @Test void explicitSortOverridesRelevance() {
        var p=query("ryzen"); p.set("sort","price_asc");
        assertEquals("price_asc",parser.parse(p).sort());
        p.set("sort","id"); assertEquals("id",parser.parse(p).sort());
    }
    @Test void rejectsRelevanceWithoutTerm() {
        var p=query(" "); p.set("sort","relevance");
        assertThrows(CatalogRequestException.class, () -> parser.parse(p));
    }
    @Test void suggestionDefaultsAreLimitedAndRanked() {
        var f=parser.suggestions(query("ryzen"));
        assertEquals(6,f.size()); assertEquals(0,f.page()); assertEquals("relevance",f.sort());
    }
    @ParameterizedTest @ValueSource(strings={"", "x", " ", "\t"})
    void rejectsTooShortSuggestions(String q) {
        assertThrows(CatalogRequestException.class, () -> parser.suggestions(query(q)));
    }
    @ParameterizedTest @ValueSource(strings={"0","9","-1","1.5","x"})
    void boundsSuggestionLimit(String limit) {
        var p=query("ryzen");p.set("limit",limit);
        assertThrows(CatalogRequestException.class, () -> parser.suggestions(p));
    }
    @Test void rejectsExtraOrRepeatedSuggestionParameters() {
        var p=query("ryzen");p.set("includeFacets","true");
        assertThrows(CatalogRequestException.class, () -> parser.suggestions(p));
        p.remove("includeFacets");p.add("limit","2");p.add("limit","3");
        assertThrows(CatalogRequestException.class, () -> parser.suggestions(p));
    }
    @Test @SuppressWarnings({"unchecked","rawtypes"}) void bindsEscapedTermsInsteadOfEmbeddingInput() {
        var jdbc=mock(NamedParameterJdbcTemplate.class);
        when(jdbc.queryForObject(anyString(),any(SqlParameterSource.class),any(RowMapper.class))).thenAnswer(call ->
            call.getArgument(0,String.class).contains("SELECT catalog.search_normalize")
                ? new String[]{"50%_! 'or'", "50%_!", "'or'"} : new Integer[][]{{100,110},{}});
        var repository=new CatalogQueryRepository(jdbc,new ObjectMapper());
        repository.page(parser.parse(query("50%_! 'OR'")));
        var sql=ArgumentCaptor.forClass(String.class);
        var parameters=ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(jdbc,atLeastOnce()).query(sql.capture(),parameters.capture(),any(RowMapper.class));
        assertFalse(sql.getValue().contains("50%_!"));
        assertTrue(sql.getValue().contains(":search0"));
        assertFalse(sql.getValue().contains("$"));
        assertEquals(Types.ARRAY,parameters.getValue().getSqlType("visibleCategories"));
        assertInstanceOf(Integer[].class,parameters.getValue().getValue("visibleCategories"));
        assertTrue(sql.getValue().contains("selected_page AS MATERIALIZED"));
        assertEquals("%50!%!_!!%",parameters.getValue().getValue("search0"));
        assertEquals("%'or'%",parameters.getValue().getValue("search1"));
        assertEquals(6,parser.suggestions(query("model")).size());
    }
}
