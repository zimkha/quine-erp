-- Keycloak holds the passwords (T7c'). This fails on a database that already
-- has users, on purpose: they have no account there and BCrypt hashes cannot be
-- moved. No deployed database exists; reset a local one (docker compose down -v).
ALTER TABLE identity.users
    DROP CONSTRAINT ck_users_password_hash_not_blank,
    DROP COLUMN password_hash,
    ADD COLUMN identity_subject VARCHAR(255) NOT NULL;

CREATE UNIQUE INDEX uk_users_identity_subject
    ON identity.users (identity_subject);
