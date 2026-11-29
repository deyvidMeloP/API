BEGIN;
DO $isolation$ BEGIN IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN RAISE EXCEPTION 'Catalog prototype isolated target required'; END IF; END $isolation$;

CREATE FUNCTION catalog.related_products(p_product integer,p_limit integer DEFAULT 8)
 RETURNS TABLE(product_id integer) LANGUAGE plpgsql STABLE AS $$
BEGIN
 IF p_limit IS NULL OR p_limit NOT BETWEEN 1 AND 24 THEN RAISE EXCEPTION 'Invalid related limit' USING ERRCODE='22023'; END IF;
 RETURN QUERY SELECT p.id FROM catalog.product_category source_pc
 JOIN catalog.product_category target_pc ON target_pc.category_id=source_pc.category_id AND target_pc.is_primary
 JOIN catalog.product p ON p.id=target_pc.product_id
 JOIN catalog.category_path path ON path.id=target_pc.category_id AND path.visible
 WHERE source_pc.product_id=p_product AND source_pc.is_primary AND p.published AND p.id<>p_product
 AND EXISTS(SELECT 1 FROM catalog.product source WHERE source.id=p_product AND source.published)
 ORDER BY coalesce(p.visits,0) DESC,p.id LIMIT p_limit;
END $$;
REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA catalog FROM PUBLIC;
COMMIT;
