BEGIN;
DO $isolation$ BEGIN
 IF (SELECT system_identifier::text FROM pg_control_system())<>'7713353416774040604' OR current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434
 OR current_database() NOT IN ('kabum_physical_20261216','kabum_physical_rollback_20261216','kabum_physical_perf_new_20261216')
 THEN RAISE EXCEPTION 'Identified physical-model clone required'; END IF;
 IF (SELECT relkind FROM pg_class WHERE oid='catalog.product'::regclass)<>'r' OR to_regclass('catalog.product_metadata') IS NOT NULL THEN RAISE EXCEPTION 'Canonical physical cut required before function migration'; END IF;
END $isolation$;
DROP FUNCTION catalog.enum_facet_counts(integer,integer,boolean,jsonb,jsonb,double precision,double precision,integer[],text) RESTRICT;
DROP FUNCTION catalog.product_page(integer,boolean,jsonb,jsonb,double precision,double precision,integer[],text,text,integer,integer) RESTRICT;
DROP FUNCTION catalog.matching_products(integer,boolean,jsonb,jsonb,double precision,double precision,integer[],text,integer) RESTRICT;
CREATE OR REPLACE FUNCTION catalog.matching_products(p_category integer DEFAULT NULL::integer, p_descendants boolean DEFAULT true, p_enums jsonb DEFAULT '{}'::jsonb, p_numbers jsonb DEFAULT '{}'::jsonb, p_min_price numeric DEFAULT NULL::numeric, p_max_price numeric DEFAULT NULL::numeric, p_manufacturers integer[] DEFAULT NULL::integer[], p_availability text DEFAULT NULL::text, p_ignore_attribute integer DEFAULT NULL::integer)
 RETURNS TABLE(product_id integer)
 LANGUAGE plpgsql
 STABLE
 SET search_path TO 'pg_catalog', 'catalog', 'pg_temp'
