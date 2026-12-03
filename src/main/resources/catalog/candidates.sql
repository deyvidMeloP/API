WITH base AS MATERIALIZED (
 SELECT p.id,p.manufacturer_id,$candidatePrice AS advertised_price,p.visits,$searchName AS search_name FROM catalog.product p
 JOIN catalog.product_category principal ON principal.product_id=p.id AND principal.is_primary
 WHERE p.published AND $textPredicate AND principal.category_id=ANY(CAST(:visibleCategories AS integer[]))
 AND (CAST(:category AS integer) IS NULL OR p.id IN (
 SELECT pc.product_id FROM catalog.product_category pc
 WHERE pc.category_id=ANY(CAST(:scopeCategories AS integer[]))))
 AND (CAST(:availability AS text) IS NULL OR :availability='in-stock' AND p.stock_quantity>0
 OR :availability='out-of-stock' AND p.stock_quantity=0 OR :availability='unknown' AND p.stock_quantity IS NULL)
),
selected_enum AS MATERIALIZED (SELECT key::integer AS attribute_id,value FROM jsonb_each(CAST(:enums AS jsonb))),
selected_number AS MATERIALIZED (SELECT key::integer AS attribute_id,value FROM jsonb_each(CAST(:ranges AS jsonb))),
selected_attributes AS MATERIALIZED (SELECT attribute_id FROM selected_enum UNION SELECT attribute_id FROM selected_number),
matched AS MATERIALIZED (
 SELECT e.product_id,e.attribute_id FROM catalog.product_attribute_enum e
 JOIN selected_enum f ON f.attribute_id=e.attribute_id
 JOIN LATERAL jsonb_array_elements_text(f.value) selected_option ON e.option_id=selected_option.value::integer
 JOIN base b ON b.id=e.product_id GROUP BY e.product_id,e.attribute_id
 UNION ALL
 SELECT n.product_id,n.attribute_id FROM catalog.product_attribute_number n JOIN selected_number f ON f.attribute_id=n.attribute_id
 JOIN base b ON b.id=n.product_id
 WHERE (NOT jsonb_exists(f.value,'min') OR n.value>=(f.value->>'min')::numeric)
 AND (NOT jsonb_exists(f.value,'max') OR n.value<=(f.value->>'max')::numeric)
),
match_groups AS MATERIALIZED (SELECT product_id,array_agg(attribute_id) AS attributes FROM matched GROUP BY product_id),
candidates AS MATERIALIZED (
 SELECT b.*,$textScore AS text_rank,ARRAY(SELECT attribute_id FROM selected_attributes
 WHERE NOT(attribute_id=ANY(coalesce(m.attributes,ARRAY[]::integer[])))) AS missing_attributes,
 coalesce((CAST(:minPrice AS numeric) IS NULL OR b.advertised_price>=:minPrice)
 AND (CAST(:maxPrice AS numeric) IS NULL OR b.advertised_price<=:maxPrice),false) AS price_matches,
 (CAST(:manufacturers AS integer[]) IS NULL OR coalesce(b.manufacturer_id=ANY(CAST(:manufacturers AS integer[])),false)) AS manufacturer_matches
 FROM base b LEFT JOIN match_groups m ON m.product_id=b.id
)
