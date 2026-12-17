DO $maintenance$ BEGIN
 IF (SELECT system_identifier::text FROM pg_control_system())<>'7713353416774040604' OR current_setting('cluster_name')<>'kabum_catalog_model_20261128'
 OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_user<>'catalog_lab_owner'
 OR current_database() NOT IN('kabum_physical_20261216','kabum_physical_rollback_20261216','kabum_physical_perf_new_20261216')
 THEN RAISE EXCEPTION 'Identified owner clone required'; END IF;
 IF (SELECT relkind FROM pg_class WHERE oid='catalog.product'::regclass)<>'r' THEN RAISE EXCEPTION 'Canonical physical table required'; END IF;
END $maintenance$;
VACUUM (ANALYZE) catalog.product;
VACUUM (ANALYZE) catalog.product_image;