AS $function$
DECLARE k text; v jsonb; x jsonb; a integer;
BEGIN
 IF p_category IS NOT NULL AND NOT EXISTS(SELECT 1 FROM catalog.category_path WHERE id=p_category AND visible) THEN
 RAISE EXCEPTION 'Unknown or hidden category' USING ERRCODE='22023'; END IF;
 IF p_descendants IS NULL OR jsonb_typeof(p_enums) IS DISTINCT FROM 'object' OR jsonb_typeof(p_numbers) IS DISTINCT FROM 'object' THEN
 RAISE EXCEPTION 'Invalid filter structure' USING ERRCODE='22023'; END IF;
 IF (p_min_price IS NOT NULL AND NOT(p_min_price>=0 AND p_min_price<'Infinity'::numeric)) OR
 (p_max_price IS NOT NULL AND NOT(p_max_price>=0 AND p_max_price<'Infinity'::numeric)) OR p_min_price>p_max_price THEN
 RAISE EXCEPTION 'Invalid base-price interval' USING ERRCODE='22023'; END IF;
 IF p_availability IS NOT NULL AND p_availability NOT IN ('in-stock','out-of-stock','unknown') THEN
 RAISE EXCEPTION 'Invalid availability' USING ERRCODE='22023'; END IF;
 IF p_manufacturers IS NOT NULL AND (cardinality(p_manufacturers)=0 OR EXISTS(
 SELECT 1 FROM unnest(p_manufacturers) z WHERE z IS NULL OR NOT EXISTS(SELECT 1 FROM catalog.manufacturer m WHERE m.id=z))) THEN
 RAISE EXCEPTION 'Invalid manufacturers' USING ERRCODE='22023'; END IF;
 FOR k,v IN SELECT * FROM jsonb_each(p_enums) LOOP
 IF k !~ '^[1-9][0-9]{0,9}$' OR k::numeric>2147483647 THEN RAISE EXCEPTION 'Invalid attribute id' USING ERRCODE='22023'; END IF;
 a:=k::integer;
 IF NOT EXISTS(SELECT 1 FROM catalog.attribute_definition WHERE id=a AND value_type='enum' AND filterable AND active) OR jsonb_typeof(v) IS DISTINCT FROM 'array' THEN
 RAISE EXCEPTION 'Invalid enum facet' USING ERRCODE='22023'; END IF;
 IF jsonb_array_length(v)=0 THEN RAISE EXCEPTION 'Empty enum selection' USING ERRCODE='22023'; END IF;
 FOR x IN SELECT * FROM jsonb_array_elements(v) LOOP
 IF jsonb_typeof(x) IS DISTINCT FROM 'number' OR x::text !~ '^[1-9][0-9]{0,9}$' THEN RAISE EXCEPTION 'Invalid option id' USING ERRCODE='22023'; END IF;
 IF x::text::numeric>2147483647 OR NOT EXISTS(SELECT 1 FROM catalog.attribute_option WHERE attribute_id=a AND id=x::text::integer AND active) THEN
 RAISE EXCEPTION 'Unknown enum option' USING ERRCODE='22023'; END IF;
 END LOOP;
 END LOOP;
 FOR k,v IN SELECT * FROM jsonb_each(p_numbers) LOOP
 IF k !~ '^[1-9][0-9]{0,9}$' OR k::numeric>2147483647 THEN RAISE EXCEPTION 'Invalid attribute id' USING ERRCODE='22023'; END IF;
 a:=k::integer;
 IF NOT EXISTS(SELECT 1 FROM catalog.attribute_definition WHERE id=a AND value_type='number' AND filterable AND active) OR jsonb_typeof(v) IS DISTINCT FROM 'object' THEN
 RAISE EXCEPTION 'Invalid number facet' USING ERRCODE='22023'; END IF;
 IF NOT (v ? 'min' OR v ? 'max') OR EXISTS(SELECT 1 FROM jsonb_object_keys(v) key WHERE key NOT IN ('min','max')) THEN RAISE EXCEPTION 'Invalid range keys' USING ERRCODE='22023'; END IF;
 IF (v ? 'min' AND jsonb_typeof(v->'min') IS DISTINCT FROM 'number') OR (v ? 'max' AND jsonb_typeof(v->'max') IS DISTINCT FROM 'number') OR (v->>'min')::numeric>(v->>'max')::numeric THEN
 RAISE EXCEPTION 'Invalid numeric interval' USING ERRCODE='22023'; END IF;
 END LOOP;
 RETURN QUERY SELECT p.id FROM catalog.product p
 WHERE p.published AND EXISTS (
 SELECT 1 FROM catalog.product_category primary_pc JOIN catalog.category_path path ON path.id=primary_pc.category_id
 WHERE primary_pc.product_id=p.id AND primary_pc.is_primary AND path.visible
 ) AND (p_category IS NULL OR EXISTS (
 SELECT 1 FROM catalog.product_category pc JOIN catalog.category_path path ON path.id=pc.category_id
 WHERE pc.product_id=p.id AND path.visible AND (pc.category_id=p_category OR p_descendants AND p_category=ANY(path.path))
 )) AND (p_min_price IS NULL OR p.advertised_price>=p_min_price) AND (p_max_price IS NULL OR p.advertised_price<=p_max_price)
 AND (p_manufacturers IS NULL OR p.manufacturer_id=ANY(p_manufacturers))
 AND (p_availability IS NULL OR p_availability='in-stock' AND p.stock_quantity>0 OR p_availability='out-of-stock' AND p.stock_quantity=0 OR p_availability='unknown' AND p.stock_quantity IS NULL)
 AND NOT EXISTS (
 SELECT 1 FROM jsonb_each(p_enums) f WHERE f.key::integer IS DISTINCT FROM p_ignore_attribute AND NOT EXISTS (
 SELECT 1 FROM catalog.product_attribute_enum e WHERE e.product_id=p.id AND e.attribute_id=f.key::integer AND e.option_id IN(SELECT value::text::integer FROM jsonb_array_elements(f.value))
 )) AND NOT EXISTS (
 SELECT 1 FROM jsonb_each(p_numbers) f WHERE f.key::integer IS DISTINCT FROM p_ignore_attribute AND NOT EXISTS (
 SELECT 1 FROM catalog.product_attribute_number n WHERE n.product_id=p.id AND n.attribute_id=f.key::integer AND (NOT f.value ? 'min' OR n.value>=(f.value->>'min')::numeric) AND (NOT f.value ? 'max' OR n.value<=(f.value->>'max')::numeric)
 ));
