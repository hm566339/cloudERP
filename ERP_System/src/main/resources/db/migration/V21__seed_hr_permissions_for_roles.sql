-- Idempotent seed of all HR module features, permissions, and role assignments
-- Covers: HR, HR_ORG, EMPLOYEES, ATTENDANCE, FACE_BIOMETRIC, LEAVE, HOLIDAYS,
--         PAYROLL, FNF_SETTLEMENTS, PAYSLIPS, ESS, WORKFORCE, HR_REPORTS, HR_AUDIT_LOGS

-- 1. Ensure all HR features exist
INSERT INTO feature (id, code, name, description, module_name, active, created_at, updated_at)
SELECT gen_random_uuid(), v.code, v.name, v.description, 'HR', TRUE, NOW(), NOW()
FROM (VALUES
    ('HR', 'HR & Payroll Module', 'Access to the Human Resources & Payroll module'),
    ('HR_ORG', 'HR Organization & Shifts', 'Access to branches, departments, designations, shifts, and HR company settings'),
    ('EMPLOYEES', 'Employee Directory & Profiles', 'Access to employee records, personal profiles, contacts, documents, and history'),
    ('ATTENDANCE', 'Attendance & Corrections', 'Access to daily attendance records, punch logs, and attendance corrections'),
    ('FACE_BIOMETRIC', 'Face Recognition & Biometrics', 'Access to face cameras, consent-managed face profiles, and biometric devices/logs'),
    ('LEAVE', 'Leave Management', 'Access to leave policies, types, balances, ledger entries, and applications'),
    ('HOLIDAYS', 'Holiday Calendar', 'Access to company and branch holiday calendars'),
    ('PAYROLL', 'Payroll & Statutory', 'Access to statutory rules, salary structures, payroll runs, items, and GL postings'),
    ('FNF_SETTLEMENTS', 'F&F Settlements', 'Access to full and final employee exit settlements'),
    ('PAYSLIPS', 'Payslips', 'Access to employee payslips'),
    ('ESS', 'Employee Self-Service & Requests', 'Access to HR announcements and employee self-service requests'),
    ('WORKFORCE', 'Workforce Allocations', 'Access to manufacturing order and operation workforce allocations'),
    ('HR_REPORTS', 'HR & Payroll Reports', 'Access to HR, attendance, leave, and payroll reports'),
    ('HR_AUDIT_LOGS', 'HR Audit Logs', 'Access to view HRMS audit trails')
) AS v(code, name, description)
WHERE NOT EXISTS (
    SELECT 1 FROM feature f WHERE UPPER(f.code) = UPPER(v.code)
);

