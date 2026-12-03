BEGIN;
DO $isolation$ BEGIN
 IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database() NOT IN ('kabum_test','kabum_catalog_perf') OR current_setting('server_encoding')<>'UTF8' THEN
  RAISE EXCEPTION 'Isolated UTF8 catalog target required';
 END IF;
END $isolation$;
CREATE FUNCTION catalog.search_normalize(value text) RETURNS text LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
 SELECT btrim(regexp_replace(lower(regexp_replace(normalize(value,NFKD),U&'[\0300-\036f]','','g')),'[[:space:]]+',' ','g'))
$$;
REVOKE ALL ON FUNCTION catalog.search_normalize(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION catalog.search_normalize(text) TO kabum_test,catalog_lab_reader,catalog_lab_writer;
COMMIT;
