CREATE TABLE identity.platform_admins (
    id               UUID         PRIMARY KEY,
    identity_subject VARCHAR(255) NOT NULL,
    email            VARCHAR(254) NOT NULL,
    active           BOOLEAN      NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL
);

CREATE UNIQUE INDEX uk_platform_admins_subject
    ON identity.platform_admins (identity_subject);
CREATE UNIQUE INDEX uk_platform_admins_email
    ON identity.platform_admins (lower(email));
