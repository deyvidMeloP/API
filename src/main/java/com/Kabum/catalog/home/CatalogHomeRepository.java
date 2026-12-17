package com.Kabum.catalog.home;

import com.Kabum.catalog.api.CatalogDtos.Manufacturer;
import com.Kabum.catalog.query.CatalogQueryRepository;
import java.sql.Types;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import static com.Kabum.catalog.api.CatalogRequestException.missing;
import static com.Kabum.catalog.home.CatalogHomeDtos.*;

public class CatalogHomeRepository {
    private static final String VISIBLE = "WITH visible AS MATERIALIZED (SELECT id,path FROM catalog.category_path WHERE visible) ";
    private static final String ELIGIBLE = " p.published AND principal.category_id IN(SELECT id FROM visible) ";
    private final NamedParameterJdbcTemplate jdbc;
    private final CatalogQueryRepository products;

    public CatalogHomeRepository(NamedParameterJdbcTemplate jdbc, CatalogQueryRepository products) {
        this.jdbc = jdbc;
        this.products = products;
    }

    public Showcase showcase(String key, Integer category, int limit) {
        boolean visits = key.equals("most-visited");
        var parameters = new MapSqlParameterSource().addValue("key", key)
            .addValue("category", category, Types.INTEGER).addValue("limit", limit);
        String title = visits ? "MAIS VISITADOS" : jdbc.query(
            "SELECT title FROM catalog.editorial_collection WHERE key=:key AND active", parameters,
            (row, index) -> row.getString("title")).stream().findFirst().orElseThrow(() -> missing());
        String editorial = visits ? "" : " JOIN catalog.editorial_collection_product editorial ON editorial.product_id=p.id AND editorial.collection_key=:key ";
        String scope = category == null ? "" : " AND EXISTS(SELECT 1 FROM catalog.product_category pc WHERE pc.product_id=p.id AND pc.category_id IN(SELECT id FROM visible WHERE :category=ANY(path))) ";
        String order = visits ? "p.visits DESC,p.id" : "editorial.display_order,p.id";
        List<Integer> ids = jdbc.query(VISIBLE + "SELECT p.id FROM catalog.product p"
            + " JOIN catalog.product_category principal ON principal.product_id=p.id AND principal.is_primary"
            + editorial + " WHERE " + ELIGIBLE + scope + " ORDER BY " + order + " LIMIT :limit",
            parameters, (row, index) -> row.getInt("id"));
        return new Showcase(key, title, visits ? "visits_desc" : "editorial", category, limit, products.hydrate(ids));
    }

    public List<Manufacturer> manufacturers(int limit) {
        return jdbc.query(VISIBLE + "SELECT m.* FROM catalog.manufacturer m WHERE EXISTS("
            + "SELECT 1 FROM catalog.product p JOIN catalog.product_category principal"
            + " ON principal.product_id=p.id AND principal.is_primary"
            + " WHERE p.manufacturer_id=m.id AND " + ELIGIBLE + ") ORDER BY m.name,m.id LIMIT :limit",
            Map.of("limit", limit), (row, index) -> new Manufacturer(row.getInt("id"), row.getString("name"),
                row.getString("slug"), row.getString("logo_url"), row.getString("secondary_logo_url")));
    }
}
