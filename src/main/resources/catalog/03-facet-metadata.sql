BEGIN;
DO $isolation$ BEGIN IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN RAISE EXCEPTION 'Catalog prototype isolated target required'; END IF; END $isolation$;

CREATE FUNCTION catalog.available_facets(p_category integer,p_descendants boolean DEFAULT true)
 RETURNS TABLE(attribute_id integer,code text,name text,value_type text,unit_symbol text,display_order integer) LANGUAGE plpgsql STABLE AS $$
BEGIN
 IF p_descendants IS NULL OR NOT EXISTS(SELECT 1 FROM catalog.category_path WHERE id=p_category AND visible) THEN RAISE EXCEPTION 'Unknown or hidden category' USING ERRCODE='22023'; END IF;
 RETURN QUERY WITH bindings AS (
 SELECT scope.id,ca.attribute_id,ca.display_order,row_number() OVER(PARTITION BY scope.id,ca.attribute_id ORDER BY array_position(scope.path,ca.category_id) DESC) AS priority
 FROM catalog.category_path scope JOIN catalog.category_attribute ca ON ca.category_id=ANY(scope.path)
 WHERE scope.visible AND (scope.id=p_category OR p_descendants AND p_category=ANY(scope.path))
 ) SELECT d.id,d.code,d.name,d.value_type,u.symbol,min(b.display_order)
 FROM bindings b JOIN catalog.attribute_definition d ON d.id=b.attribute_id
 LEFT JOIN catalog.unit u ON u.id=d.unit_id WHERE b.priority=1 AND d.active AND d.filterable
 GROUP BY d.id,u.symbol ORDER BY min(b.display_order),d.id;
END $$;
COMMIT;
