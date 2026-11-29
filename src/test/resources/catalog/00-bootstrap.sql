\set ON_ERROR_STOP on
DO $isolation$ BEGIN IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN RAISE EXCEPTION 'Experimental catalog target required'; END IF; END $isolation$;
\ir ../postgresql/schema.sql
\ir legacy-snapshot.sql
BEGIN;
DO $isolation$ BEGIN IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN RAISE EXCEPTION 'Experimental catalog target required'; END IF; END $isolation$;
DO $$ DECLARE t text; BEGIN
 FOREACH t IN ARRAY ARRAY['product','images','brands','departments','section','subsection','categories','product_category'] LOOP
 EXECUTE format('INSERT INTO public.%I SELECT * FROM legacy.%I',t,t);
 END LOOP;
END $$;
COMMIT;
