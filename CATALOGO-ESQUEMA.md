# Dicionário físico canônico do catálogo

Extraído do clone próprio kabum_physical_20261216, PostgreSQL 5434, após a série 10–14. Não descreve o Neon. Ver MODELO-FISICO.md para decisões, migração e recuperação. `catalog` contém a fonte canônica; `compatibility` é temporário; objetos públicos são views de leitura. `legacy`/`migration` conservam staging e rastreabilidade, discriminados integralmente no inventário externo.

## catalog.attribute_definition

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id | integer | NO | identity BY DEFAULT |
| code | text | NO | — |
| name | text | NO | — |
| value_type | text | NO | — |
| unit_id | integer | YES | — |
| multivalued | boolean | NO | false |
| numeric_scale | integer | YES | — |
| minimum_value | numeric | YES | — |
| maximum_value | numeric | YES | — |
| filterable | boolean | NO | true |
| active | boolean | NO | true |

- attribute_definition_check: CHECK (((NOT multivalued) OR (value_type = 'enum'::text)))

- attribute_definition_check1: CHECK ((((value_type = 'number'::text) AND ((numeric_scale >= 0) AND (numeric_scale <= 6)) AND (numeric_scale IS NOT NULL)) OR ((value_type <> 'number'::text) AND (numeric_scale IS NULL) AND (minimum_value IS NULL) AND (maximum_value IS NULL))))

- attribute_definition_check2: CHECK ((minimum_value <= maximum_value))

- attribute_definition_check3: CHECK (((minimum_value <> 'NaN'::numeric) AND (maximum_value <> 'NaN'::numeric)))

- attribute_definition_check4: CHECK ((((minimum_value IS NULL) OR ((abs(minimum_value) < ('1000000000000'::bigint)::numeric) AND (scale(minimum_value) <= 6))) AND ((maximum_value IS NULL) OR ((abs(maximum_value) < ('1000000000000'::bigint)::numeric) AND (scale(maximum_value) <= 6)))))

- attribute_definition_check5: CHECK (((value_type = 'number'::text) OR (unit_id IS NULL)))

- attribute_definition_check6: CHECK (((value_type <> 'text'::text) OR (NOT filterable)))

- attribute_definition_code_check: CHECK ((code ~ '^[a-z][a-z0-9_]*$'::text))

- attribute_definition_code_key: UNIQUE (code)

- attribute_definition_id_check: CHECK ((id > 0))

- attribute_definition_name_check: CHECK ((length(btrim(name)) > 0))

- attribute_definition_pkey: PRIMARY KEY (id)

- attribute_definition_unit_id_fkey: FOREIGN KEY (unit_id) REFERENCES catalog.unit(id) ON DELETE RESTRICT

- attribute_definition_value_type_check: CHECK ((value_type = ANY (ARRAY['enum'::text, 'number'::text, 'text'::text])))

## catalog.attribute_option

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id | integer | NO | identity BY DEFAULT |
| attribute_id | integer | NO | — |
| code | text | NO | — |
| label | text | NO | — |
| display_order | integer | NO | 0 |
| active | boolean | NO | true |

- attribute_option_attribute_id_code_key: UNIQUE (attribute_id, code)

- attribute_option_attribute_id_fkey: FOREIGN KEY (attribute_id) REFERENCES catalog.attribute_definition(id) ON DELETE RESTRICT

- attribute_option_attribute_id_id_key: UNIQUE (attribute_id, id)

- attribute_option_display_order_check: CHECK ((display_order >= 0))

- attribute_option_id_check: CHECK ((id > 0))

- attribute_option_label_check: CHECK ((length(btrim(label)) > 0))

- attribute_option_pkey: PRIMARY KEY (id)

## catalog.category

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id | integer | NO | identity BY DEFAULT |
| name | text | NO | — |
| slug | text | NO | — |
| parent_id | integer | YES | — |
| display_order | integer | NO | 0 |
| image_url | text | YES | — |
| active | boolean | NO | true |

- category_check: CHECK ((parent_id IS DISTINCT FROM id))

- category_display_order_check: CHECK ((display_order >= 0))

