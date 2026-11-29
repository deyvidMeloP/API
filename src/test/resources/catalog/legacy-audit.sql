BEGIN;
DO $isolation$ BEGIN IF current_setting('cluster_name')<>'kabum_catalog_model_20261128' OR inet_server_addr()<>'127.0.0.1'::inet OR inet_server_port()<>5434 OR current_database()<>'kabum_test' THEN RAISE EXCEPTION 'Catalog prototype isolated target required'; END IF; END $isolation$;

CREATE TABLE migration.group_map(legacy_id integer PRIMARY KEY REFERENCES legacy.categories(ct_id),kind text NOT NULL CHECK(kind IN('manufacturer','attribute')),attribute_id integer REFERENCES catalog.attribute_definition(id),CHECK((kind='attribute')=(attribute_id IS NOT NULL)));
INSERT INTO migration.group_map VALUES(1000,'manufacturer',NULL),(2000,'attribute',10),(3000,'manufacturer',NULL),(4000,'manufacturer',NULL),(5000,'manufacturer',NULL);
CREATE TABLE migration.brand_option_map(legacy_id integer PRIMARY KEY REFERENCES legacy.categories(ct_id),manufacturer_id integer NOT NULL REFERENCES catalog.manufacturer(id));
INSERT INTO migration.brand_option_map VALUES(1010,5),(1050,18),(3010,5),(3050,18),(4010,5),(4050,18),(5050,18);
CREATE FUNCTION migration.audit_legacy() RETURNS TABLE(code text,source_table text,legacy_id integer,details jsonb) LANGUAGE sql STABLE AS $$
 WITH RECURSIVE paths AS (
 SELECT sbc_id,sc_id AS section_id,ARRAY[sbc_id] AS ids FROM legacy.subsection WHERE parent_id=0
 UNION ALL SELECT s.sbc_id,p.section_id,p.ids||s.sbc_id FROM paths p JOIN legacy.subsection s ON s.parent_id=p.sbc_id WHERE NOT s.sbc_id=ANY(p.ids)
 ), cycle_probe AS (
 SELECT sbc_id,parent_id,ARRAY[sbc_id] AS path,false AS cycle FROM legacy.subsection
 UNION ALL SELECT s.sbc_id,s.parent_id,c.path||s.sbc_id,s.sbc_id=ANY(c.path) FROM cycle_probe c JOIN legacy.subsection s ON s.sbc_id=c.parent_id WHERE NOT c.cycle
 )
 SELECT 'PRODUCT_SECTION_CONFLICT','product',p.id_product,jsonb_build_object('section',p.sc_id,'resolvedSection',s.section_id) FROM legacy.product p JOIN paths s ON s.sbc_id=p.sbc_id WHERE p.sc_id IS DISTINCT FROM s.section_id
 UNION ALL SELECT 'PRODUCT_PATH_INVALID','product',p.id_product,to_jsonb(p) FROM legacy.product p WHERE NOT EXISTS(SELECT 1 FROM paths s JOIN legacy.section sec ON sec.sc_id=s.section_id WHERE s.sbc_id=p.sbc_id)
 UNION ALL SELECT 'SUBSECTION_PARENT_MISSING','subsection',s.sbc_id,to_jsonb(s) FROM legacy.subsection s WHERE s.parent_id<>0 AND NOT EXISTS(SELECT 1 FROM legacy.subsection parent WHERE parent.sbc_id=s.parent_id)
 UNION ALL SELECT DISTINCT 'SUBSECTION_CYCLE','subsection',sbc_id,jsonb_build_object('action','quarantine; no invented root') FROM cycle_probe WHERE cycle
 UNION ALL SELECT 'DUPLICATE_FACET_LINK','product_category',min(pc_id),jsonb_build_object('productId',id_product,'categoryId',ct_id,'copies',count(*)) FROM legacy.product_category GROUP BY id_product,ct_id HAVING count(*)>1
 UNION ALL SELECT 'ORPHAN_FACET_LINK','product_category',pc.pc_id,to_jsonb(pc) FROM legacy.product_category pc WHERE NOT EXISTS(SELECT 1 FROM legacy.product p WHERE p.id_product=pc.id_product) OR NOT EXISTS(SELECT 1 FROM legacy.categories c WHERE c.ct_id=pc.ct_id)
 UNION ALL SELECT 'MANUFACTURER_FACET_CONFLICT','product',p.id_product,jsonb_build_object('maker',p.maker,'facetManufacturer',b.manufacturer_id) FROM legacy.product p JOIN legacy.product_category pc ON pc.id_product=p.id_product JOIN migration.brand_option_map b ON b.legacy_id=pc.ct_id LEFT JOIN migration.manufacturer_alias a ON a.legacy_text=p.maker WHERE a.manufacturer_id IS DISTINCT FROM b.manufacturer_id
 UNION ALL SELECT 'MANUFACTURER_UNMAPPED','product',p.id_product,jsonb_build_object('maker',p.maker) FROM legacy.product p WHERE NOT EXISTS(SELECT 1 FROM migration.manufacturer_alias a WHERE a.legacy_text=p.maker)
 UNION ALL SELECT 'DUPLICATE_SIBLING_NAME','subsection',min(sbc_id),jsonb_build_object('section',sc_id,'parent',parent_id,'name',sbc_name) FROM legacy.subsection GROUP BY sc_id,parent_id,sbc_name HAVING count(*)>1
 UNION ALL SELECT 'FACET_SCOPE_CONFLICT','product_category',pc.pc_id,jsonb_build_object('product',p.id_product,'facet',c.ct_id) FROM legacy.product_category pc JOIN legacy.product p ON p.id_product=pc.id_product JOIN legacy.categories c ON c.ct_id=pc.ct_id WHERE (c.sc_id<>0 AND c.sc_id<>p.sc_id) OR (c.sbc_id<>0 AND c.sbc_id<>p.sbc_id)
 UNION ALL SELECT 'INVALID_PRODUCT_SCALAR','product',p.id_product,to_jsonb(p) FROM legacy.product p WHERE p.name_product IS NULL OR btrim(p.name_product)='' OR p.price<0 OR p.price>='Infinity'::float8 OR p.stock_quantity<0 OR p.visits_product<0;
$$;
REVOKE ALL ON SCHEMA migration FROM PUBLIC;
REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA migration FROM PUBLIC;
COMMIT;
