, enum_counts AS MATERIALIZED (
 SELECT e.attribute_id,e.option_id,count(*) AS count
 FROM candidates c JOIN catalog.product_attribute_enum e ON e.product_id=c.id
 WHERE e.attribute_id=ANY(CAST(:facetIds AS integer[]))
 AND (cardinality(c.missing_attributes)=0 OR c.missing_attributes=ARRAY[e.attribute_id]) AND c.price_matches AND c.manufacturer_matches
 GROUP BY e.attribute_id,e.option_id
), number_counts AS MATERIALIZED (
 SELECT n.attribute_id,count(*) AS count,min(n.value) AS minimum,max(n.value) AS maximum
 FROM candidates c JOIN catalog.product_attribute_number n ON n.product_id=c.id
 WHERE n.attribute_id=ANY(CAST(:facetIds AS integer[]))
 AND (cardinality(c.missing_attributes)=0 OR c.missing_attributes=ARRAY[n.attribute_id]) AND c.price_matches AND c.manufacturer_matches
 GROUP BY n.attribute_id
), manufacturer_counts AS MATERIALIZED (
 SELECT manufacturer_id,count(*) AS count FROM candidates
 WHERE :includeFacets AND cardinality(missing_attributes)=0 AND price_matches GROUP BY manufacturer_id
)
, facet_rows AS (
SELECT 'enum' AS kind,o.attribute_id,o.id AS option_id,o.label,coalesce(ec.count,0) AS count,
 NULL::numeric AS minimum,NULL::numeric AS maximum,o.display_order AS option_order
 FROM catalog.attribute_option o JOIN catalog.attribute_definition d ON d.id=o.attribute_id
 LEFT JOIN enum_counts ec ON ec.attribute_id=o.attribute_id AND ec.option_id=o.id
 WHERE o.active AND d.active AND d.filterable AND o.attribute_id=ANY(CAST(:facetIds AS integer[]))
UNION ALL
 SELECT 'number',d.id,0,NULL,coalesce(nc.count,0),nc.minimum,nc.maximum,0
 FROM catalog.attribute_definition d LEFT JOIN number_counts nc ON nc.attribute_id=d.id
 WHERE d.value_type='number' AND d.active AND d.filterable AND d.id=ANY(CAST(:facetIds AS integer[]))
UNION ALL
 SELECT 'manufacturer',0,m.id,m.name,coalesce(mc.count,0),NULL,NULL,0
 FROM catalog.manufacturer m LEFT JOIN manufacturer_counts mc ON mc.manufacturer_id=m.id WHERE :includeFacets
UNION ALL SELECT 'summary',0,0,NULL,count(*),NULL,NULL,0 FROM candidates WHERE cardinality(missing_attributes)=0 AND price_matches AND manufacturer_matches
UNION ALL SELECT 'price',0,0,NULL,0,min(advertised_price),max(advertised_price),0 FROM candidates WHERE cardinality(missing_attributes)=0 AND manufacturer_matches
)
SELECT kind,attribute_id,option_id,label,count,minimum,maximum FROM facet_rows
ORDER BY attribute_id,option_order,option_id,kind
