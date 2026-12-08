import { useAppSelector } from '../../../app/hooks';
import {
  hasPermission,
  isOwnerUser,
  isSystemAdminUser,
} from '../../../utils/moduleNormalization';

/**
 * Custom hook providing SSO and RBAC permission checks for HR & Payroll modules.
 * Aligns with hrms-service application-sso-auth.yml & ERP_System FeatureBootstrap codes.
 */
export function useHrPermissions() {
  const authState = useAppSelector((state) => state.auth || state);

  const isOwner = isOwnerUser(authState);
  const isSysAdmin = isSystemAdminUser(authState);

  const hasHrManage =
    isSysAdmin ||
    isOwner ||
    hasPermission(authState, 'HR', 'MANAGE', 'HR') ||
    hasPermission(authState, 'HR:MANAGE');

  const can = (featureCode, action) => {
    if (isSysAdmin || isOwner || hasHrManage) return true;
    return hasPermission(authState, featureCode, action, 'HR');
  };

  const crudFor = (featureCode, legacyAlias) => {
    const check = (action) => can(featureCode, action) || (legacyAlias ? can(legacyAlias, action) : false);
    return {
      canRead: check('READ'),
      canCreate: check('CREATE'),
      canUpdate: check('UPDATE'),
      canDelete: check('DELETE'),
      canSubmit: check('SUBMIT_APPROVAL') || check('UPDATE'),
      canApprove: check('APPROVE'),
    };
  };

  const payrollBase = crudFor('PAYROLL', 'HR_PAYROLL');

  return {
    isOwner,
    isSysAdmin,
    hasHrManage,
    can,
    org: crudFor('HR_ORG'),
    employees: crudFor('EMPLOYEES', 'HR_EMPLOYEES'),
    ess: crudFor('ESS', 'HR_ESS'),
    attendance: crudFor('ATTENDANCE', 'HR_ATTENDANCE'),
    faceBiometric: crudFor('FACE_BIOMETRIC', 'HR_ATTENDANCE'),
    leave: crudFor('LEAVE', 'HR_LEAVE'),
    holidays: crudFor('HOLIDAYS', 'HR_LEAVE'),
    payroll: {
      ...payrollBase,
      canCalculate: payrollBase.canUpdate,
      canFinalize: payrollBase.canApprove,
      canPostAccounting: can('PAYROLL', 'POST') || payrollBase.canApprove || payrollBase.canUpdate,
      canReverseAccounting: can('PAYROLL', 'REVERSE') || payrollBase.canApprove || payrollBase.canUpdate,
    },
    payslips: {
      ...crudFor('PAYSLIPS', 'PAYROLL'),
      canSendEmail: can('PAYSLIPS', 'CREATE') || can('PAYSLIPS', 'WRITE') || payrollBase.canUpdate,
    },
    workforce: crudFor('WORKFORCE', 'HR_WORKFORCE'),
    settings: crudFor('HR_ORG', 'HR_SETTINGS'),
    reports: {
      canRead: can('HR_REPORTS', 'READ'),
      canExport: can('HR_REPORTS', 'EXPORT'),
    },
    auditLogs: {
      canRead: can('HR_AUDIT_LOGS', 'READ'),
    },
  };
}

export default useHrPermissions;
