BEGIN;
SET LOCAL lock_timeout='5s';
DO $isolation$ BEGIN
 IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database() NOT IN ('kabum_test','kabum_catalog_perf','kabum_search_opt_20261203') THEN
  RAISE EXCEPTION 'Isolated catalog optimization target required';
 END IF;
END $isolation$;
DROP INDEX public.product_search_prefix_idx;
DROP INDEX catalog.manufacturer_search_prefix_idx;
ALTER TABLE public.product DROP COLUMN search_name RESTRICT;
ALTER TABLE catalog.manufacturer DROP COLUMN search_name RESTRICT;
COMMIT;
