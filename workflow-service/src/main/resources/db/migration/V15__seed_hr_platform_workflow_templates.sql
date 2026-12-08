-- =============================================================================
-- Migration: V15__seed_hr_platform_workflow_templates.sql
-- Description: Seed platform-level workflow templates for Mark2 Cloud ERP HRMS
--              (LEAVE_APPLICATION, ATTENDANCE_CORRECTION, SALARY_ADVANCE,
--               PAYROLL_RUN, HR_REQUEST).
-- =============================================================================

INSERT INTO platform_workflow_template (
    id, template_code, template_name, module_name, document_type, description,
    version, is_active, is_default, is_approval_required, email_notifications,
    created_by_username, updated_by_username
)
SELECT
    v.id::uuid, v.code, v.name, 'HR', v.doc_type, v.descr,
    1, TRUE, TRUE, TRUE, TRUE, 'system-seed', 'system-seed'
FROM (VALUES
    ('20000000-0000-0000-0000-000000000001', 'HR_LEAVE_APPLICATION_DEFAULT', 'Leave Application Approval', 'LEAVE_APPLICATION', 'Default approval workflow for employee leave applications'),
    ('20000000-0000-0000-0000-000000000002', 'HR_ATTENDANCE_CORRECTION_DEFAULT', 'Attendance Correction Approval', 'ATTENDANCE_CORRECTION', 'Default approval workflow for attendance regularization requests'),
    ('20000000-0000-0000-0000-000000000003', 'HR_SALARY_ADVANCE_DEFAULT', 'Salary Advance Approval', 'SALARY_ADVANCE', 'Default approval workflow for employee salary advances'),
    ('20000000-0000-0000-0000-000000000004', 'HR_PAYROLL_RUN_DEFAULT', 'Payroll Run Approval', 'PAYROLL_RUN', 'Default approval workflow for monthly payroll runs'),
    ('20000000-0000-0000-0000-000000000005', 'HR_REQUEST_DEFAULT', 'HR Helpdesk Request Approval', 'HR_REQUEST', 'Default approval workflow for employee self-service HR requests')
) AS v(id, code, name, doc_type, descr)
WHERE NOT EXISTS (
    SELECT 1 FROM platform_workflow_template t
    WHERE t.template_code = v.code AND t.version = 1 AND t.is_deleted = FALSE
);

INSERT INTO platform_workflow_template_stage (
    id, template_id, stage_code, stage_name, stage_order, sequence_no,
    execution_type, minimum_approvals_required, rejection_action,
    is_mandatory, is_active, created_by_username, updated_by_username
)
SELECT
    s.stage_id::uuid, s.tpl_id::uuid, 'HR_MANAGER_APPROVAL', s.stage_name, 1, 1,
    'SEQUENTIAL', 1, 'REJECT_DOCUMENT', TRUE, TRUE, 'system-seed', 'system-seed'
FROM (VALUES
    ('21000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 'Manager / HR Leave Approval'),
    ('21000000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000002', 'Manager Attendance Regularization Approval'),
    ('21000000-0000-0000-0000-000000000003', '20000000-0000-0000-0000-000000000003', 'HR & Finance Salary Advance Approval'),
    ('21000000-0000-0000-0000-000000000004', '20000000-0000-0000-0000-000000000004', 'Payroll & Finance Final Approval'),
    ('21000000-0000-0000-0000-000000000005', '20000000-0000-0000-0000-000000000005', 'HR Request Approval')
) AS s(stage_id, tpl_id, stage_name)
WHERE NOT EXISTS (
    SELECT 1 FROM platform_workflow_template_stage st
    WHERE st.template_id = s.tpl_id::uuid AND st.sequence_no = 1 AND st.is_deleted = FALSE
);

INSERT INTO platform_workflow_template_approver (
    id, stage_id, approver_type, role_name, approval_order, is_required, can_delegate,
    created_by_username, updated_by_username
)
SELECT
    a.app_id::uuid, a.stage_id::uuid, 'ROLE', a.role_name, 1, TRUE, TRUE,
    'system-seed', 'system-seed'
FROM (VALUES
    ('22000000-0000-0000-0000-000000000001', '21000000-0000-0000-0000-000000000001', 'HR_MANAGER'),
    ('22000000-0000-0000-0000-000000000002', '21000000-0000-0000-0000-000000000002', 'HR_MANAGER'),
    ('22000000-0000-0000-0000-000000000003', '21000000-0000-0000-0000-000000000003', 'PAYROLL_ADMIN'),
    ('22000000-0000-0000-0000-000000000004', '21000000-0000-0000-0000-000000000004', 'PAYROLL_ADMIN'),
    ('22000000-0000-0000-0000-000000000005', '21000000-0000-0000-0000-000000000005', 'HR_MANAGER')
) AS a(app_id, stage_id, role_name)
WHERE NOT EXISTS (
    SELECT 1 FROM platform_workflow_template_approver ap
    WHERE ap.stage_id = a.stage_id::uuid AND ap.role_name = a.role_name AND ap.is_deleted = FALSE
);
