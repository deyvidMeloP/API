package com.Kabum.catalog.query;

import com.Kabum.catalog.api.CatalogDtos.Search;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.Types;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;

final class CatalogSearchQuery {
    private final Search filter;
    private final MapSqlParameterSource parameters;
    private final List<String> nameTerms = new ArrayList<>();
    private final List<String> matches = new ArrayList<>();
    private boolean manufacturerMatches;

    CatalogSearchQuery(Search filter, NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this.filter = filter;
        parameters = new MapSqlParameterSource()
            .addValue("limit", filter.size()).addValue("offset", (long) filter.page() * filter.size())
            .addValue("minPrice", filter.minPrice() == null ? null : new BigDecimal(filter.minPrice()), Types.NUMERIC)
            .addValue("maxPrice", filter.maxPrice() == null ? null : new BigDecimal(filter.maxPrice()), Types.NUMERIC)
            .addValue("availability", filter.availability(), Types.VARCHAR)
            .addValue("manufacturers", filter.manufacturerIds().isEmpty() ? null : filter.manufacturerIds().toArray(Integer[]::new), Types.ARRAY);
        Integer[][] scope = jdbc.queryForObject("""
            SELECT coalesce(array_agg(id) FILTER(WHERE visible),ARRAY[]::integer[]) AS visible,
                coalesce(array_agg(id) FILTER(WHERE visible AND (id=:category
                    OR :descendants AND :category=ANY(path))),ARRAY[]::integer[]) AS scope
            FROM catalog.category_path
            """, new MapSqlParameterSource().addValue("category", filter.categoryId(), Types.INTEGER)
                .addValue("descendants", filter.includeDescendants()),
            (rs, row) -> new Integer[][]{(Integer[]) rs.getArray("visible").getArray(), (Integer[]) rs.getArray("scope").getArray()});
        parameters.addValue("visibleCategories", scope[0], Types.ARRAY).addValue("scopeCategories", scope[1], Types.ARRAY);
        try {
            Map<Integer, Map<String, BigDecimal>> ranges = new TreeMap<>();
            filter.numericRanges().forEach((id, range) -> {
                Map<String, BigDecimal> bounds = new TreeMap<>();
                if (range.min() != null) bounds.put("min", new BigDecimal(range.min()));
                if (range.max() != null) bounds.put("max", new BigDecimal(range.max()));
                ranges.put(id, bounds);
            });
            parameters.addValue("enums", mapper.writeValueAsString(filter.enumSelections()))
                .addValue("ranges", mapper.writeValueAsString(ranges));
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) {
            throw new IllegalArgumentException("Filtros não serializáveis", error);
        }
        if (filter.q() != null) prepareText(jdbc);
    }

    private void prepareText(NamedParameterJdbcTemplate jdbc) {
        String[] normalized = jdbc.queryForObject("""
            SELECT catalog.search_normalize(:query) AS whole,
                ARRAY(SELECT catalog.search_normalize(term) FROM unnest(CAST(:terms AS text[])) term) AS terms
            """, new MapSqlParameterSource().addValue("query", filter.q())
                .addValue("terms", filter.q().split(" "), Types.ARRAY), (rs, row) -> {
                    String[] terms = (String[]) rs.getArray("terms").getArray();
                    String[] values = new String[terms.length + 1];
                    values[0] = rs.getString("whole");
                    System.arraycopy(terms, 0, values, 1, terms.length);
                    return values;
                });
        parameters.addValue("searchQuery", normalized[0]).addValue("searchWhole", "%" + escape(normalized[0]) + "%")
            .addValue("searchPrefix", escape(normalized[0]) + "%");
        String[] patterns = Arrays.stream(normalized).skip(1).map(value -> "%" + escape(value) + "%").toArray(String[]::new);
        Map<Integer, Integer[]> makers = new HashMap<>();
        jdbc.query("""
            SELECT term.ordinality,coalesce(array_agg(m.id) FILTER(WHERE m.id IS NOT NULL),ARRAY[]::integer[]) AS ids
            FROM unnest(CAST(:patterns AS text[])) WITH ORDINALITY term(pattern,ordinality)
            LEFT JOIN catalog.manufacturer m ON m.search_name LIKE term.pattern ESCAPE '!'
            GROUP BY term.ordinality
            """, new MapSqlParameterSource().addValue("patterns", patterns, Types.ARRAY), (rs, row) -> {
                makers.put(rs.getInt("ordinality") - 1, (Integer[]) rs.getArray("ids").getArray());
                return 0;
            });
        for (int i = 0; i < patterns.length; i++) {
            parameters.addValue("search" + i, patterns[i]);
            String name = "p.search_name LIKE :search" + i + " ESCAPE '!'";
            nameTerms.add(name);
            Integer[] ids = makers.getOrDefault(i, new Integer[0]);
            if (ids.length == 0) matches.add(name);
            else {
                manufacturerMatches = true;
                parameters.addValue("maker" + i, ids, Types.ARRAY);
                matches.add("(" + name + " OR pm.manufacturer_id=ANY(CAST(:maker" + i + " AS integer[])))");
            }
        }
    }

    MapSqlParameterSource parameters() { return parameters; }

    String from() {
        return " FROM public.product p JOIN catalog.product_metadata pm ON pm.id=p.id_product"
            + " JOIN catalog.product_category principal ON principal.product_id=p.id_product AND principal.is_primary";
    }

    String eligibility() {
        String scope = filter.categoryId() == null ? "" : " AND EXISTS(SELECT 1 FROM catalog.product_category pc WHERE pc.product_id=p.id_product AND pc.category_id=ANY(CAST(:scopeCategories AS integer[])))";
        return "pm.published AND principal.category_id=ANY(CAST(:visibleCategories AS integer[]))" + scope;
    }

    String textPredicate() { return matches.isEmpty() ? "TRUE" : String.join(" AND ", matches); }

    String namePredicate() { return String.join(" AND ", nameTerms); }

    String bucket(int rank) {
        return switch (rank) {
            case 0 -> "p.search_name=:searchQuery";
            case 1 -> "p.search_name LIKE :searchPrefix ESCAPE '!' AND p.search_name<>:searchQuery";
            case 2 -> "p.search_name LIKE :searchWhole ESCAPE '!' AND p.search_name NOT LIKE :searchPrefix ESCAPE '!'";
            case 3 -> namePredicate() + " AND p.search_name NOT LIKE :searchWhole ESCAPE '!'";
            case 4 -> textPredicate() + " AND NOT (" + namePredicate() + ")";
            default -> throw new IllegalArgumentException("Faixa de relevância inválida");
        };
    }

    boolean possibleBucket(int rank) {
        return (rank != 3 || nameTerms.size() > 1) && (rank != 4 || manufacturerMatches);
    }

    String rank(String alias) {
        if (filter.q() == null) return "0";
        String name = alias + ".search_name";
        return "CASE WHEN " + name + "=:searchQuery THEN 0 WHEN " + name + " LIKE :searchPrefix ESCAPE '!' THEN 1 WHEN "
            + name + " LIKE :searchWhole ESCAPE '!' THEN 2 WHEN " + namePredicate().replace("p.search_name", name) + " THEN 3 ELSE 4 END";
    }

    private static String escape(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
