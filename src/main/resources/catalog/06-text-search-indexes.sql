BEGIN;
DO $isolation$ BEGIN
 IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database() NOT IN ('kabum_test','kabum_catalog_perf') THEN
  RAISE EXCEPTION 'Isolated catalog target required';
 END IF;
 IF NOT EXISTS(SELECT 1 FROM pg_extension e JOIN pg_namespace n ON n.oid=e.extnamespace WHERE e.extname='pg_trgm' AND n.nspname='public') THEN
  RAISE EXCEPTION 'Optional indexes require explicitly reviewed pg_trgm in public';
 END IF;
END $isolation$;
CREATE INDEX product_text_name_idx ON public.product USING gin (catalog.search_normalize(name_product) public.gin_trgm_ops);
CREATE INDEX manufacturer_text_name_idx ON catalog.manufacturer USING gin (catalog.search_normalize(name) public.gin_trgm_ops);
COMMIT;
