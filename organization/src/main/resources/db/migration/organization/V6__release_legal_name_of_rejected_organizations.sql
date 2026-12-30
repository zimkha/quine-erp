-- Same name on purpose: the repository adapter maps it to
-- ORGANIZATION_ALREADY_EXISTS.
ALTER TABLE organization.organizations
    DROP CONSTRAINT uk_organizations_normalized_legal_name;

CREATE UNIQUE INDEX uk_organizations_normalized_legal_name
    ON organization.organizations (normalized_legal_name)
    WHERE status <> 'REJECTED';
