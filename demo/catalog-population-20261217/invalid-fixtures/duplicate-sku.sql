BEGIN;
INSERT INTO catalog.product(id,name,sku,slug,published) VALUES(900000,'Duplicado','KCAT-50001','invalid-test-duplicate',false);
ROLLBACK;
