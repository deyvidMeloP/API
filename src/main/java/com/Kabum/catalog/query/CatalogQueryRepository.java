package com.Kabum.catalog.query;

import com.Kabum.catalog.api.CatalogDtos.*;
import com.Kabum.catalog.pricing.CatalogPaymentPolicy;
import org.springframework.beans.factory.annotation.Autowired;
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
    private final CatalogPaymentPolicy payments;
    private final String candidates;
    private final String facetSql;
    private final String attributeSql;

    public CatalogQueryRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this(jdbc, mapper, CatalogPaymentPolicy.demo());
    }

    @Autowired
    public CatalogQueryRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper, CatalogPaymentPolicy payments) {
        this.payments = payments;
        this.jdbc = jdbc;
        this.mapper = mapper;
        try {
            candidates = new ClassPathResource("catalog/candidates.sql").getContentAsString(StandardCharsets.UTF_8);
            facetSql = new ClassPathResource("catalog/facets.sql").getContentAsString(StandardCharsets.UTF_8);
            attributeSql = new ClassPathResource("catalog/selected-attributes.sql").getContentAsString(StandardCharsets.UTF_8);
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

    public record SearchResult(List<ProductCard> products, Aggregate aggregate) {}

    public SearchResult search(Search filter, List<Definition> definitions, boolean includeFacets) {
        CatalogSearchQuery query = prepare(filter, definitions, includeFacets);
        String pageRows = "SELECT 'page',-1,filtered.id,NULL,0,NULL,NULL,row_number() OVER(ORDER BY " + order(filter) + ") FROM selected_page filtered";
        String sql = candidates(query, filter) + selection(query, filter) + facetSql + facetRows(pageRows);
        List<FacetStat> rows = jdbc.query(sql, query.parameters(), (rs, n) -> facet(rs));
        List<Integer> ids = rows.stream().filter(row -> row.kind().equals("page")).map(FacetStat::optionId).toList();
        return new SearchResult(hydrate(ids), aggregate(rows));
    }

    public List<ProductCard> page(Search filter) {
        CatalogSearchQuery query = prepare(filter, List.of(), false);
        List<Integer> ids = jdbc.query(candidates(query, filter) + selection(query, filter)
            + " SELECT filtered.id FROM selected_page filtered ORDER BY " + order(filter), query.parameters(), (rs, n) -> rs.getInt("id"));
        return hydrate(ids);
    }

    public List<ProductCard> suggestions(Search filter) {
        CatalogSearchQuery query = prepare(filter, List.of(), false);
        List<Integer> ids = new ArrayList<>();
        for (int rank = 0; rank < 5 && ids.size() < filter.size(); rank++) {
            if (!query.possibleBucket(rank)) continue;
            query.parameters().addValue("remaining", filter.size() - ids.size());
            ids.addAll(jdbc.query("SELECT p.id" + query.from() + " WHERE " + query.eligibility()
                + " AND (" + query.bucket(rank) + ") ORDER BY p.id LIMIT :remaining",
                query.parameters(), (rs, n) -> rs.getInt("id")));
        }
        return hydrate(ids);
    }

    public Aggregate aggregate(Search filter, List<Definition> definitions, boolean includeFacets) {
        CatalogSearchQuery query = prepare(filter, definitions, includeFacets);
        return aggregate(jdbc.query(candidates(query, filter) + facetSql + facetRows(null), query.parameters(), (rs, n) -> facet(rs)));
    }

    private String facetRows(String pageRows) {
        return " SELECT kind,attribute_id,option_id,label,count,minimum,maximum FROM (SELECT * FROM facet_rows"
            + (pageRows == null ? "" : " UNION ALL " + pageRows)
            + ") result ORDER BY attribute_id,option_order,option_id,kind";
    }

    private Aggregate aggregate(List<FacetStat> rows) {
        FacetStat summary = rows.stream().filter(row -> row.kind().equals("summary")).findFirst().orElseThrow();
        FacetStat price = rows.stream().filter(row -> row.kind().equals("price")).findFirst().orElseThrow();
        return new Aggregate(summary.count(), new PriceBounds(price.minimum(), price.maximum()),
            rows.stream().filter(row -> !Set.of("summary", "price", "page").contains(row.kind())).toList());
    }

    private FacetStat facet(ResultSet rs) throws SQLException {
        return new FacetStat(rs.getString("kind"), rs.getInt("attribute_id"), rs.getInt("option_id"), rs.getString("label"), rs.getLong("count"), decimal(rs, "minimum"), decimal(rs, "maximum"));
    }

    private CatalogSearchQuery prepare(Search filter, List<Definition> definitions, boolean includeFacets) {
        CatalogSearchQuery query = new CatalogSearchQuery(filter, jdbc, mapper);
        query.parameters().addValue("includeFacets", includeFacets)
            .addValue("facetIds", (includeFacets ? definitions.stream().map(Definition::id).toList() : List.<Integer>of()).toArray(Integer[]::new), Types.ARRAY);
        return query;
    }

    private String candidates(CatalogSearchQuery query, Search filter) {
        boolean attributes = !filter.enumSelections().isEmpty() || !filter.numericRanges().isEmpty();
        return candidates.replace("$from", query.from()).replace("$eligibility", query.eligibility())
            .replace("$textPredicate", query.textPredicate())
            .replace("$searchName", filter.sort().equals("relevance") ? "p.search_name" : "NULL::text")
            .replace("$availability", filter.availability() == null ? "" : "AND (:availability='in-stock' AND p.stock_quantity>0 OR :availability='out-of-stock' AND p.stock_quantity=0 OR :availability='unknown' AND p.stock_quantity IS NULL)")
            .replace("$attributeCtes", attributes ? attributeSql : "")
            .replace("$attributeJoin", attributes ? "LEFT JOIN match_groups m ON m.product_id=b.id" : "")
            .replace("$missingAttributes", attributes ? "ARRAY(SELECT attribute_id FROM selected_attributes WHERE NOT(attribute_id=ANY(coalesce(m.attributes,ARRAY[]::integer[]))))" : "ARRAY[]::integer[]");
    }

    private String selection(CatalogSearchQuery query, Search filter) {
        return ", selected_page AS MATERIALIZED (SELECT filtered.*, " + query.rank("filtered")
            + " AS text_rank FROM candidates filtered WHERE cardinality(filtered.missing_attributes)=0 AND filtered.price_matches AND filtered.manufacturer_matches ORDER BY "
            + order(filter) + " LIMIT :limit OFFSET :offset) ";
    }

    private String order(Search filter) {
        return switch (filter.sort()) {
            case "price_asc" -> "filtered.advertised_price ASC NULLS LAST,filtered.id";
            case "price_desc" -> "filtered.advertised_price DESC NULLS LAST,filtered.id";
            case "relevance" -> "text_rank,filtered.id";
            case "visits_desc" -> "filtered.visits DESC,filtered.id";
            default -> "filtered.id";
        };
    }

    public List<ProductCard> hydrate(List<Integer> ids) {
        if (ids.isEmpty()) return List.of();
        return jdbc.query(cardSelect("catalog.product") + " WHERE c.id=ANY(CAST(:pageIds AS integer[])) ORDER BY array_position(CAST(:pageIds AS integer[]),c.id)",
            new MapSqlParameterSource().addValue("pageIds", ids.toArray(Integer[]::new), Types.ARRAY), (rs, n) -> card(rs));
    }

    public List<ProductCard> cartProducts(List<Integer> ids) {
        if (ids.isEmpty()) return List.of();
        return jdbc.query(cardSelect("catalog.product") + " WHERE c.id=ANY(CAST(:cartIds AS integer[])) AND c.published AND cp.visible",
            new MapSqlParameterSource().addValue("cartIds", ids.toArray(Integer[]::new), Types.ARRAY), (rs, n) -> card(rs));
    }

    public Optional<ProductCard> product(int id) {
        List<ProductCard> products = jdbc.query(cardSelect("catalog.product") + " WHERE c.id=:id AND c.published AND cp.visible", Map.of("id", id), (rs, n) -> card(rs));
        return products.stream().findFirst();
    }

    public List<ProductCard> related(int id, int limit) {
        return jdbc.query(cardSelect("catalog.product") + " JOIN catalog.related_products(:id,:limit) related ON related.product_id=c.id ORDER BY c.visits DESC,c.id", Map.of("id", id, "limit", limit), (rs, n) -> card(rs));
    }

    public String description(int id) {
        return jdbc.queryForObject("SELECT description FROM catalog.product WHERE id=:id", Map.of("id", id), String.class);
    }

    public List<ProductImage> images(int id) {
        return jdbc.query("SELECT * FROM catalog.product_image WHERE product_id=:id AND source='COLLECTION' ORDER BY display_order,id", Map.of("id", id), (rs, n) -> new ProductImage(rs.getInt("id"), rs.getString("url"), rs.getInt("display_order"), "COLLECTION"));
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
        return "SELECT c.*,(SELECT url FROM catalog.product_image image WHERE image.product_id=c.id AND image.is_primary) AS image_url,m.name AS manufacturer_name,m.slug AS manufacturer_slug,m.logo_url,m.secondary_logo_url,k.id AS category_id,k.name AS category_name,k.slug AS category_slug,k.parent_id AS category_parent_id,k.display_order AS category_display_order,k.image_url AS category_image_url FROM " + source + " c LEFT JOIN catalog.manufacturer m ON m.id=c.manufacturer_id JOIN catalog.product_category principal ON principal.product_id=c.id AND principal.is_primary JOIN catalog.category k ON k.id=principal.category_id JOIN catalog.category_path cp ON cp.id=k.id";
    }
    private ProductCard card(ResultSet rs) throws SQLException {
        Integer maker =(Integer) rs.getObject("manufacturer_id");
        Manufacturer manufacturer = maker == null ? null : new Manufacturer(maker, rs.getString("manufacturer_name"), rs.getString("manufacturer_slug"), rs.getString("logo_url"), rs.getString("secondary_logo_url"));
        Integer stock =(Integer) rs.getObject("stock_quantity");
        String availability = stock == null ? "unknown" : stock> 0 ? "in-stock" : "out-of-stock";
        return new ProductCard(rs.getInt("id"), rs.getString("name"), rs.getString("slug"), rs.getString("image_url"), new Price(decimal(rs, "base_price"), "BRL", "BASE", decimal(rs, "discount_percent")), new Price(decimal(rs, "advertised_price"), "BRL", "ADVERTISED_CASH", decimal(rs, "discount_percent")), availability, stock, manufacturer, rs.getLong("visits"), category(rs, "category_"), payments.quote(rs.getBigDecimal("base_price"), rs.getBigDecimal("advertised_price"), stock));
    }
    private CategorySummary category(ResultSet rs, String prefix) throws SQLException {
        return new CategorySummary(rs.getInt(prefix + "id"), rs.getString(prefix + "name"), rs.getString(prefix + "slug"), (Integer) rs.getObject(prefix + "parent_id"), rs.getInt(prefix + "display_order"), rs.getString(prefix + "image_url"));
    }
    private String decimal(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        if (value == null || Set.of("NaN", "Infinity", "-Infinity").contains(value)) return null;
        BigDecimal decimal = new BigDecimal(value);
        return Set.of("base_price", "discount_percent").contains(column) ? decimal.stripTrailingZeros().toPlainString() : decimal.toPlainString();
    }

    private String array(List<Integer> ids) {
        return "{" + String.join(",", ids.stream().map(String::valueOf).toList()) + "}";
    }
}
