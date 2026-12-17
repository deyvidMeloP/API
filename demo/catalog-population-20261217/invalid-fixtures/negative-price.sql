BEGIN;
UPDATE catalog.product SET base_price=-1 WHERE id=50001;
ROLLBACK;
