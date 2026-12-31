ALTER TABLE identity.users ADD COLUMN role VARCHAR(20);

UPDATE identity.users SET role = CASE WHEN owner THEN 'OWNER' ELSE 'STAFF' END;

DROP INDEX identity.uk_users_one_owner_per_tenant;

ALTER TABLE identity.users
    DROP COLUMN owner,
    ALTER COLUMN role SET NOT NULL,
    ADD CONSTRAINT ck_users_role CHECK (role IN ('OWNER', 'MANAGER', 'STAFF'));

CREATE UNIQUE INDEX uk_users_one_owner_per_tenant
    ON identity.users (tenant_id) WHERE role = 'OWNER';
