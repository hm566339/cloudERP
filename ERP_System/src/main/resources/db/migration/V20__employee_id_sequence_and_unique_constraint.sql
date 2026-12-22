-- Unique index for non-blank employee IDs per company and sequence table for concurrent-safe auto-generation
CREATE TABLE IF NOT EXISTS organization_employee_id_seq (
    organization_id UUID NOT NULL,
    prefix VARCHAR(64) NOT NULL,
    next_val BIGINT NOT NULL DEFAULT 101,
    PRIMARY KEY (organization_id, prefix)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_user_company_emp_id_nonempty
    ON "user" (company_id, LOWER(emp_id))
    WHERE emp_id IS NOT NULL AND TRIM(emp_id) <> '';
