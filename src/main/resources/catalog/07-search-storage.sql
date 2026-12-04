BEGIN;
SET LOCAL lock_timeout='5s';
DO $isolation$ BEGIN
 IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database() NOT IN ('kabum_test','kabum_catalog_perf','kabum_search_opt_20261203') THEN
  RAISE EXCEPTION 'Isolated catalog optimization target required';
 END IF;
END $isolation$;
ALTER TABLE public.product ADD COLUMN search_name text GENERATED ALWAYS AS (catalog.search_normalize(name_product)) STORED;
ALTER TABLE catalog.manufacturer ADD COLUMN search_name text GENERATED ALWAYS AS (catalog.search_normalize(name)) STORED;
CREATE INDEX product_search_prefix_idx ON public.product (search_name text_pattern_ops,id_product);
CREATE INDEX manufacturer_search_prefix_idx ON catalog.manufacturer (search_name text_pattern_ops,id);
ANALYZE public.product;
ANALYZE catalog.manufacturer;
COMMIT;
