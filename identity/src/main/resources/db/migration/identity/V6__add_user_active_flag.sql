ALTER TABLE identity.users
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE identity.users
    ADD CONSTRAINT ck_users_owner_active
        CHECK (role <> 'OWNER' OR active);
