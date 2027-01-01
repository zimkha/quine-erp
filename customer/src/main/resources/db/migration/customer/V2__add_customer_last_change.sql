ALTER TABLE customer.customers
  ADD COLUMN updated_at TIMESTAMPTZ,
  ADD COLUMN updated_by UUID,
  ADD CONSTRAINT ck_customers_last_change
    CHECK ((updated_at IS NULL) = (updated_by IS NULL));
