BEGIN;
DO $$ BEGIN IF current_database()<>'kabum_catalog_perf' OR current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_port()<>5434 THEN RAISE EXCEPTION 'Wrong performance database'; END IF; END $$;
DO $ BEGIN IF (SELECT count(*) FROM public.product)<>12 THEN RAISE EXCEPTION 'Expected a fresh experimental 12-product clone'; END IF; END $;
INSERT INTO public.product(id_product,name_product,price,stock_quantity,discount,maker,visits_product,sc_id,sbc_id) SELECT 1000000+n,'Synthetic '||n,((n%10000)+1)::double precision/100,CASE WHEN n%10=0 THEN 0 ELSE 5 END,0,'Synthetic',n%1000,0,0 FROM generate_series(1,100000) n;
INSERT INTO catalog.product_metadata SELECT 1000000+n,CASE WHEN n%3=0 THEN 5 ELSE 18 END,false FROM generate_series(1,100000)n;
INSERT INTO catalog.product_category SELECT 1000000+n,(ARRAY[110,130,120,211])[n%4+1],true FROM generate_series(1,100000)n;
INSERT INTO catalog.product_attribute_enum SELECT p.id_product,10,CASE WHEN p.id_product%3=0 THEN 102 ELSE 101 END FROM public.product p WHERE p.id_product>1000000 AND (p.id_product-1000000)%4=0;
INSERT INTO catalog.product_attribute_enum SELECT p.id_product,20,CASE WHEN (p.id_product-1000000)%8=0 THEN 201 ELSE 202 END FROM public.product p WHERE p.id_product>1000000 AND (p.id_product-1000000)%4=0;
INSERT INTO catalog.product_attribute_enum SELECT p.id_product,70,CASE WHEN (p.id_product-1000000)%8=1 THEN 701 ELSE 702 END FROM public.product p WHERE p.id_product>1000000 AND (p.id_product-1000000)%4=1;
INSERT INTO catalog.product_attribute_number SELECT p.id_product,30,CASE WHEN p.id_product%3=0 THEN 16 WHEN p.id_product%3=1 THEN 8 ELSE 4 END FROM public.product p WHERE p.id_product>1000000 AND (p.id_product-1000000)%4=0;
INSERT INTO catalog.product_attribute_number SELECT p.id_product,60,CASE WHEN (p.id_product-1000000)%8=1 THEN 16 ELSE 32 END FROM public.product p WHERE p.id_product>1000000 AND (p.id_product-1000000)%4=1;
UPDATE catalog.product_metadata SET published=true WHERE id>1000000;
INSERT INTO catalog.category(id,name,slug,parent_id)
 SELECT 10000+n,'Deep '||n,'perf-deep-'||n,CASE WHEN n=0 THEN 114 ELSE 9999+n END FROM generate_series(0,54)n;
INSERT INTO catalog.product_category VALUES(1000004,10054,false);
SELECT setval(pg_get_serial_sequence('catalog.category','id'),(SELECT max(id) FROM catalog.category));
COMMIT;
ANALYZE;