-- 2. Ensure all HR feature permissions exist
INSERT INTO feature_permission (id, feature_id, action, permission_code, description, active, created_at, updated_at)
SELECT gen_random_uuid(), f.id, v.action, UPPER(f.code) || ':' || v.action, v.action || ' access for ' || f.name, TRUE, NOW(), NOW()
FROM feature f
JOIN (VALUES
    ('HR', 'READ'), ('HR', 'CREATE'), ('HR', 'WRITE'), ('HR', 'UPDATE'), ('HR', 'DELETE'), ('HR', 'MANAGE'),
    ('HR_ORG', 'READ'), ('HR_ORG', 'CREATE'), ('HR_ORG', 'WRITE'), ('HR_ORG', 'UPDATE'), ('HR_ORG', 'DELETE'),
    ('EMPLOYEES', 'READ'), ('EMPLOYEES', 'CREATE'), ('EMPLOYEES', 'WRITE'), ('EMPLOYEES', 'UPDATE'), ('EMPLOYEES', 'DELETE'),
    ('ATTENDANCE', 'READ'), ('ATTENDANCE', 'CREATE'), ('ATTENDANCE', 'WRITE'), ('ATTENDANCE', 'UPDATE'), ('ATTENDANCE', 'DELETE'), ('ATTENDANCE', 'SUBMIT_APPROVAL'), ('ATTENDANCE', 'APPROVE'),
    ('FACE_BIOMETRIC', 'READ'), ('FACE_BIOMETRIC', 'CREATE'), ('FACE_BIOMETRIC', 'WRITE'), ('FACE_BIOMETRIC', 'UPDATE'), ('FACE_BIOMETRIC', 'DELETE'),
    ('LEAVE', 'READ'), ('LEAVE', 'CREATE'), ('LEAVE', 'WRITE'), ('LEAVE', 'UPDATE'), ('LEAVE', 'DELETE'), ('LEAVE', 'SUBMIT_APPROVAL'), ('LEAVE', 'APPROVE'),
    ('HOLIDAYS', 'READ'), ('HOLIDAYS', 'CREATE'), ('HOLIDAYS', 'WRITE'), ('HOLIDAYS', 'UPDATE'), ('HOLIDAYS', 'DELETE'),
    ('PAYROLL', 'READ'), ('PAYROLL', 'CREATE'), ('PAYROLL', 'WRITE'), ('PAYROLL', 'UPDATE'), ('PAYROLL', 'DELETE'), ('PAYROLL', 'SUBMIT_APPROVAL'), ('PAYROLL', 'APPROVE'), ('PAYROLL', 'POST'), ('PAYROLL', 'REVERSE'),
    ('FNF_SETTLEMENTS', 'READ'), ('FNF_SETTLEMENTS', 'CREATE'), ('FNF_SETTLEMENTS', 'WRITE'), ('FNF_SETTLEMENTS', 'UPDATE'), ('FNF_SETTLEMENTS', 'DELETE'), ('FNF_SETTLEMENTS', 'APPROVE'),
    ('PAYSLIPS', 'READ'), ('PAYSLIPS', 'CREATE'), ('PAYSLIPS', 'WRITE'), ('PAYSLIPS', 'UPDATE'), ('PAYSLIPS', 'DELETE'),
    ('ESS', 'READ'), ('ESS', 'CREATE'), ('ESS', 'WRITE'), ('ESS', 'UPDATE'), ('ESS', 'DELETE'), ('ESS', 'SUBMIT_APPROVAL'), ('ESS', 'APPROVE'),
    ('WORKFORCE', 'READ'), ('WORKFORCE', 'CREATE'), ('WORKFORCE', 'WRITE'), ('WORKFORCE', 'UPDATE'), ('WORKFORCE', 'DELETE'),
    ('HR_REPORTS', 'READ'), ('HR_REPORTS', 'EXPORT'),
    ('HR_AUDIT_LOGS', 'READ')
) AS v(feature_code, action)
  ON UPPER(f.code) = UPPER(v.feature_code)
WHERE NOT EXISTS (
    SELECT 1 FROM feature_permission fp
    WHERE fp.feature_id = f.id AND UPPER(fp.action) = UPPER(v.action)
);

-- 3. Grant all active HR permissions to OWNER, ADMIN, HR_ADMIN, and HR_MANAGER roles
INSERT INTO role_permission (role_id, feature_permission_id, created_at, updated_at)
SELECT r.id, fp.id, NOW(), NOW()
FROM role r
CROSS JOIN feature_permission fp
JOIN feature f ON f.id = fp.feature_id
WHERE UPPER(r.name) IN ('OWNER', 'ADMIN', 'HR_ADMIN', 'HR_MANAGER')
  AND fp.active = TRUE
  AND f.active = TRUE
  AND UPPER(f.module_name) IN ('HR', 'HRMS', 'HUMAN_RESOURCES')
ON CONFLICT (role_id, feature_permission_id) DO NOTHING;

-- 4. Grant all active HR permissions to OWNER and HR_MANAGER system role templates (if present)
INSERT INTO system_role_template_permission (id, system_role_template_id, permission_id)
SELECT gen_random_uuid(), t.id, fp.id
FROM system_role_template t
CROSS JOIN feature_permission fp
JOIN feature f ON f.id = fp.feature_id
WHERE UPPER(t.template_key) IN ('OWNER', 'HR_MANAGER', 'HR_ADMIN')
  AND fp.active = TRUE
  AND f.active = TRUE
  AND UPPER(f.module_name) IN ('HR', 'HRMS', 'HUMAN_RESOURCES')
ON CONFLICT (system_role_template_id, permission_id) DO NOTHING;
