ALTER TABLE organization.organizations
    DROP CONSTRAINT ck_organizations_status;

ALTER TABLE organization.organizations
    ADD CONSTRAINT ck_organizations_status
        CHECK (status IN ('PENDING_ACTIVATION', 'ACTIVE', 'SUSPENDED',
                          'CLOSED', 'REJECTED'));

CREATE INDEX idx_organizations_review_queue
    ON organization.organizations (status, created_at, id);
