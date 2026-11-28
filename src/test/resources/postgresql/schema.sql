BEGIN;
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
GRANT SELECT ON ALL TABLES IN SCHEMA public TO kabum_test;
GRANT UPDATE (visits_product) ON product TO kabum_test;
COMMIT;
