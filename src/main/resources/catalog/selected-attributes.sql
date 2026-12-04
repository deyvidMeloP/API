selected_enum AS MATERIALIZED (SELECT key::integer AS attribute_id,value FROM jsonb_each(CAST(:enums AS jsonb))),
selected_number AS MATERIALIZED (SELECT key::integer AS attribute_id,value FROM jsonb_each(CAST(:ranges AS jsonb))),
selected_attributes AS MATERIALIZED (SELECT attribute_id FROM selected_enum UNION SELECT attribute_id FROM selected_number),
matched AS MATERIALIZED (
 SELECT e.product_id,e.attribute_id FROM catalog.product_attribute_enum e
 JOIN selected_enum f ON f.attribute_id=e.attribute_id
 JOIN LATERAL jsonb_array_elements_text(f.value) selected_option ON e.option_id=selected_option.value::integer
 GROUP BY e.product_id,e.attribute_id
 UNION ALL
 SELECT n.product_id,n.attribute_id FROM catalog.product_attribute_number n JOIN selected_number f ON f.attribute_id=n.attribute_id
 WHERE (NOT jsonb_exists(f.value,'min') OR n.value>=(f.value->>'min')::numeric)
 AND (NOT jsonb_exists(f.value,'max') OR n.value<=(f.value->>'max')::numeric)
),
match_groups AS MATERIALIZED (SELECT product_id,array_agg(attribute_id) AS attributes FROM matched GROUP BY product_id),
