# Dicionário do catálogo implementado

Extraído de PostgreSQL real do banco experimental kabum_test, porta 5434. Não descreve o Neon. catalog.product, catalog.product_image e catalog.category_path são views, sem constraints próprias. A nulabilidade das views é a reportada por information_schema; integridade e unicidade vêm das tabelas de origem.

## catalog.attribute_definition

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | NO | — |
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

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | NO | — |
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

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | NO | — |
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

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| category_id | integer | NO | — |
| attribute_id | integer | NO | — |
| display_order | integer | NO | 0 |

- category_attribute_attribute_id_fkey: FOREIGN KEY (attribute_id) REFERENCES catalog.attribute_definition(id) ON DELETE RESTRICT

- category_attribute_category_id_fkey: FOREIGN KEY (category_id) REFERENCES catalog.category(id) ON DELETE CASCADE

- category_attribute_display_order_check: CHECK ((display_order >= 0))

- category_attribute_pkey: PRIMARY KEY (category_id, attribute_id)

## catalog.category_path

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | YES | — |
| parent_id | integer | YES | — |
| path | ARRAY | YES | — |
| visible | boolean | YES | — |
| depth | integer | YES | — |

## catalog.manufacturer

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | NO | — |
| name | text | NO | — |
| slug | text | NO | — |
| logo_url | text | YES | — |
| secondary_logo_url | text | YES | — |

- manufacturer_id_check: CHECK ((id > 0))

- manufacturer_name_check: CHECK (((length(btrim(name)) >= 1) AND (length(btrim(name)) <= 200)))

- manufacturer_pkey: PRIMARY KEY (id)

