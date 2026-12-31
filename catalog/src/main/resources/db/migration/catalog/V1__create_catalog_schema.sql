CREATE SCHEMA IF NOT EXISTS catalog;

CREATE TABLE catalog.products (
  id          UUID          NOT NULL,
  tenant_id   UUID          NOT NULL,
  -- "C": sorting by SKU does not ignore punctuation.
  sku         VARCHAR(80)   COLLATE "C" NOT NULL,
  name        VARCHAR(200)  NOT NULL,
  description VARCHAR(2000),
  unit        VARCHAR(10)   NOT NULL,
  status      VARCHAR(10)   NOT NULL,
  created_at  TIMESTAMPTZ   NOT NULL,
  version     BIGINT        NOT NULL,
  CONSTRAINT pk_products PRIMARY KEY (id),
  CONSTRAINT uk_products_tenant_sku UNIQUE (tenant_id, sku),
  CONSTRAINT ck_products_sku_format CHECK (sku ~ '^[A-Z0-9][A-Z0-9._/-]{0,79}$'),
  CONSTRAINT ck_products_name_not_blank CHECK (btrim(name) <> ''),
  CONSTRAINT ck_products_description_not_blank
    CHECK (description IS NULL OR btrim(description) <> ''),
  CONSTRAINT ck_products_unit
    CHECK (unit IN ('PIECE','BAG','BOX','KG','LITRE','METRE')),
  CONSTRAINT ck_products_status CHECK (status IN ('ACTIVE','INACTIVE'))
);
