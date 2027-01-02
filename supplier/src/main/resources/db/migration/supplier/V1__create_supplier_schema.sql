CREATE SCHEMA IF NOT EXISTS supplier;

-- Copy of catalog.search_key (catalog V2): a module does not call another's
-- schema. Keep both alike; a bootstrap test compares them. Changing it means
-- dropping and re-adding the generated columns.
CREATE FUNCTION supplier.search_key(value text) RETURNS text
  LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
  RETURN translate(
    replace(replace(replace(
      lower(regexp_replace(normalize(value, NFD), '[\u0300-\u036f]', '', 'g')),
      'œ', 'oe'), 'æ', 'ae'), 'ß', 'ss'),
    U&'\00F8\0111\0142\00A0\202F\2007', 'odl   ');

CREATE TABLE supplier.suppliers (
  id             UUID          NOT NULL,
  tenant_id      UUID          NOT NULL,
  code           VARCHAR(30)   COLLATE "C" NOT NULL,
  name           VARCHAR(200)  NOT NULL,
  phone          VARCHAR(16),
  email          VARCHAR(254),
  address        VARCHAR(250),
  city           VARCHAR(100),
  country        VARCHAR(100),
  tax_identifier VARCHAR(50),
  payment_term_days INTEGER,
  note           VARCHAR(1000),
  status         VARCHAR(10)   NOT NULL,
  created_at     TIMESTAMPTZ   NOT NULL,
  created_by     UUID          NOT NULL,
  version        BIGINT        NOT NULL,
  -- "C": the same order on every server.
  name_search    text COLLATE "C"
    GENERATED ALWAYS AS (supplier.search_key(name)) STORED,
  city_search    text COLLATE "C"
    GENERATED ALWAYS AS (btrim(supplier.search_key(city))) STORED,
  CONSTRAINT pk_suppliers PRIMARY KEY (id),
  CONSTRAINT uk_suppliers_tenant_code UNIQUE (tenant_id, code),
  CONSTRAINT uk_suppliers_tenant_phone UNIQUE (tenant_id, phone),
  CONSTRAINT ck_suppliers_code_format
    CHECK (code ~ '^[A-Z0-9][A-Z0-9._/-]{0,29}$'),
  CONSTRAINT ck_suppliers_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
  CONSTRAINT ck_suppliers_name_not_blank CHECK (btrim(name) <> ''),
  CONSTRAINT ck_suppliers_phone_format CHECK (phone ~ '^\+[1-9][0-9]{7,14}$'),
  CONSTRAINT ck_suppliers_email_lower
    CHECK (email = lower(email) AND btrim(email) <> ''),
  CONSTRAINT ck_suppliers_optional_not_blank CHECK (
    btrim(address) <> '' AND btrim(city) <> ''
    AND btrim(country) <> ''
    AND btrim(tax_identifier) <> '' AND btrim(note) <> ''),
  CONSTRAINT ck_suppliers_payment_term
    CHECK (payment_term_days BETWEEN 0 AND 365)
);

CREATE TABLE supplier.supplier_code_counters (
  tenant_id   UUID   NOT NULL,
  last_number BIGINT NOT NULL,
  CONSTRAINT pk_supplier_code_counters PRIMARY KEY (tenant_id),
  CONSTRAINT ck_supplier_code_counters_positive CHECK (last_number > 0)
);
