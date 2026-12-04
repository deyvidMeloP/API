WITH base AS NOT MATERIALIZED (
 SELECT p.id_product AS id,pm.manufacturer_id,
 CASE WHEN p.price>=0 AND p.price<'Infinity'::float8 AND coalesce(p.discount,0) BETWEEN 0 AND 100
 THEN round(p.price::numeric*(1-coalesce(p.discount,0)::numeric/100),2) END AS advertised_price,
 p.visits_product AS visits,$searchName AS search_name
 $from
 WHERE $eligibility AND $textPredicate
 $availability
),
$attributeCtes
candidates AS MATERIALIZED (
 SELECT b.*,$missingAttributes AS missing_attributes,
 coalesce((CAST(:minPrice AS numeric) IS NULL OR b.advertised_price>=:minPrice)
 AND (CAST(:maxPrice AS numeric) IS NULL OR b.advertised_price<=:maxPrice),false) AS price_matches,
 (CAST(:manufacturers AS integer[]) IS NULL OR coalesce(b.manufacturer_id=ANY(CAST(:manufacturers AS integer[])),false)) AS manufacturer_matches
 FROM base b $attributeJoin
)