- category_id_check: CHECK ((id > 0))

- category_name_check: CHECK (((length(btrim(name)) >= 1) AND (length(btrim(name)) <= 200)))

- category_parent_id_fkey: FOREIGN KEY (parent_id) REFERENCES catalog.category(id) ON DELETE RESTRICT

- category_pkey: PRIMARY KEY (id)

- category_slug_check: CHECK ((slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'::text))

- category_slug_key: UNIQUE (slug)

## catalog.category_attribute

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| category_id | integer | NO | — |
| attribute_id | integer | NO | — |
| display_order | integer | NO | 0 |

- category_attribute_attribute_id_fkey: FOREIGN KEY (attribute_id) REFERENCES catalog.attribute_definition(id) ON DELETE RESTRICT

- category_attribute_category_id_fkey: FOREIGN KEY (category_id) REFERENCES catalog.category(id) ON DELETE CASCADE

- category_attribute_display_order_check: CHECK ((display_order >= 0))

- category_attribute_pkey: PRIMARY KEY (category_id, attribute_id)

## catalog.category_path

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id | integer | YES | — |
| parent_id | integer | YES | — |
| path | ARRAY | YES | — |
| visible | boolean | YES | — |
| depth | integer | YES | — |

## catalog.editorial_collection

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| key | character varying | NO | — |
| title | character varying | NO | — |
| active | boolean | NO | false |

- editorial_collection_key_check: CHECK ((((key)::text ~ '^[a-z][a-z0-9-]{0,63}$'::text) AND ((key)::text <> 'most-visited'::text)))

- editorial_collection_pkey: PRIMARY KEY (key)

- editorial_collection_title_check: CHECK ((length(btrim((title)::text)) > 0))

## catalog.editorial_collection_product

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| collection_key | character varying | NO | — |
| product_id | integer | NO | — |
| display_order | integer | NO | — |

- editorial_collection_product_collection_key_display_order_key: UNIQUE (collection_key, display_order)

- editorial_collection_product_collection_key_fkey: FOREIGN KEY (collection_key) REFERENCES catalog.editorial_collection(key)

- editorial_collection_product_display_order_check: CHECK ((display_order >= 0))

- editorial_collection_product_pkey: PRIMARY KEY (collection_key, product_id)

- editorial_collection_product_product_id_fkey: FOREIGN KEY (product_id) REFERENCES catalog.product(id)

## catalog.manufacturer

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id | integer | NO | identity BY DEFAULT |
| name | text | NO | — |
| slug | text | NO | — |
| logo_url | text | YES | — |
| secondary_logo_url | text | YES | — |
| search_name | text | YES | gerado: catalog.search_normalize(name) |

- manufacturer_id_check: CHECK ((id > 0))

- manufacturer_name_check: CHECK (((length(btrim(name)) >= 1) AND (length(btrim(name)) <= 200)))

- manufacturer_pkey: PRIMARY KEY (id)

- manufacturer_slug_check: CHECK ((slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'::text))

- manufacturer_slug_key: UNIQUE (slug)

## catalog.product

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id | integer | NO | identity BY DEFAULT |
| name | text | YES | — |
| sku | text | YES | — |
| slug | text | NO | — |
| manufacturer_id | integer | YES | — |
| description | text | YES | — |
| base_price | numeric(18,6) | YES | — |
| discount_percent | numeric(9,6) | YES | — |
| advertised_price | numeric(18,2) | YES | gerado: round((base_price * ((1)::numeric - (COALESCE(discount_percent, (0)::numeric) / (100)::numeric))), 2) |
| stock_quantity | integer | YES | — |
| published | boolean | NO | false |
| visits | bigint | NO | 0 |
| search_name | text | YES | gerado: catalog.search_normalize(name) |

- product_advertised_contract_limit: CHECK (((advertised_price IS NULL) OR (advertised_price < ('1000000000000'::bigint)::numeric)))

- product_base_price_check: CHECK (((base_price >= (0)::numeric) AND (base_price < ('1000000000000'::bigint)::numeric) AND (base_price <> 'NaN'::numeric)))

- product_check: CHECK (((NOT published) OR (COALESCE(length(btrim(name)), 0) > 0)))

- product_description_check: CHECK (((description IS NULL) OR ((length(btrim(description)) > 0) AND (char_length(description) <= 20000))))

- product_discount_percent_check: CHECK ((((discount_percent >= (0)::numeric) AND (discount_percent <= (100)::numeric)) AND (discount_percent <> 'NaN'::numeric)))

- product_id_check: CHECK ((id > 0))

- product_manufacturer_id_fkey: FOREIGN KEY (manufacturer_id) REFERENCES catalog.manufacturer(id) ON DELETE RESTRICT

- product_pkey: PRIMARY KEY (id) INCLUDE (search_name, published, manufacturer_id)

- product_sku_check: CHECK (((sku IS NULL) OR ((length(btrim(sku)) >= 1) AND (length(btrim(sku)) <= 100))))

- product_sku_key: UNIQUE (sku)

- product_slug_check: CHECK ((slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'::text))

- product_slug_key: UNIQUE (slug)

- product_stock_quantity_check: CHECK ((stock_quantity >= 0))

- product_visits_check: CHECK (((visits >= 0) AND (visits <= '9007199254740991'::bigint)))

## catalog.product_attribute_enum

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| product_id | integer | NO | — |
| attribute_id | integer | NO | — |
| option_id | integer | NO | — |

- product_attribute_enum_attribute_id_option_id_fkey: FOREIGN KEY (attribute_id, option_id) REFERENCES catalog.attribute_option(attribute_id, id) ON DELETE RESTRICT

- product_attribute_enum_pkey: PRIMARY KEY (product_id, attribute_id, option_id)

- product_attribute_enum_product_id_fkey: FOREIGN KEY (product_id) REFERENCES catalog.product(id) ON DELETE CASCADE

## catalog.product_attribute_number

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| product_id | integer | NO | — |
| attribute_id | integer | NO | — |
| value | numeric | NO | — |

- product_attribute_number_attribute_id_fkey: FOREIGN KEY (attribute_id) REFERENCES catalog.attribute_definition(id) ON DELETE RESTRICT

- product_attribute_number_pkey: PRIMARY KEY (product_id, attribute_id)

- product_attribute_number_product_id_fkey: FOREIGN KEY (product_id) REFERENCES catalog.product(id) ON DELETE CASCADE

- product_attribute_number_value_check: CHECK (((value <> ALL (ARRAY['NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric])) AND (abs(value) < ('1000000000000'::bigint)::numeric) AND (scale(value) <= 6)))

## catalog.product_attribute_text

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| product_id | integer | NO | — |
| attribute_id | integer | NO | — |
| value | text | NO | — |

- product_attribute_text_attribute_id_fkey: FOREIGN KEY (attribute_id) REFERENCES catalog.attribute_definition(id) ON DELETE RESTRICT

- product_attribute_text_pkey: PRIMARY KEY (product_id, attribute_id)

- product_attribute_text_product_id_fkey: FOREIGN KEY (product_id) REFERENCES catalog.product(id) ON DELETE CASCADE

- product_attribute_text_value_check: CHECK (((length(btrim(value)) >= 1) AND (length(btrim(value)) <= 2000)))

## catalog.product_category

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| product_id | integer | NO | — |
| category_id | integer | NO | — |
| is_primary | boolean | NO | false |

- product_category_category_id_fkey: FOREIGN KEY (category_id) REFERENCES catalog.category(id) ON DELETE RESTRICT

- product_category_pkey: PRIMARY KEY (product_id, category_id)

- product_category_product_id_fkey: FOREIGN KEY (product_id) REFERENCES catalog.product(id) ON DELETE CASCADE

## catalog.product_image

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id | integer | NO | identity BY DEFAULT |
| product_id | integer | NO | — |
| url | text | NO | — |
| display_order | integer | NO | — |
| is_primary | boolean | NO | false |
| source | text | NO | — |

- product_image_display_order_check: CHECK ((display_order >= 0))

- product_image_id_check: CHECK ((id > 0))

- product_image_pkey: PRIMARY KEY (id)

- product_image_product_id_display_order_key: UNIQUE (product_id, display_order)

- product_image_product_id_fkey: FOREIGN KEY (product_id) REFERENCES catalog.product(id) ON DELETE CASCADE

- product_image_source_check: CHECK ((source = ANY (ARRAY['COLLECTION'::text, 'PRIMARY'::text])))

- product_image_url_check: CHECK ((length(btrim(url)) > 0))

## catalog.unit

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id | integer | NO | identity BY DEFAULT |
| code | text | NO | — |
| symbol | text | NO | — |
| quantity | text | NO | — |

- unit_code_key: UNIQUE (code)

- unit_id_check: CHECK ((id > 0))

- unit_pkey: PRIMARY KEY (id)

## catalog.write_guard

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| singleton | boolean | NO | true |
| revision | bigint | NO | 0 |

- write_guard_pkey: PRIMARY KEY (singleton)

- write_guard_singleton_check: CHECK (singleton)

## compatibility.brands

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| br_id | integer | NO | — |
| br_name | character varying | YES | — |
| br_imageurl1 | character varying | YES | — |
| br_imageurl2 | character varying | YES | — |

- brands_pkey: PRIMARY KEY (br_id)

## compatibility.categories

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| ct_id | integer | NO | — |
| ct_name | character varying | YES | — |
| sc_id | integer | YES | — |
| sbc_id | integer | YES | — |
| parent_id | integer | YES | — |

- categories_pkey: PRIMARY KEY (ct_id)

## compatibility.departments

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| dt_id | integer | NO | — |
| id_product | integer | YES | — |
| dt_name | character varying | YES | — |
| dt_category1 | character varying | YES | — |
| dt_category2 | character varying | YES | — |
| dt_category3 | character varying | YES | — |

- departments_pkey: PRIMARY KEY (dt_id)

## compatibility.product_category

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| pc_id | integer | NO | — |
| id_product | integer | YES | — |
| ct_id | integer | YES | — |

- product_category_pkey: PRIMARY KEY (pc_id)

## compatibility.product_record

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| product_id | integer | NO | — |
| maker | text | YES | — |
| delivery | text | YES | — |
| sc_id | integer | YES | — |
| sbc_id | integer | YES | — |
| image_url_empty | text | YES | — |

- product_record_pkey: PRIMARY KEY (product_id)

- product_record_product_id_fkey: FOREIGN KEY (product_id) REFERENCES catalog.product(id) ON DELETE CASCADE

## compatibility.section

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| sc_id | integer | NO | — |
| sc_name | character varying | YES | — |
| sc_url | character varying | YES | — |

- section_pkey: PRIMARY KEY (sc_id)

## compatibility.subsection

Tipo: tabela física.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| sbc_id | integer | NO | — |
| sbc_name | character varying | YES | — |
| sc_id | integer | YES | — |
| parent_id | integer | YES | — |

- subsection_pkey: PRIMARY KEY (sbc_id)

## public.brands

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| br_id | integer | YES | — |
| br_name | character varying | YES | — |
| br_imageurl1 | character varying | YES | — |
| br_imageurl2 | character varying | YES | — |

## public.categories

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| ct_id | integer | YES | — |
| ct_name | character varying | YES | — |
| sc_id | integer | YES | — |
| sbc_id | integer | YES | — |
| parent_id | integer | YES | — |

## public.departments

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| dt_id | integer | YES | — |
| id_product | integer | YES | — |
| dt_name | character varying | YES | — |
| dt_category1 | character varying | YES | — |
| dt_category2 | character varying | YES | — |
| dt_category3 | character varying | YES | — |

## public.images

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| image_id | integer | YES | — |
| product_id | integer | YES | — |
| image_url | text | YES | — |

## public.product

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| id_product | integer | YES | — |
| name_product | text | YES | — |
| price | numeric(18,6) | YES | — |
| stock_quantity | integer | YES | — |
| discount | numeric(9,6) | YES | — |
| maker | text | YES | — |
| delivery | text | YES | — |
| imageurl | text | YES | — |
| visits_product | bigint | YES | — |
| sc_id | integer | YES | — |
| sbc_id | integer | YES | — |
| search_name | text | YES | — |

## public.product_category

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| pc_id | integer | YES | — |
| id_product | integer | YES | — |
| ct_id | integer | YES | — |

## public.section

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| sc_id | integer | YES | — |
| sc_name | character varying | YES | — |
| sc_url | character varying | YES | — |

## public.subsection

Tipo: view derivada.

| Campo | Tipo / capacidade | Nulo | Derivação / default |
|---|---|---|---|
| sbc_id | integer | YES | — |
| sbc_name | character varying | YES | — |
| sc_id | integer | YES | — |
| parent_id | integer | YES | — |

## Índices

- `CREATE UNIQUE INDEX attribute_definition_code_key ON catalog.attribute_definition USING btree (code)`
- `CREATE UNIQUE INDEX attribute_definition_pkey ON catalog.attribute_definition USING btree (id)`
- `CREATE UNIQUE INDEX attribute_option_attribute_id_code_key ON catalog.attribute_option USING btree (attribute_id, code)`
- `CREATE UNIQUE INDEX attribute_option_attribute_id_id_key ON catalog.attribute_option USING btree (attribute_id, id)`
- `CREATE UNIQUE INDEX attribute_option_pkey ON catalog.attribute_option USING btree (id)`
- `CREATE INDEX category_parent_order_idx ON catalog.category USING btree (parent_id, display_order, id)`
- `CREATE UNIQUE INDEX category_pkey ON catalog.category USING btree (id)`
- `CREATE UNIQUE INDEX category_slug_key ON catalog.category USING btree (slug)`
- `CREATE UNIQUE INDEX category_attribute_pkey ON catalog.category_attribute USING btree (category_id, attribute_id)`
- `CREATE UNIQUE INDEX editorial_collection_pkey ON catalog.editorial_collection USING btree (key)`
- `CREATE UNIQUE INDEX editorial_collection_product_collection_key_display_order_key ON catalog.editorial_collection_product USING btree (collection_key, display_order)`
- `CREATE UNIQUE INDEX editorial_collection_product_pkey ON catalog.editorial_collection_product USING btree (collection_key, product_id)`
- `CREATE UNIQUE INDEX manufacturer_pkey ON catalog.manufacturer USING btree (id)`
- `CREATE INDEX manufacturer_search_prefix_idx ON catalog.manufacturer USING btree (search_name text_pattern_ops, id)`
- `CREATE UNIQUE INDEX manufacturer_slug_key ON catalog.manufacturer USING btree (slug)`
- `CREATE INDEX product_advertised_price_idx ON catalog.product USING btree (advertised_price, id)`
- `CREATE INDEX product_manufacturer_idx ON catalog.product USING btree (manufacturer_id, id) WHERE published`
- `CREATE UNIQUE INDEX product_pkey ON catalog.product USING btree (id) INCLUDE (search_name, published, manufacturer_id)`
- `CREATE INDEX product_search_prefix_idx ON catalog.product USING btree (search_name text_pattern_ops, id)`
- `CREATE UNIQUE INDEX product_sku_key ON catalog.product USING btree (sku)`
- `CREATE UNIQUE INDEX product_slug_key ON catalog.product USING btree (slug)`
- `CREATE INDEX product_visits_idx ON catalog.product USING btree (visits DESC, id)`
- `CREATE INDEX enum_facet_idx ON catalog.product_attribute_enum USING btree (attribute_id, option_id, product_id)`
- `CREATE UNIQUE INDEX product_attribute_enum_pkey ON catalog.product_attribute_enum USING btree (product_id, attribute_id, option_id)`
- `CREATE INDEX number_facet_idx ON catalog.product_attribute_number USING btree (attribute_id, value, product_id)`
- `CREATE UNIQUE INDEX product_attribute_number_pkey ON catalog.product_attribute_number USING btree (product_id, attribute_id)`
- `CREATE UNIQUE INDEX product_attribute_text_pkey ON catalog.product_attribute_text USING btree (product_id, attribute_id)`
- `CREATE INDEX category_products_idx ON catalog.product_category USING btree (category_id, product_id)`
- `CREATE UNIQUE INDEX product_category_pkey ON catalog.product_category USING btree (product_id, category_id)`
- `CREATE UNIQUE INDEX product_one_primary_idx ON catalog.product_category USING btree (product_id) WHERE is_primary`
- `CREATE UNIQUE INDEX product_image_one_primary_idx ON catalog.product_image USING btree (product_id) WHERE is_primary`
- `CREATE UNIQUE INDEX product_image_pkey ON catalog.product_image USING btree (id)`
- `CREATE UNIQUE INDEX product_image_product_id_display_order_key ON catalog.product_image USING btree (product_id, display_order)`
- `CREATE UNIQUE INDEX unit_code_key ON catalog.unit USING btree (code)`
- `CREATE UNIQUE INDEX unit_pkey ON catalog.unit USING btree (id)`
- `CREATE UNIQUE INDEX write_guard_pkey ON catalog.write_guard USING btree (singleton)`
- `CREATE UNIQUE INDEX brands_pkey ON compatibility.brands USING btree (br_id)`
- `CREATE UNIQUE INDEX categories_pkey ON compatibility.categories USING btree (ct_id)`
- `CREATE UNIQUE INDEX departments_pkey ON compatibility.departments USING btree (dt_id)`
- `CREATE UNIQUE INDEX product_category_pkey ON compatibility.product_category USING btree (pc_id)`
- `CREATE UNIQUE INDEX product_record_pkey ON compatibility.product_record USING btree (product_id)`
- `CREATE UNIQUE INDEX section_pkey ON compatibility.section USING btree (sc_id)`
- `CREATE UNIQUE INDEX subsection_pkey ON compatibility.subsection USING btree (sbc_id)`

## Funções e permissões

- available_facets: SECURITY INVOKER; search_path: []; ACL: {catalog_lab_owner=X/catalog_lab_owner,kabum_test=X/catalog_lab_owner}.
- enum_facet_counts: SECURITY INVOKER; search_path: []; ACL: {catalog_lab_owner=X/catalog_lab_owner}.
- increment_product_visits: SECURITY DEFINER; search_path: ["search_path=pg_catalog, catalog, pg_temp"]; ACL: {catalog_lab_owner=X/catalog_lab_owner,kabum_test=X/catalog_lab_owner}.
- matching_products: SECURITY INVOKER; search_path: ["search_path=pg_catalog, catalog, pg_temp"]; ACL: {catalog_lab_owner=X/catalog_lab_owner}.
- product_page: SECURITY INVOKER; search_path: []; ACL: {catalog_lab_owner=X/catalog_lab_owner}.
- protect_attribute_type: SECURITY INVOKER; search_path: []; ACL: {catalog_lab_owner=X/catalog_lab_owner}.
- related_products: SECURITY INVOKER; search_path: ["search_path=pg_catalog, catalog, pg_temp"]; ACL: {catalog_lab_owner=X/catalog_lab_owner,kabum_test=X/catalog_lab_owner}.
- search_normalize: SECURITY INVOKER; search_path: []; ACL: {catalog_lab_owner=X/catalog_lab_owner,kabum_test=X/catalog_lab_owner,catalog_lab_reader=X/catalog_lab_owner,catalog_lab_writer=X/catalog_lab_owner}.
- serialize_write: SECURITY DEFINER; search_path: ["search_path=pg_catalog, catalog, pg_temp"]; ACL: {catalog_lab_owner=X/catalog_lab_owner}.
- validate_integrity: SECURITY INVOKER; search_path: ["search_path=pg_catalog, catalog, pg_temp"]; ACL: {catalog_lab_owner=X/catalog_lab_owner}.

O runtime possui SELECT e EXECUTE somente nos caminhos necessários. Não tem INSERT/UPDATE/DELETE comercial, CREATE de schema ou TEMP de banco. O incremento é função restrita. Constraints e regras completas estão nos scripts históricos preservados e na série nova.

## Comentários adicionados

Nenhum comentário adicionado.
