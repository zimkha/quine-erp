ALTER TABLE organization.platform_audit_log
    ADD COLUMN store_id UUID;

ALTER TABLE organization.platform_audit_log
    DROP CONSTRAINT ck_platform_audit_log_action;

ALTER TABLE organization.platform_audit_log
    ADD CONSTRAINT ck_platform_audit_log_action
        CHECK (action IN ('ACTIVATED', 'SUSPENDED', 'REINSTATED', 'REJECTED',
                          'STORE_DEACTIVATED', 'STORE_REACTIVATED'));

ALTER TABLE organization.platform_audit_log
    ADD CONSTRAINT ck_platform_audit_log_store
        CHECK ((action LIKE 'STORE\_%') = (store_id IS NOT NULL));
