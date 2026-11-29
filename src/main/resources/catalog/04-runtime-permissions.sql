BEGIN;
DO $isolation$ BEGIN IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN RAISE EXCEPTION 'Experimental catalog target required'; END IF; END $isolation$;
GRANT USAGE ON SCHEMA catalog TO kabum_test;
GRANT SELECT ON ALL TABLES IN SCHEMA catalog TO kabum_test;
REVOKE ALL ON catalog.write_guard FROM kabum_test;
REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA catalog FROM PUBLIC,kabum_test;
GRANT EXECUTE ON FUNCTION catalog.related_products(integer,integer),catalog.available_facets(integer,boolean) TO kabum_test;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
COMMIT;
