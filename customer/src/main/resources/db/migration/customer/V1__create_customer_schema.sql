CREATE SCHEMA IF NOT EXISTS customer;

-- Copy of catalog.search_key (catalog V2): a module does not call another's
-- schema. Keep both alike; a bootstrap test compares them. Changing it means
-- dropping and re-adding the generated columns.
CREATE FUNCTION customer.search_key(value text) RETURNS text
  LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
  RETURN translate(
    replace(replace(replace(
      lower(regexp_replace(normalize(value, NFD), '[\u0300-\u036f]', '', 'g')),
      'œ', 'oe'), 'æ', 'ae'), 'ß', 'ss'),
    U&'\00F8\0111\0142\00A0\202F\2007', 'odl   ');

CREATE TABLE customer.customers (
  id             UUID          NOT NULL,
  tenant_id      UUID          NOT NULL,
  code           VARCHAR(30)   COLLATE "C" NOT NULL,
  type           VARCHAR(10)   NOT NULL,
  name           VARCHAR(200)  NOT NULL,
  phone          VARCHAR(16),
  email          VARCHAR(254),
  address        VARCHAR(250),
  city           VARCHAR(100),
  tax_identifier VARCHAR(50),
  note           VARCHAR(1000),
  status         VARCHAR(10)   NOT NULL,
  created_at     TIMESTAMPTZ   NOT NULL,
  created_by     UUID          NOT NULL,
  version        BIGINT        NOT NULL,
  -- "C": the same order on every server.
  name_search    text COLLATE "C"
    GENERATED ALWAYS AS (customer.search_key(name)) STORED,
  city_search    text COLLATE "C"
    GENERATED ALWAYS AS (btrim(customer.search_key(city))) STORED,
  CONSTRAINT pk_customers PRIMARY KEY (id),
  CONSTRAINT uk_customers_tenant_code UNIQUE (tenant_id, code),
  CONSTRAINT uk_customers_tenant_phone UNIQUE (tenant_id, phone),
  CONSTRAINT ck_customers_code_format
    CHECK (code ~ '^[A-Z0-9][A-Z0-9._/-]{0,29}$'),
  CONSTRAINT ck_customers_type CHECK (type IN ('INDIVIDUAL', 'COMPANY')),
  CONSTRAINT ck_customers_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
  CONSTRAINT ck_customers_name_not_blank CHECK (btrim(name) <> ''),
  CONSTRAINT ck_customers_phone_format CHECK (phone ~ '^\+[1-9][0-9]{7,14}$'),
  CONSTRAINT ck_customers_email_lower
    CHECK (email = lower(email) AND btrim(email) <> ''),
  CONSTRAINT ck_customers_optional_not_blank CHECK (
    btrim(address) <> '' AND btrim(city) <> ''
    AND btrim(tax_identifier) <> '' AND btrim(note) <> '')
);

CREATE TABLE customer.customer_code_counters (
  tenant_id   UUID   NOT NULL,
  last_number BIGINT NOT NULL,
  CONSTRAINT pk_customer_code_counters PRIMARY KEY (tenant_id),
  CONSTRAINT ck_customer_code_counters_positive CHECK (last_number > 0)
);
