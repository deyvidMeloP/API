BEGIN;
DO $isolation$ BEGIN IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN RAISE EXCEPTION 'Catalog prototype isolated target required'; END IF; END $isolation$;

INSERT INTO catalog.category(id,name,slug,parent_id,display_order,active) VALUES
(100,'Hardware','hardware',NULL,0,true),(200,'Computadores','computadores',NULL,1,true),
(110,'Processadores','processadores',100,0,true),(120,'Placas de vídeo','placas-de-video',100,1,true),(130,'Memórias RAM','memorias-ram',100,2,true),
(210,'Notebooks','notebooks',200,0,true),(211,'Gamer','notebooks-gamer',210,0,true),(212,'Corporativo','notebooks-corporativo',210,1,true),
(250,'Desktops','desktops',200,1,true),(251,'Gamer','desktops-gamer',250,0,true),
(300,'Inativa','inativa',NULL,9,false),(310,'Filha ativa de pai inativo','filha-inativa',300,0,true),
(111,'Desktop','processadores-desktop',110,0,true),(112,'Linha A','linha-a',111,0,true),(113,'Série A1','serie-a1',112,0,true),(114,'Variante A1.1','variante-a11',113,0,true);
CREATE SCHEMA migration;
CREATE TABLE migration.category_map(source_table text NOT NULL CHECK(source_table IN('section','subsection')),legacy_id integer NOT NULL,new_id integer NOT NULL REFERENCES catalog.category(id),PRIMARY KEY(source_table,legacy_id));
INSERT INTO migration.category_map VALUES('section',10,100),('section',42,200),('subsection',101,110),('subsection',105,120),('subsection',420,210),('subsection',421,211);
UPDATE catalog.category c SET image_url=s.sc_url FROM legacy.section s JOIN migration.category_map m ON m.source_table='section' AND m.legacy_id=s.sc_id WHERE c.id=m.new_id;
CREATE TABLE migration.manufacturer_alias(legacy_text text PRIMARY KEY,manufacturer_id integer NOT NULL REFERENCES catalog.manufacturer(id));
INSERT INTO catalog.manufacturer(id,name,slug,logo_url,secondary_logo_url) SELECT br_id,br_name,CASE br_id WHEN 5 THEN 'aurora' WHEN 18 THEN 'orion' END,br_imageurl1,br_imageurl2 FROM legacy.brands;
INSERT INTO migration.manufacturer_alias VALUES('Aurora',5),('Órion',18);
CREATE TABLE migration.issue(id integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,source_table text NOT NULL,legacy_id integer NOT NULL,code text NOT NULL,details jsonb NOT NULL,resolved boolean NOT NULL DEFAULT false);
INSERT INTO catalog.product_metadata(id,manufacturer_id) SELECT p.id_product,a.manufacturer_id FROM public.product p LEFT JOIN migration.manufacturer_alias a ON a.legacy_text=p.maker;
INSERT INTO migration.issue(source_table,legacy_id,code,details) SELECT 'product',p.id_product,'MANUFACTURER_UNMAPPED',jsonb_build_object('maker',p.maker,'action','retained as null; source preserved') FROM legacy.product p WHERE NOT EXISTS(SELECT 1 FROM migration.manufacturer_alias a WHERE a.legacy_text=p.maker);
INSERT INTO catalog.product_category SELECT p.id_product,m.new_id,true FROM legacy.product p JOIN migration.category_map m ON m.source_table='subsection' AND m.legacy_id=p.sbc_id;
INSERT INTO catalog.unit(id,code,symbol,quantity) VALUES(1,'gigahertz','GHz','frequency'),(2,'watt','W','power'),(3,'gigabyte','GB','capacity'),(4,'megatransfer-second','MT/s','transfer-rate');
INSERT INTO catalog.attribute_definition(id,code,name,value_type,unit_id,multivalued,numeric_scale,minimum_value,maximum_value,filterable) VALUES
(10,'profile','Perfil','enum',NULL,true,NULL,NULL,NULL,true),
(20,'socket','Socket','enum',NULL,false,NULL,NULL,NULL,true),
(30,'cores','Número de núcleos','number',NULL,false,0,1,1024,true),
(40,'frequency','Frequência','number',1,false,3,0,NULL,true),
(50,'power','Consumo energético','number',2,false,2,0,NULL,true),
(60,'capacity','Capacidade','number',3,false,0,1,NULL,true),
(70,'ddr','Tecnologia DDR','enum',NULL,false,NULL,NULL,NULL,true),
(80,'memory_rate','Taxa de transferência','number',4,false,0,0,NULL,true),
(90,'notes','Notas técnicas','text',NULL,false,NULL,NULL,NULL,false);
INSERT INTO catalog.attribute_option(id,attribute_id,code,label,display_order) VALUES
(101,10,'essential','Essencial',0),(102,10,'performance','Alto desempenho',1),(103,10,'empty','Sem produtos',2),
(201,20,'am5','AM5',0),(202,20,'lga1700','LGA 1700',1),(203,20,'am4','AM4',2),
(701,70,'ddr4','DDR4',0),(702,70,'ddr5','DDR5',1);
INSERT INTO catalog.category_attribute(category_id,attribute_id,display_order) VALUES(110,10,0),(110,20,1),(110,30,2),(110,40,3),(110,50,4),(100,90,5),(130,60,0),(130,70,1),(130,80,2);
CREATE TABLE migration.option_map(legacy_id integer PRIMARY KEY,attribute_id integer NOT NULL,option_id integer NOT NULL,FOREIGN KEY(attribute_id,option_id) REFERENCES catalog.attribute_option(attribute_id,id));
INSERT INTO migration.option_map VALUES(2010,10,101),(2090,10,102);
INSERT INTO catalog.product_attribute_enum(product_id,attribute_id,option_id) SELECT DISTINCT pc.id_product,m.attribute_id,m.option_id FROM legacy.product_category pc JOIN migration.option_map m ON m.legacy_id=pc.ct_id;
INSERT INTO catalog.product_attribute_enum VALUES(1,20,201),(21,20,202),(77,20,201);
INSERT INTO catalog.product_attribute_number VALUES(1,30,6),(21,30,8),(77,30,12),(1,40,3.7),(21,40,4.125),(77,40,4.5),(1,50,65),(21,50,125),(77,50,105);
INSERT INTO catalog.product_attribute_text VALUES(1,90,'Valor experimental declarado; não inferido do nome');
UPDATE catalog.product_metadata SET published=true;
SELECT setval(pg_get_serial_sequence('catalog.category','id'),(SELECT max(id) FROM catalog.category));
SELECT setval(pg_get_serial_sequence('catalog.manufacturer','id'),(SELECT max(id) FROM catalog.manufacturer));
SELECT setval(pg_get_serial_sequence('catalog.attribute_definition','id'),(SELECT max(id) FROM catalog.attribute_definition));
SELECT setval(pg_get_serial_sequence('catalog.attribute_option','id'),(SELECT max(id) FROM catalog.attribute_option));
COMMIT;
