BEGIN;
DO $isolation$ BEGIN
 IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN
  RAISE EXCEPTION 'Isolated editorial fixture target required';
 END IF;
END $isolation$;
INSERT INTO catalog.editorial_collection(key,title,active) VALUES
 ('segue-a-call','#SEGUE A CALL',true),('destaque-ninja','DESTAQUE NINJA',true);
INSERT INTO catalog.editorial_collection_product(collection_key,product_id,display_order) VALUES
 ('segue-a-call',1,0),('segue-a-call',7,1),('segue-a-call',21,2),('segue-a-call',35,3),
 ('segue-a-call',50,4),('segue-a-call',77,5),('segue-a-call',90,6),('segue-a-call',99,7),
 ('destaque-ninja',77,0),('destaque-ninja',21,1),('destaque-ninja',1,2),('destaque-ninja',90,3),
 ('destaque-ninja',50,4),('destaque-ninja',35,5),('destaque-ninja',99,6),('destaque-ninja',7,7);
COMMIT;
