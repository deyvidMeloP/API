BEGIN;
DO $isolation$ BEGIN IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN RAISE EXCEPTION 'Catalog prototype isolated target required'; END IF; END $isolation$;

CREATE SCHEMA legacy;
SET LOCAL search_path=legacy,pg_catalog;
CREATE TABLE product (
 id_product integer PRIMARY KEY,
 name_product varchar(255), price double precision, stock_quantity integer,
 discount double precision, maker varchar(255), delivery varchar(255), imageurl varchar(255),
 visits_product integer, sc_id integer, sbc_id integer
);
CREATE TABLE images (image_id integer PRIMARY KEY, product_id integer, image_url varchar(255));
CREATE TABLE brands (br_id integer PRIMARY KEY, br_name varchar(255), br_imageurl1 varchar(255), br_imageurl2 varchar(255));
CREATE TABLE departments (dt_id integer PRIMARY KEY, id_product integer, dt_name varchar(255), dt_category1 varchar(255), dt_category2 varchar(255), dt_category3 varchar(255));
CREATE TABLE section (sc_id integer PRIMARY KEY, sc_name varchar(255), sc_url varchar(255));
CREATE TABLE subsection (sbc_id integer PRIMARY KEY, sbc_name varchar(255), sc_id integer, parent_id integer);
CREATE TABLE categories (ct_id integer PRIMARY KEY, ct_name varchar(255), sc_id integer, sbc_id integer, parent_id integer);
CREATE TABLE product_category (pc_id integer PRIMARY KEY, id_product integer, ct_id integer);



INSERT INTO legacy.product(id_product,name_product,price,stock_quantity,discount,maker,delivery,imageurl,visits_product,sc_id,sbc_id) VALUES
(1,'Processador Aurora 100',199.99,12,10.5,'Aurora','Entrega fictícia','/assets/Images_Banner/banner_img.webp',3,10,101),
(7,'Placa Órion 50% + USB/C & Café',1234.56,0,5,'Órion','Entrega fictícia','/assets/Images_Banner/banner_img.webp',25,10,105),
(21,'Processador Órion 東京 😀',299.9,8,0,'Órion','Entrega fictícia','/assets/Images_Banner/banner_img.webp',1,10,101),
(35,'Notebook Aurora Pro',2999.95,4,12.5,'Aurora','Entrega fictícia','/assets/Images_Banner/banner_img.webp',8,42,420),
(50,'Notebook Órion Gamer',4599.99,2,20,'Órion','Entrega fictícia','/assets/Images_Banner/banner_img.webp',13,42,421),
(77,'Processador Aurora Plus',499.01,25,7.25,'Aurora','Entrega fictícia','/assets/Images_Banner/banner_img.webp',0,10,101),
(90,'Placa Aurora 100% Compatível',999.1,5,0,'Aurora','Entrega fictícia','/assets/Images_Banner/banner_img.webp',6,10,105),
(99,'Notebook Órion Básico',1899.45,0,2.5,'Órion','Entrega fictícia','/assets/Images_Banner/banner_img.webp',2,42,420),
(9001,'Fixture concorrência principal',0.01,1,0,'Fixture','Teste local','/assets/Images_Banner/banner_img.webp',517,10,101),
(9002,'Fixture concorrência paralela A',0.02,1,0,'Fixture','Teste local','/assets/Images_Banner/banner_img.webp',112,10,101),
(9003,'Fixture concorrência paralela B',0.03,1,0,'Fixture','Teste local','/assets/Images_Banner/banner_img.webp',123,10,101),
(9004,'Fixture contador legado nulo',0.04,1,0,'Fixture','Teste local','/assets/Images_Banner/banner_img.webp',20,10,101);
INSERT INTO legacy.images(image_id,product_id,image_url) VALUES
(101,1,'/assets/Images_Banner/banner_img.webp'),
(109,1,'/assets/Images_Banner/banner_img 2.webp'),
(301,7,'/assets/Images_Banner/banner_img 3.webp'),
(501,35,'/assets/Images_Banner/banner_img 4.webp'),
(901,50,'/assets/Images_Banner/banner_img 5.webp');
INSERT INTO legacy.brands(br_id,br_name,br_imageurl1,br_imageurl2) VALUES
(5,'Aurora','/assets/Images_Banner/banner_img.webp','/assets/Images_Banner/banner_img.webp'),
(18,'Órion','/assets/Images_Banner/banner_img.webp','/assets/Images_Banner/banner_img.webp');
INSERT INTO legacy.departments(dt_id,id_product,dt_name,dt_category1,dt_category2,dt_category3) VALUES
(100,1,'HARDWARE','Processadores',NULL,NULL),
(110,7,'HARDWARE','Placas de Vídeo',NULL,NULL),
(120,21,'HARDWARE','Processadores',NULL,NULL),
(130,35,'COMPUTADORES','Notebooks',NULL,NULL),
(140,50,'COMPUTADORES','Notebooks','Gamer',NULL),
(150,77,'HARDWARE','Processadores',NULL,NULL),
(160,90,'HARDWARE','Placas de Vídeo',NULL,NULL),
(170,99,'COMPUTADORES','Notebooks',NULL,NULL);
INSERT INTO legacy.section(sc_id,sc_name,sc_url) VALUES
(10,'HARDWARE','/assets/Images_Banner/banner_img.webp'),
(42,'COMPUTADORES','/assets/Images_Banner/banner_img.webp');
INSERT INTO legacy.subsection(sbc_id,sbc_name,sc_id,parent_id) VALUES
(101,'Processadores',10,0),
(105,'Placas de Vídeo',10,0),
(420,'Notebooks',42,0),
(421,'Gamer',42,420);
INSERT INTO legacy.categories(ct_id,ct_name,sc_id,sbc_id,parent_id) VALUES
(1000,'Marca',10,101,0),
(1010,'Aurora',10,101,1000),
(1050,'Órion',10,101,1000),
(2000,'Perfil',10,101,0),
(2010,'Essencial',10,101,2000),
(2090,'Alto desempenho',10,101,2000),
(3000,'Marca',10,105,0),
(3010,'Aurora',10,105,3000),
(3050,'Órion',10,105,3000),
(4000,'Marca',42,420,0),
(4010,'Aurora',42,420,4000),
(4050,'Órion',42,420,4000),
(5000,'Marca',42,421,0),
(5050,'Órion',42,421,5000);
INSERT INTO legacy.product_category(pc_id,id_product,ct_id) VALUES
(1,1,1010),
(5,1,2010),
(10,21,1050),
(20,21,2090),
(31,77,1010),
(32,77,2090),
(40,7,3050),
(42,90,3010),
(50,35,4010),
(51,99,4050),
(75,50,5050);
COMMIT;