- manufacturer_slug_check: CHECK ((slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'::text))

- manufacturer_slug_key: UNIQUE (slug)

## catalog.product

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | YES | — |
| name | text | YES | — |
| manufacturer_id | integer | YES | — |
| base_price | double precision | YES | — |
| discount_percent | double precision | YES | — |
| stock_quantity | integer | YES | — |
| visits | integer | YES | — |
| image_url | text | YES | — |
| published | boolean | YES | — |
| advertised_price | numeric | YES | — |

## catalog.product_attribute_enum

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| product_id | integer | NO | — |
| attribute_id | integer | NO | — |
| option_id | integer | NO | — |

- product_attribute_enum_attribute_id_option_id_fkey: FOREIGN KEY (attribute_id, option_id) REFERENCES catalog.attribute_option(attribute_id, id) ON DELETE RESTRICT

- product_attribute_enum_pkey: PRIMARY KEY (product_id, attribute_id, option_id)

- product_attribute_enum_product_id_fkey: FOREIGN KEY (product_id) REFERENCES product(id_product) ON DELETE CASCADE

## catalog.product_attribute_number

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| product_id | integer | NO | — |
| attribute_id | integer | NO | — |
| value | numeric | NO | — |

- product_attribute_number_attribute_id_fkey: FOREIGN KEY (attribute_id) REFERENCES catalog.attribute_definition(id) ON DELETE RESTRICT

- product_attribute_number_pkey: PRIMARY KEY (product_id, attribute_id)

- product_attribute_number_product_id_fkey: FOREIGN KEY (product_id) REFERENCES product(id_product) ON DELETE CASCADE

- product_attribute_number_value_check: CHECK (((value <> ALL (ARRAY['NaN'::numeric, 'Infinity'::numeric, '-Infinity'::numeric])) AND (abs(value) < ('1000000000000'::bigint)::numeric) AND (scale(value) <= 6)))

## catalog.product_attribute_text

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| product_id | integer | NO | — |
| attribute_id | integer | NO | — |
| value | text | NO | — |

- product_attribute_text_attribute_id_fkey: FOREIGN KEY (attribute_id) REFERENCES catalog.attribute_definition(id) ON DELETE RESTRICT

- product_attribute_text_pkey: PRIMARY KEY (product_id, attribute_id)

- product_attribute_text_product_id_fkey: FOREIGN KEY (product_id) REFERENCES product(id_product) ON DELETE CASCADE

- product_attribute_text_value_check: CHECK (((length(btrim(value)) >= 1) AND (length(btrim(value)) <= 2000)))

## catalog.product_category

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| product_id | integer | NO | — |
| category_id | integer | NO | — |
| is_primary | boolean | NO | false |

- product_category_category_id_fkey: FOREIGN KEY (category_id) REFERENCES catalog.category(id) ON DELETE RESTRICT

- product_category_pkey: PRIMARY KEY (product_id, category_id)

- product_category_product_id_fkey: FOREIGN KEY (product_id) REFERENCES product(id_product) ON DELETE CASCADE

## catalog.product_image

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | YES | — |
| product_id | integer | YES | — |
| url | text | YES | — |
| display_order | integer | YES | — |

## catalog.product_metadata

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | NO | — |
| manufacturer_id | integer | YES | — |
| published | boolean | NO | false |

- product_metadata_id_check: CHECK ((id > 0))

- product_metadata_id_fkey: FOREIGN KEY (id) REFERENCES product(id_product) ON DELETE CASCADE

- product_metadata_manufacturer_id_fkey: FOREIGN KEY (manufacturer_id) REFERENCES catalog.manufacturer(id) ON DELETE RESTRICT

- product_metadata_pkey: PRIMARY KEY (id)

## catalog.unit

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id | integer | NO | — |
| code | text | NO | — |
| symbol | text | NO | — |
| quantity | text | NO | — |

- unit_code_key: UNIQUE (code)

- unit_id_check: CHECK ((id > 0))

- unit_pkey: PRIMARY KEY (id)

## catalog.write_guard

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| singleton | boolean | NO | true |
| revision | bigint | NO | 0 |

- write_guard_pkey: PRIMARY KEY (singleton)

- write_guard_singleton_check: CHECK (singleton)

## public.images

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| image_id | integer | NO | — |
| product_id | integer | NO | — |
| image_url | character varying | NO | — |

- catalog_image_product_fk: FOREIGN KEY (product_id) REFERENCES product(id_product) ON DELETE CASCADE

- catalog_image_url_present: CHECK ((length(btrim((image_url)::text)) > 0))

- images_pkey: PRIMARY KEY (image_id)

## public.product

| Campo | Tipo | Nulo | Default |
|---|---|---|---|
| id_product | integer | NO | — |
| name_product | character varying | YES | — |
| price | double precision | YES | — |
| stock_quantity | integer | YES | — |
| discount | double precision | YES | — |
| maker | character varying | YES | — |
| delivery | character varying | YES | — |
| imageurl | character varying | YES | — |
| visits_product | integer | YES | — |
| sc_id | integer | YES | — |
| sbc_id | integer | YES | — |

- catalog_price_valid: CHECK (((price >= (0)::double precision) AND (price < 'Infinity'::double precision)))

- catalog_stock_valid: CHECK ((stock_quantity >= 0))

- catalog_visits_valid: CHECK ((visits_product >= 0))

- product_pkey: PRIMARY KEY (id_product)

## Índices

- CREATE UNIQUE INDEX attribute_definition_code_key ON catalog.attribute_definition USING btree (code)
- CREATE UNIQUE INDEX attribute_definition_pkey ON catalog.attribute_definition USING btree (id)
- CREATE UNIQUE INDEX attribute_option_attribute_id_code_key ON catalog.attribute_option USING btree (attribute_id, code)
- CREATE UNIQUE INDEX attribute_option_attribute_id_id_key ON catalog.attribute_option USING btree (attribute_id, id)
- CREATE UNIQUE INDEX attribute_option_pkey ON catalog.attribute_option USING btree (id)
- CREATE INDEX category_parent_order_idx ON catalog.category USING btree (parent_id, display_order, id)
- CREATE UNIQUE INDEX category_pkey ON catalog.category USING btree (id)
- CREATE UNIQUE INDEX category_slug_key ON catalog.category USING btree (slug)
- CREATE UNIQUE INDEX category_attribute_pkey ON catalog.category_attribute USING btree (category_id, attribute_id)
- CREATE UNIQUE INDEX manufacturer_pkey ON catalog.manufacturer USING btree (id)
- CREATE UNIQUE INDEX manufacturer_slug_key ON catalog.manufacturer USING btree (slug)
- CREATE INDEX enum_facet_idx ON catalog.product_attribute_enum USING btree (attribute_id, option_id, product_id)
- CREATE UNIQUE INDEX product_attribute_enum_pkey ON catalog.product_attribute_enum USING btree (product_id, attribute_id, option_id)
- CREATE INDEX number_facet_idx ON catalog.product_attribute_number USING btree (attribute_id, value, product_id)
- CREATE UNIQUE INDEX product_attribute_number_pkey ON catalog.product_attribute_number USING btree (product_id, attribute_id)
- CREATE UNIQUE INDEX product_attribute_text_pkey ON catalog.product_attribute_text USING btree (product_id, attribute_id)
- CREATE INDEX category_products_idx ON catalog.product_category USING btree (category_id, product_id)
- CREATE UNIQUE INDEX product_category_pkey ON catalog.product_category USING btree (product_id, category_id)
- CREATE UNIQUE INDEX product_one_primary_idx ON catalog.product_category USING btree (product_id) WHERE is_primary
- CREATE INDEX product_manufacturer_idx ON catalog.product_metadata USING btree (manufacturer_id, id) WHERE published
- CREATE UNIQUE INDEX product_metadata_pkey ON catalog.product_metadata USING btree (id)
- CREATE UNIQUE INDEX unit_code_key ON catalog.unit USING btree (code)
- CREATE UNIQUE INDEX unit_pkey ON catalog.unit USING btree (id)
- CREATE UNIQUE INDEX write_guard_pkey ON catalog.write_guard USING btree (singleton)
- CREATE UNIQUE INDEX images_pkey ON public.images USING btree (image_id)
- CREATE INDEX catalog_product_visits_idx ON public.product USING btree (COALESCE(visits_product, 0) DESC, id_product)
- CREATE INDEX product_advertised_price_idx ON public.product USING btree ((
CASE
    WHEN ((price >= (0)::double precision) AND (price < 'Infinity'::double precision) AND ((COALESCE(discount, (0)::double precision) >= (0)::double precision) AND (COALESCE(discount, (0)::double precision) <= (100)::double precision))) THEN round(((price)::numeric * ((1)::numeric - ((COALESCE(discount, (0)::double precision))::numeric / (100)::numeric))), 2)
    ELSE NULL::numeric
END), id_product)
- CREATE UNIQUE INDEX product_pkey ON public.product USING btree (id_product)
