DO $isolation$ BEGIN
 IF (SELECT system_identifier::text FROM pg_control_system())<>'7713353416774040604' OR current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434
 OR current_database() NOT IN ('kabum_physical_20261216','kabum_physical_rollback_20261216','kabum_physical_perf_new_20261216')
 THEN RAISE EXCEPTION 'Identified physical-model clone required'; END IF;
END $isolation$;
DO $preflight$ BEGIN
 IF to_regclass('catalog.product') IS NULL OR (SELECT relkind FROM pg_class WHERE oid='catalog.product'::regclass)<>'v'
 OR to_regclass('catalog.product_metadata') IS NULL OR to_regnamespace('compatibility') IS NOT NULL
 THEN RAISE EXCEPTION 'Expected 05/07/08/09 source model required'; END IF;
 IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema='catalog' AND table_name='product_metadata' AND column_name='description')
 OR to_regclass('catalog.editorial_collection_product') IS NULL THEN RAISE EXCEPTION 'Missing reviewed expansions'; END IF;
 IF EXISTS(SELECT 1 FROM public.product p LEFT JOIN catalog.product_metadata m ON m.id=p.id_product WHERE m.id IS NULL)
 OR EXISTS(SELECT 1 FROM catalog.product_metadata m LEFT JOIN public.product p ON p.id_product=m.id WHERE p.id_product IS NULL)
 THEN RAISE EXCEPTION 'Product metadata identity mismatch'; END IF;
 IF EXISTS(SELECT 1 FROM public.product WHERE id_product<=0 OR price::text IN('NaN','Infinity','-Infinity') OR price<0 OR price>=1000000000000
 OR price::numeric<>round(price::numeric,6) OR discount::text IN('NaN','Infinity','-Infinity') OR discount NOT BETWEEN 0 AND 100
 OR discount::numeric<>round(discount::numeric,6) OR (CASE WHEN price>=0 AND price<'Infinity'::float8 AND coalesce(discount,0) BETWEEN 0 AND 100 THEN round(price::numeric*(1-coalesce(discount,0)::numeric/100),2)>=1000000000000 ELSE false END) OR stock_quantity<0 OR visits_product<0)
 THEN RAISE EXCEPTION 'Incompatible money, stock or visits; inspect preflight diagnostics without coercion' USING ERRCODE='22003'; END IF;
 IF EXISTS(SELECT 1 FROM public.images WHERE image_id<=0) THEN RAISE EXCEPTION 'Nonpositive source image identity' USING ERRCODE='22003'; END IF;
 IF (SELECT coalesce(max(image_id),0)::bigint FROM public.images)+(SELECT count(*) FROM public.product WHERE length(btrim(imageurl))>0)>2147483646
 THEN RAISE EXCEPTION 'Image identifier capacity exhausted' USING ERRCODE='22003'; END IF;
 IF EXISTS(SELECT 1 FROM pg_constraint k WHERE k.confrelid='public.product'::regclass AND NOT
 ((k.conrelid::regclass::text IN ('catalog.product_metadata','catalog.product_category','catalog.product_attribute_enum','catalog.product_attribute_number','catalog.product_attribute_text','catalog.editorial_collection_product','images','public.images'))))
 THEN RAISE EXCEPTION 'Unreviewed product foreign key dependency'; END IF;
END $preflight$;
SELECT id_product,price::text AS original_price,price::numeric AS decimal_price,discount::text AS original_discount,
 discount::numeric AS decimal_discount,scale(price::numeric) AS price_scale,scale(discount::numeric) AS discount_scale
 FROM public.product ORDER BY id_product;
