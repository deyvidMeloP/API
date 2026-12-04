BEGIN;
SET LOCAL lock_timeout='5s';
DO $isolation$ BEGIN
 IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN
  RAISE EXCEPTION 'Isolated product detail target required';
 END IF;
END $isolation$;
ALTER TABLE catalog.product_metadata ADD COLUMN description text
 CHECK (description IS NULL OR (length(btrim(description)) BETWEEN 1 AND 20000));
COMMIT;
