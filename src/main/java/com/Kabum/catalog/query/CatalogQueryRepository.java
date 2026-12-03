package com.Kabum.catalog.query;

import com.Kabum.catalog.api.CatalogDtos.*;
import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.namedparam.*;

public class CatalogQueryRepository {

    public record CategoryRow(CategorySummary summary, List<Integer> path) {
    }

    public record Definition(int id, String code, String name, String type, String unit, int order) {
    }

    public record Aggregate(long total, PriceBounds bounds, List<FacetStat> stats) {}

    public record FacetStat(String kind, int attributeId, int optionId, String label, long count, String minimum, String maximum) {
    }
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final String candidates;
    private final String facetSql;

    public CatalogQueryRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        try {
            candidates = new ClassPathResource("catalog/candidates.sql").getContentAsString(StandardCharsets.UTF_8);
            facetSql = new ClassPathResource("catalog/facets.sql").getContentAsString(StandardCharsets.UTF_8);
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<CategoryRow> categories() {
        return jdbc.query("SELECT c.*,p.path FROM catalog.category c JOIN catalog.category_path p ON p.id=c.id AND p.visible ORDER BY c.display_order,c.id", Map.of(), (rs, n) -> new CategoryRow(category(rs, ""), List.of((Integer[]) rs.getArray("path").getArray())));
    }

    public List<Definition> definitions(Integer category, boolean descendants) {
        String query = category == null ? "SELECT d.id AS attribute_id,d.code,d.name,d.value_type,u.symbol AS unit_symbol,min(ca.display_order) AS display_order FROM catalog.attribute_definition d JOIN catalog.category_attribute ca ON ca.attribute_id=d.id JOIN catalog.category_path p ON p.id=ca.category_id AND p.visible LEFT JOIN catalog.unit u ON u.id=d.unit_id WHERE d.active AND d.filterable GROUP BY d.id,u.symbol ORDER BY min(ca.display_order),d.id" : "SELECT * FROM catalog.available_facets(:category,:descendants)";
        return jdbc.query(query, new MapSqlParameterSource()
                .addValue("category", category)
                .addValue("descendants", descendants), (rs, n) -> new Definition(rs.getInt("attribute_id"), rs.getString("code"), rs.getString("name"), rs.getString("value_type"), rs.getString("unit_symbol"), rs.getInt("display_order")));
    }

    public boolean categoryExists(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            WITH RECURSIVE ancestors AS (
                SELECT id,parent_id,active FROM catalog.category WHERE id=:id
                UNION ALL SELECT c.id,c.parent_id,c.active FROM catalog.category c
                JOIN ancestors a ON c.id=a.parent_id
            ) SELECT coalesce(bool_and(active),false) FROM ancestors
            """, Map.of("id", id), Boolean.class));
    }

    public boolean optionsExist(Map<Integer, List<Integer>> selections) {
        if (selections.isEmpty()) return true;
        try {
            return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT NOT EXISTS (
                    SELECT 1 FROM jsonb_each(CAST(:enums AS jsonb)) f
                    CROSS JOIN LATERAL jsonb_array_elements_text(f.value) chosen(value)
                    LEFT JOIN catalog.attribute_option o ON o.attribute_id=f.key::integer
                        AND o.id=chosen.value::integer AND o.active
                    WHERE o.id IS NULL
                )
                """, Map.of("enums", mapper.writeValueAsString(selections)), Boolean.class));
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) {
            throw new IllegalArgumentException("Seleções não serializáveis", error);
        }
    }

    public boolean manufacturersExist(List<Integer> ids) {
        return ids.isEmpty() || jdbc.queryForObject(
            "SELECT count(*) FROM catalog.manufacturer WHERE id=ANY(CAST(:ids AS integer[]))",
            Map.of("ids", array(ids)), Integer.class) == ids.size();
    }

    public List<ProductCard> page(Search filter) {
        MapSqlParameterSource p = parameters(filter);
        p
                .addValue("limit", filter.size())
                .addValue("offset", (long) filter.page() * filter.size());
        String order = switch (filter.sort()) {
            case "price_asc" -> "filtered.advertised_price ASC NULLS LAST,filtered.id";
            case "price_desc" -> "filtered.advertised_price DESC NULLS LAST,filtered.id";
            case "relevance" -> "filtered.text_rank,filtered.id";
            case "visits_desc" -> "coalesce(filtered.visits,0) DESC,filtered.id";
            default -> "filtered.id";
        }
        ;
        boolean needsPrice = filter.minPrice() != null || filter.maxPrice() != null || filter.sort().startsWith("price_");
        String selection = ", selected_page AS MATERIALIZED (SELECT filtered.id,filtered.text_rank,filtered.advertised_price,filtered.visits FROM candidates filtered"
            + " WHERE cardinality(filtered.missing_attributes)=0 AND filtered.price_matches AND filtered.manufacturer_matches"
            + " ORDER BY " + order + " LIMIT :limit OFFSET :offset) ";
        return jdbc.query(candidates(filter, filter.sort().equals("relevance"), needsPrice) + selection + cardSelect("catalog.product")
            + " JOIN selected_page filtered ON filtered.id=c.id ORDER BY " + order, p, (rs, n) -> card(rs));
    }

    public Aggregate aggregate(Search filter, List<Definition> definitions, boolean includeFacets) {
        MapSqlParameterSource p = parameters(filter)
                .addValue("includeFacets", includeFacets)
                .addValue("facetIds", (includeFacets ? definitions.stream().map(Definition::id).toList() : List.<Integer>of()).toArray(Integer[]::new), Types.ARRAY);
        List<FacetStat> rows = jdbc.query(candidates(filter, false, true) + facetSql, p, (rs, n) -> new FacetStat(rs.getString("kind"), rs.getInt("attribute_id"), rs.getInt("option_id"), rs.getString("label"), rs.getLong("count"), decimal(rs, "minimum"), decimal(rs, "maximum")));
        FacetStat summary = rows.stream().filter(row -> row.kind().equals("summary")).findFirst().orElseThrow();
        FacetStat price = rows.stream().filter(row -> row.kind().equals("price")).findFirst().orElseThrow();
        return new Aggregate(summary.count(), new PriceBounds(price.minimum(), price.maximum()),
            rows.stream().filter(row -> !Set.of("summary", "price").contains(row.kind())).toList());
    }

    public Optional<ProductCard> product(int id) {
        List<ProductCard> products = jdbc.query(cardSelect("catalog.product") + " WHERE c.id=:id AND c.published AND cp.visible", Map.of("id", id), (rs, n) -> card(rs));
        return products.stream().findFirst();
    }

    public List<ProductCard> related(int id, int limit) {
        return jdbc.query(cardSelect("catalog.product") + " JOIN catalog.related_products(:id,:limit) related ON related.product_id=c.id ORDER BY coalesce(c.visits,0) DESC,c.id", Map.of("id", id, "limit", limit), (rs, n) -> card(rs));
    }

    public List<ProductImage> images(int id) {
        return jdbc.query("SELECT * FROM catalog.product_image WHERE product_id=:id ORDER BY display_order,id", Map.of("id", id), (rs, n) -> new ProductImage(rs.getInt("id"), rs.getString("url"), rs.getInt("display_order"), "COLLECTION"));
    }

    public List<CategorySummary> classifications(int id) {
        return jdbc.query("SELECT c.* FROM catalog.product_category pc JOIN catalog.category c ON c.id=pc.category_id JOIN catalog.category_path p ON p.id=pc.category_id AND p.visible WHERE pc.product_id=:id ORDER BY pc.is_primary DESC,pc.category_id", Map.of("id", id), (rs, n) -> category(rs, ""));
    }

    public List<ProductAttribute> attributes(int id) {
        return jdbc.query("""
 SELECT d.id,d.code,d.name,'enum' AS type,NULL::text AS value,NULL::text AS unit,
 jsonb_agg(jsonb_build_object('optionId',o.id,'label',o.label) ORDER BY o.display_order,o.id)::text AS options
 FROM catalog.product_attribute_enum e JOIN catalog.attribute_definition d ON d.id=e.attribute_id AND d.active
 JOIN catalog.attribute_option o ON o.id=e.option_id AND o.attribute_id=e.attribute_id AND o.active
 WHERE e.product_id=:id GROUP BY d.id
 UNION ALL SELECT d.id,d.code,d.name,'number',n.value::text,u.symbol,NULL
 FROM catalog.product_attribute_number n JOIN catalog.attribute_definition d ON d.id=n.attribute_id AND d.active LEFT JOIN catalog.unit u ON u.id=d.unit_id WHERE n.product_id=:id
 UNION ALL SELECT d.id,d.code,d.name,'text',t.value,NULL,NULL FROM catalog.product_attribute_text t JOIN catalog.attribute_definition d ON d.id=t.attribute_id AND d.active WHERE t.product_id=:id ORDER BY id
 """, Map.of("id", id), (rs, n) -> {
            int a = rs.getInt("id"); String code = rs.getString("code"), name = rs.getString("name"); return switch (rs.getString("type")) {
                case "number" -> new NumberAttribute(a, code, name, "number", rs.getString("value"), rs.getString("unit")); case "text" -> new TextAttribute(a, code, name, "text", rs.getString("value")); default -> {
                    try {
                        List<Option> options = mapper.readerForListOf(Option.class).readValue(rs.getString("options")); yield new EnumAttribute(a, code, name, "enum", options);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            };
        });
    }

    private String cardSelect(String source) {
        return "SELECT c.*,m.name AS manufacturer_name,m.slug AS manufacturer_slug,m.logo_url,m.secondary_logo_url,k.id AS category_id,k.name AS category_name,k.slug AS category_slug,k.parent_id AS category_parent_id,k.display_order AS category_display_order,k.image_url AS category_image_url FROM " + source + " c LEFT JOIN catalog.manufacturer m ON m.id=c.manufacturer_id JOIN catalog.product_category principal ON principal.product_id=c.id AND principal.is_primary JOIN catalog.category k ON k.id=principal.category_id JOIN catalog.category_path cp ON cp.id=k.id";
    }
    private ProductCard card(ResultSet rs) throws SQLException {
        Integer maker =(Integer) rs.getObject("manufacturer_id");
        Manufacturer manufacturer = maker == null ? null : new Manufacturer(maker, rs.getString("manufacturer_name"), rs.getString("manufacturer_slug"), rs.getString("logo_url"), rs.getString("secondary_logo_url"));
        Integer stock =(Integer) rs.getObject("stock_quantity");
        String availability = stock == null ? "unknown" : stock> 0 ? "in-stock" : "out-of-stock";
        return new ProductCard(rs.getInt("id"), rs.getString("name"), "product-" + rs.getInt("id"), rs.getString("image_url"), new Price(decimal(rs, "base_price"), "BRL", "BASE", decimal(rs, "discount_percent")), new Price(decimal(rs, "advertised_price"), "BRL", "ADVERTISED_CASH", decimal(rs, "discount_percent")), availability, stock, manufacturer, rs.getInt("visits"), category(rs, "category_"));
    }
    private CategorySummary category(ResultSet rs, String prefix) throws SQLException {
        return new CategorySummary(rs.getInt(prefix + "id"), rs.getString(prefix + "name"), rs.getString(prefix + "slug"), (Integer) rs.getObject(prefix + "parent_id"), rs.getInt(prefix + "display_order"), rs.getString(prefix + "image_url"));
    }
    private String decimal(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        if (value == null || Set.of("NaN", "Infinity", "-Infinity").contains(value)) return null;
        return new BigDecimal(value).toPlainString();
    }

    private MapSqlParameterSource parameters(Search f) {
        try {
            Map<Integer, Map<String, BigDecimal>> ranges = new TreeMap<>();
            f.numericRanges().forEach((id, v) -> {
                Map<String, BigDecimal> bounds = new TreeMap<>(); if (v.min() != null) bounds.put("min", new BigDecimal(v.min())); if (v.max() != null) bounds.put("max", new BigDecimal(v.max())); ranges.put(id, bounds);
            });
            MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("searchQuery", f.q(), Types.VARCHAR)
                .addValue("searchWhole", f.q() == null ? null : "%" + escape(f.q()) + "%", Types.VARCHAR)
                .addValue("searchPrefix", f.q() == null ? null : escape(f.q()) + "%", Types.VARCHAR)
                .addValue("category", f.categoryId(), Types.INTEGER)
                .addValue("descendants", f.includeDescendants())
                .addValue("enums", mapper.writeValueAsString(f.enumSelections()))
                .addValue("ranges", mapper.writeValueAsString(ranges))
                .addValue("minPrice", f.minPrice() == null ? null : new BigDecimal(f.minPrice()), Types.NUMERIC)
                .addValue("maxPrice", f.maxPrice() == null ? null : new BigDecimal(f.maxPrice()), Types.NUMERIC)
                .addValue("availability", f.availability(), Types.VARCHAR)
                .addValue("manufacturers", f.manufacturerIds().isEmpty() ? null : f.manufacturerIds().toArray(Integer[]::new), Types.ARRAY);
            if (f.q() != null) {
                String[] terms = f.q().split(" ");
                for (int i = 0; i < terms.length; i++) parameters.addValue("search" + i, "%" + escape(terms[i]) + "%");
            }
            Integer[][] scope = jdbc.queryForObject("""
                SELECT coalesce(array_agg(id) FILTER(WHERE visible),ARRAY[]::integer[]) AS visible,
                    coalesce(array_agg(id) FILTER(WHERE visible AND (id=:category
                        OR :descendants AND :category=ANY(path))),ARRAY[]::integer[]) AS scope
                FROM catalog.category_path
                """, parameters, (rs, row) -> new Integer[][]{(Integer[]) rs.getArray("visible").getArray(), (Integer[]) rs.getArray("scope").getArray()});
            return parameters
                .addValue("visibleCategories", scope[0], Types.ARRAY)

                .addValue("scopeCategories", scope[1], Types.ARRAY);

        }
        catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Filtros não serializáveis", e);
        }
    }

    private String candidates(Search filter, boolean ranked, boolean prices) {
        String template = candidates.replace("$candidatePrice", prices ? "p.advertised_price" : "NULL::numeric");
        if (filter.q() == null) return template.replace("$textPredicate", "TRUE").replace("$textScore", "0").replace("$searchName", "NULL::text");
        List<String> matches = new ArrayList<>(), names = new ArrayList<>(), productTerms = new ArrayList<>(), makerTerms = new ArrayList<>();
        for (int i = 0; i < filter.q().split(" ").length; i++) {
            String pattern = "catalog.search_normalize(:search" + i + ") ESCAPE '!'";
            names.add("b.search_name LIKE " + pattern);
            String productTerm = "catalog.search_normalize(search_product.name_product) LIKE " + pattern;
            String makerTerm = "catalog.search_normalize(m.name) LIKE " + pattern;
            productTerms.add(productTerm);
            makerTerms.add(makerTerm);
            matches.add("(" + productTerm + " OR " + makerTerm + ")");
        }
        String rank = "CASE WHEN b.search_name=catalog.search_normalize(:searchQuery) THEN 0"
            + " WHEN b.search_name LIKE catalog.search_normalize(:searchPrefix) ESCAPE '!' THEN 1"
            + " WHEN b.search_name LIKE catalog.search_normalize(:searchWhole) ESCAPE '!' THEN 2"
            + " WHEN " + String.join(" AND ", names) + " THEN 3 ELSE 4 END";
        String predicate = "p.id IN (SELECT search_product.id_product FROM public.product search_product WHERE "
            + String.join(" AND ", productTerms) + " UNION SELECT pm.id FROM catalog.product_metadata pm"
            + " JOIN public.product search_product ON search_product.id_product=pm.id"
            + " JOIN catalog.manufacturer m ON m.id=pm.manufacturer_id WHERE pm.published AND ("
            + String.join(" OR ", makerTerms) + ") AND " + String.join(" AND ", matches) + ")";
        return template.replace("$textPredicate", predicate).replace("$textScore", ranked ? rank : "0")
            .replace("$searchName", ranked ? "catalog.search_normalize(p.name)" : "NULL::text");
    }

    private String escape(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private String array(List<Integer> ids) {
        return "{" + String.join(",", ids.stream().map(String::valueOf).toList()) + "}";
    }
}
