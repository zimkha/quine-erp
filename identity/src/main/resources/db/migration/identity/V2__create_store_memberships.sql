-- Target of the composite foreign key below.
ALTER TABLE identity.users
    ADD CONSTRAINT uk_users_id_tenant_id UNIQUE (id, tenant_id);

-- store_id has no foreign key to organization.stores on purpose (T11-A2):
-- modules do not share a schema. The store is checked by the StoreDirectory port.
CREATE TABLE identity.store_memberships
(
    id          UUID        NOT NULL,
    user_id     UUID        NOT NULL,
    tenant_id   UUID        NOT NULL,
    store_id    UUID        NOT NULL,
    attached_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT pk_store_memberships
        PRIMARY KEY (id),

    CONSTRAINT uk_store_memberships_user_store
        UNIQUE (user_id, store_id),

    CONSTRAINT fk_store_memberships_user_tenant
        FOREIGN KEY (user_id, tenant_id)
        REFERENCES identity.users (id, tenant_id)
        ON DELETE RESTRICT
);

CREATE INDEX ix_store_memberships_tenant_store
    ON identity.store_memberships (tenant_id, store_id);
