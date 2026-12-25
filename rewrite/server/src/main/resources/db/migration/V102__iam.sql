-- V102: IAM administrative indexes and constraints for iam vertical slice
-- Additive only: does not alter already-applied V1__iam_schema.sql or V2__platform_schema.sql.
-- No real or production data seeded.

CREATE UNIQUE INDEX IF NOT EXISTS uq_iam_users_login_lower
    ON iam.users (lower(login));

CREATE INDEX IF NOT EXISTS idx_iam_users_active_full_name
    ON iam.users (active, full_name, id);

CREATE UNIQUE INDEX IF NOT EXISTS uq_iam_roles_code_lower
    ON iam.roles (lower(code));

CREATE INDEX IF NOT EXISTS idx_iam_roles_name_id
    ON iam.roles (name, id);

CREATE INDEX IF NOT EXISTS idx_iam_departments_name_id
    ON iam.departments (name, id);

CREATE INDEX IF NOT EXISTS idx_iam_permissions_resource_action
    ON iam.permissions (resource, action, id);

CREATE INDEX IF NOT EXISTS idx_platform_audit_log_action_id
    ON platform.audit_log (action, id DESC);

CREATE INDEX IF NOT EXISTS idx_platform_audit_log_entity_type_id
    ON platform.audit_log (entity_type, id DESC);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_iam_users_presence_status'
          AND conrelid = 'iam.users'::regclass
    ) THEN
        ALTER TABLE iam.users
            ADD CONSTRAINT chk_iam_users_presence_status
                CHECK (presence_status IN ('ONLINE', 'AWAY', 'BUSY', 'OFFLINE'));
    END IF;
END $$;
