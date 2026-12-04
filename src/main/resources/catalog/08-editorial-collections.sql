BEGIN;
SET LOCAL lock_timeout='5s';
DO $isolation$ BEGIN
 IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN
  RAISE EXCEPTION 'Isolated editorial catalog target required';
 END IF;
END $isolation$;
CREATE TABLE catalog.editorial_collection (
 key varchar(64) PRIMARY KEY CHECK (key ~ '^[a-z][a-z0-9-]{0,63}$' AND key<>'most-visited'),
 title varchar(100) NOT NULL CHECK (length(btrim(title))>0),
 active boolean NOT NULL DEFAULT false
);
CREATE TABLE catalog.editorial_collection_product (
 collection_key varchar(64) NOT NULL REFERENCES catalog.editorial_collection(key),
 product_id integer NOT NULL REFERENCES public.product(id_product),
 display_order integer NOT NULL CHECK (display_order>=0),
 PRIMARY KEY(collection_key,product_id),
 UNIQUE(collection_key,display_order)
);
REVOKE ALL ON catalog.editorial_collection,catalog.editorial_collection_product FROM PUBLIC;
GRANT SELECT ON catalog.editorial_collection,catalog.editorial_collection_product TO kabum_test;
COMMIT;
