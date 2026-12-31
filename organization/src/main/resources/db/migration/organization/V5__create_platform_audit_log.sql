CREATE TABLE organization.platform_audit_log
(
    id              UUID        NOT NULL,
    occurred_at     TIMESTAMPTZ NOT NULL,
    actor_id        UUID        NOT NULL,
    action          VARCHAR(20) NOT NULL,
    organization_id UUID        NOT NULL,
    tenant_id       UUID        NOT NULL,
    reason          VARCHAR(500),

    CONSTRAINT pk_platform_audit_log
        PRIMARY KEY (id),

    CONSTRAINT fk_platform_audit_log_organization
        FOREIGN KEY (organization_id)
            REFERENCES organization.organizations (id)
            ON DELETE RESTRICT,

    CONSTRAINT ck_platform_audit_log_action
        CHECK (action IN ('ACTIVATED', 'SUSPENDED', 'REINSTATED', 'REJECTED')),

    CONSTRAINT ck_platform_audit_log_reason
        CHECK (action NOT IN ('SUSPENDED', 'REJECTED') OR reason IS NOT NULL)
);

CREATE INDEX idx_platform_audit_log_organization
    ON organization.platform_audit_log (organization_id, occurred_at);

-- Append only. The application owns the table, so revoking rights would have
-- no effect: a distinct migration role is needed before a real deployment.
CREATE FUNCTION organization.refuse_platform_audit_change() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'platform_audit_log is append only';
END;
$$;

CREATE TRIGGER trg_platform_audit_log_append_only
    BEFORE UPDATE OR DELETE
    ON organization.platform_audit_log
    FOR EACH ROW
EXECUTE FUNCTION organization.refuse_platform_audit_change();