END $function$
;
CREATE OR REPLACE FUNCTION catalog.product_page(p_category integer DEFAULT NULL::integer, p_descendants boolean DEFAULT true, p_enums jsonb DEFAULT '{}'::jsonb, p_numbers jsonb DEFAULT '{}'::jsonb, p_min_price numeric DEFAULT NULL::numeric, p_max_price numeric DEFAULT NULL::numeric, p_manufacturers integer[] DEFAULT NULL::integer[], p_availability text DEFAULT NULL::text, p_sort text DEFAULT 'id'::text, p_page integer DEFAULT 0, p_size integer DEFAULT 24)
 RETURNS TABLE(id integer, name text, base_price numeric, visits bigint)
 LANGUAGE plpgsql
 STABLE
AS $function$
BEGIN
 IF p_sort IS NULL OR p_sort NOT IN ('id','price_asc','price_desc','visits_desc') OR p_page IS NULL OR p_page<0 OR p_size IS NULL OR p_size NOT BETWEEN 1 AND 100 THEN RAISE EXCEPTION 'Invalid pagination or order' USING ERRCODE='22023'; END IF;
 RETURN QUERY SELECT p.id,p.name,p.base_price,p.visits FROM catalog.matching_products(p_category,p_descendants,p_enums,p_numbers,p_min_price,p_max_price,p_manufacturers,p_availability) m JOIN catalog.product p ON p.id=m.product_id
 ORDER BY CASE WHEN p_sort='price_asc' THEN p.advertised_price END ASC NULLS LAST,
 CASE WHEN p_sort='price_desc' THEN p.advertised_price END DESC NULLS LAST,
 CASE WHEN p_sort='visits_desc' THEN p.visits END DESC,p.id
 LIMIT p_size OFFSET p_page::bigint*p_size;
END $function$
;
CREATE OR REPLACE FUNCTION catalog.enum_facet_counts(p_attribute integer, p_category integer DEFAULT NULL::integer, p_descendants boolean DEFAULT true, p_enums jsonb DEFAULT '{}'::jsonb, p_numbers jsonb DEFAULT '{}'::jsonb, p_min_price numeric DEFAULT NULL::numeric, p_max_price numeric DEFAULT NULL::numeric, p_manufacturers integer[] DEFAULT NULL::integer[], p_availability text DEFAULT NULL::text)
 RETURNS TABLE(option_id integer, label text, product_count bigint)
 LANGUAGE plpgsql
 STABLE
AS $function$
BEGIN
 IF NOT EXISTS(SELECT 1 FROM catalog.attribute_definition WHERE id=p_attribute AND value_type='enum' AND filterable AND active) THEN RAISE EXCEPTION 'Invalid facet definition' USING ERRCODE='22023'; END IF;
 RETURN QUERY WITH candidates AS MATERIALIZED (SELECT product_id FROM catalog.matching_products(p_category,p_descendants,p_enums,p_numbers,p_min_price,p_max_price,p_manufacturers,p_availability,p_attribute))
 SELECT o.id,o.label,count(DISTINCT c.product_id) FROM catalog.attribute_option o
 LEFT JOIN catalog.product_attribute_enum e ON e.attribute_id=o.attribute_id AND e.option_id=o.id
 LEFT JOIN candidates c ON c.product_id=e.product_id
 WHERE o.attribute_id=p_attribute AND o.active GROUP BY o.id ORDER BY o.display_order,o.id;
END $function$
;
CREATE OR REPLACE FUNCTION catalog.related_products(p_product integer, p_limit integer DEFAULT 8)
 RETURNS TABLE(product_id integer)
 LANGUAGE plpgsql
 STABLE
AS $function$
BEGIN
 IF p_limit IS NULL OR p_limit NOT BETWEEN 1 AND 24 THEN RAISE EXCEPTION 'Invalid related limit' USING ERRCODE='22023'; END IF;
 RETURN QUERY SELECT p.id FROM catalog.product_category source_pc
 JOIN catalog.product_category target_pc ON target_pc.category_id=source_pc.category_id AND target_pc.is_primary
 JOIN catalog.product p ON p.id=target_pc.product_id
 JOIN catalog.category_path path ON path.id=target_pc.category_id AND path.visible
 WHERE source_pc.product_id=p_product AND source_pc.is_primary AND p.published AND p.id<>p_product
 AND EXISTS(SELECT 1 FROM catalog.product source WHERE source.id=p_product AND source.published)
 ORDER BY p.visits DESC,p.id LIMIT p_limit;
END $function$
;
ALTER FUNCTION catalog.related_products(integer,integer) SET search_path=pg_catalog,catalog,pg_temp;
REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA catalog FROM PUBLIC;
COMMIT;
