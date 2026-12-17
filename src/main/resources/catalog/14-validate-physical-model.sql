DO $isolation$ BEGIN
 IF (SELECT system_identifier::text FROM pg_control_system())<>'7713353416774040604' OR current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434
 OR current_database() NOT IN ('kabum_physical_20261216','kabum_physical_rollback_20261216','kabum_physical_perf_new_20261216')
 THEN RAISE EXCEPTION 'Identified physical-model clone required'; END IF;
END $isolation$;
DO $validation$ BEGIN
 IF (SELECT relkind FROM pg_class WHERE oid='catalog.product'::regclass)<>'r' OR (SELECT relkind FROM pg_class WHERE oid='catalog.product_image'::regclass)<>'r'
 OR to_regclass('catalog.product_metadata') IS NOT NULL OR (SELECT relkind FROM pg_class WHERE oid='public.product'::regclass)<>'v'
 OR (SELECT relkind FROM pg_class WHERE oid='public.images'::regclass)<>'v' THEN RAISE EXCEPTION 'Unexpected physical source of truth'; END IF;
 IF EXISTS(SELECT 1 FROM catalog.product p WHERE p.advertised_price IS DISTINCT FROM round(p.base_price*(1-coalesce(p.discount_percent,0)/100),2)
 OR p.search_name IS DISTINCT FROM catalog.search_normalize(p.name)) THEN RAISE EXCEPTION 'Derived value mismatch'; END IF;
 IF EXISTS(SELECT 1 FROM catalog.product p WHERE p.published AND (SELECT count(*) FROM catalog.product_category pc WHERE pc.product_id=p.id AND pc.is_primary)<>1)
 THEN RAISE EXCEPTION 'Published classification mismatch'; END IF;
 IF has_table_privilege('kabum_test','catalog.product','UPDATE') OR has_table_privilege('kabum_test','catalog.product','INSERT')
 OR has_table_privilege('kabum_test','catalog.product_image','UPDATE') OR has_schema_privilege('kabum_test','catalog','CREATE')
 THEN RAISE EXCEPTION 'Runtime commercial write privilege'; END IF;
 IF EXISTS(SELECT 1 FROM pg_extension WHERE extname IN('pg_trgm','unaccent')) THEN RAISE EXCEPTION 'Unreviewed optional extension'; END IF;
END $validation$;
SELECT 'products' AS entity,count(*) AS records FROM catalog.product
UNION ALL SELECT 'images',count(*) FROM catalog.product_image
UNION ALL SELECT 'classifications',count(*) FROM catalog.product_category
UNION ALL SELECT 'editorial links',count(*) FROM catalog.editorial_collection_product;
