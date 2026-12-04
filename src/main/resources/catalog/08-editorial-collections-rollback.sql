BEGIN;
SET LOCAL lock_timeout='5s';
DO $isolation$ BEGIN
 IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN
  RAISE EXCEPTION 'Isolated editorial catalog target required';
 END IF;
END $isolation$;
DROP TABLE catalog.editorial_collection_product RESTRICT;
DROP TABLE catalog.editorial_collection RESTRICT;
COMMIT;
