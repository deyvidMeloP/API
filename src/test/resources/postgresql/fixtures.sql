BEGIN;
INSERT INTO section VALUES (10,'HARDWARE','/assets/Images_Banner/banner_img.webp'),(42,'COMPUTADORES','/assets/Images_Banner/banner_img.webp');
INSERT INTO subsection VALUES (101,'Processadores',10,0),(105,'Placas de Vídeo',10,0),(420,'Notebooks',42,0),(421,'Gamer',42,420);
INSERT INTO brands VALUES (5,'Aurora','/assets/Images_Banner/banner_img.webp','/assets/Images_Banner/banner_img.webp'),(18,'Órion','/assets/Images_Banner/banner_img.webp','/assets/Images_Banner/banner_img.webp');
INSERT INTO product VALUES
(1,'Processador Aurora 100',199.99,12,10.5,'Aurora','Entrega fictícia','/assets/Images_Banner/banner_img.webp',3,10,101),
(7,'Placa Órion 50% + USB/C & Café',1234.56,0,5.0,'Órion','Entrega fictícia','/assets/Images_Banner/banner_img.webp',25,10,105),
(21,'Processador Órion 東京 😀',299.90,8,0.0,'Órion','Entrega fictícia','/assets/Images_Banner/banner_img.webp',1,10,101),
(35,'Notebook Aurora Pro',2999.95,4,12.5,'Aurora','Entrega fictícia','/assets/Images_Banner/banner_img.webp',8,42,420),
(50,'Notebook Órion Gamer',4599.99,2,20.0,'Órion','Entrega fictícia','/assets/Images_Banner/banner_img.webp',13,42,421),
(77,'Processador Aurora Plus',499.01,25,7.25,'Aurora','Entrega fictícia','/assets/Images_Banner/banner_img.webp',0,10,101),
(90,'Placa Aurora 100% Compatível',999.10,5,0.0,'Aurora','Entrega fictícia','/assets/Images_Banner/banner_img.webp',6,10,105),
(99,'Notebook Órion Básico',1899.45,0,2.5,'Órion','Entrega fictícia','/assets/Images_Banner/banner_img.webp',2,42,420),
(9001,'Fixture concorrência principal',0.01,1,0,'Fixture','Teste local','/assets/Images_Banner/banner_img.webp',17,10,101),
(9002,'Fixture concorrência paralela A',0.02,1,0,'Fixture','Teste local','/assets/Images_Banner/banner_img.webp',11,10,101),
(9003,'Fixture concorrência paralela B',0.03,1,0,'Fixture','Teste local','/assets/Images_Banner/banner_img.webp',23,10,101),
(9004,'Fixture contador legado nulo',0.04,1,0,'Fixture','Teste local','/assets/Images_Banner/banner_img.webp',NULL,10,101);
INSERT INTO images VALUES (101,1,'/assets/Images_Banner/banner_img.webp'),(109,1,'/assets/Images_Banner/banner_img 2.webp'),(301,7,'/assets/Images_Banner/banner_img 3.webp'),(501,35,'/assets/Images_Banner/banner_img 4.webp'),(901,50,'/assets/Images_Banner/banner_img 5.webp');
INSERT INTO departments VALUES
(100,1,'HARDWARE','Processadores',NULL,NULL),(110,7,'HARDWARE','Placas de Vídeo',NULL,NULL),
(120,21,'HARDWARE','Processadores',NULL,NULL),(130,35,'COMPUTADORES','Notebooks',NULL,NULL),
(140,50,'COMPUTADORES','Notebooks','Gamer',NULL),(150,77,'HARDWARE','Processadores',NULL,NULL),
(160,90,'HARDWARE','Placas de Vídeo',NULL,NULL),(170,99,'COMPUTADORES','Notebooks',NULL,NULL);
INSERT INTO categories VALUES
(1050,'Órion',10,101,1000),(1010,'Aurora',10,101,1000),(1000,'Marca',10,101,0),
(2090,'Alto desempenho',10,101,2000),(2010,'Essencial',10,101,2000),(2000,'Perfil',10,101,0),
(3000,'Marca',10,105,0),(3010,'Aurora',10,105,3000),(3050,'Órion',10,105,3000),
(4000,'Marca',42,420,0),(4010,'Aurora',42,420,4000),(4050,'Órion',42,420,4000),
(5000,'Marca',42,421,0),(5050,'Órion',42,421,5000);
INSERT INTO product_category VALUES
(1,1,1010),(5,1,2010),(10,21,1050),(20,21,2090),(31,77,1010),(32,77,2090),
(40,7,3050),(42,90,3010),(50,35,4010),(51,99,4050),(75,50,5050);
COMMIT;
