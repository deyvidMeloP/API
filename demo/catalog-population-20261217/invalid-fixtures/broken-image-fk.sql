BEGIN;
INSERT INTO catalog.product_image(id,product_id,url,display_order,is_primary,source) VALUES(900000,999999,'/invalid.webp',0,true,'PRIMARY');
ROLLBACK;
