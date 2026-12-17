WITH base AS NOT MATERIALIZED (
 SELECT p.id,p.manufacturer_id,p.advertised_price,
 p.visits,$searchName AS search_name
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
