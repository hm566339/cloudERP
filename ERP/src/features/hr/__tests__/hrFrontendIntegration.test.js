import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import PATHS from '../../../routes/paths.js';
import { hrTabs, detectModuleFromTabs } from '../../../components/module-tabs/tabConfig.js';
import {
  getEndpointContract,
  normalizeRequestParams,
  unwrapResponseByContract,
} from '../../../api/common/baseApi.js';

describe('HR & Payroll Frontend Architecture & Integration Suite', () => {
  it('1. PATHS.HR includes all HR & Payroll routes', () => {
    assert.equal(PATHS.HR.ROOT, '/hr');
    assert.equal(PATHS.HR.DASHBOARD, '/hr/dashboard');
    assert.equal(PATHS.HR.ORGANIZATION, '/hr/organization');
    assert.equal(PATHS.HR.EMPLOYEES, '/hr/employees');
    assert.equal(PATHS.HR.EMPLOYEE_PROFILE('emp-1'), '/hr/employees/emp-1');
    assert.equal(PATHS.HR.ESS, '/hr/ess');
    assert.equal(PATHS.HR.ATTENDANCE, '/hr/attendance');
    assert.equal(PATHS.HR.BIOMETRICS, '/hr/biometrics');
    assert.equal(PATHS.HR.LEAVE, '/hr/leave');
    assert.equal(PATHS.HR.PAYROLL, '/hr/payroll');
    assert.equal(PATHS.HR.LOANS_FNF, '/hr/loans-fnf');
    assert.equal(PATHS.HR.SHIFTS, '/hr/shifts');
    assert.equal(PATHS.HR.WORKFORCE, '/hr/workforce');
    assert.equal(PATHS.HR.REPORTS, '/hr/reports');
    assert.equal(PATHS.HR.AUDIT_LOGS, '/hr/audit-logs');
    assert.equal(PATHS.HR.AUDIT, '/hr/audit');
  });

  it('2. /api/hr endpoint contract uses 1-based pagination and Strapi ApiResponse envelope', () => {
    const contract = getEndpointContract('/api/hr/employees');
    assert.equal(contract.prefix, '/api/hr');
    assert.equal(contract.pageBase, 1);
    assert.equal(contract.sizeParam, 'size');
    assert.equal(contract.responseShape, 'API_PAGINATED');

    const normalized = normalizeRequestParams('/api/hr/employees', { page: 0, pageSize: 25 });
    assert.equal(normalized.page, 1);
    assert.equal(normalized.size, 25);
    assert.equal(normalized.pageSize, undefined);
  });

  it('3. unwrapResponseByContract unwraps hrms-service paged ApiResponse cleanly', () => {
    const raw = {
      success: true,
      message: 'Employees retrieved successfully',
      data: [{ id: 'e1', employeeCode: 'EMP-001' }],
      pagination: { page: 1, size: 10, totalElements: 1, totalPages: 1 },
    };
    const unwrapped = unwrapResponseByContract('/api/hr/employees', raw);
    assert.ok(Array.isArray(unwrapped));
    assert.equal(unwrapped.length, 1);
    assert.equal(unwrapped[0].employeeCode, 'EMP-001');
    assert.deepEqual(unwrapped._pageInfo, {
      page: 1,
      size: 10,
      totalElements: 1,
      totalPages: 1,
    });
  });

  it('4. hrTabs covers all HR modules including Reports and Audit Logs and resolves HR', () => {
    assert.ok(Array.isArray(hrTabs) && hrTabs.length >= 11);
    assert.ok(hrTabs.some((t) => t.key === 'hr-reports' && t.path === '/hr/reports'));
    assert.ok(hrTabs.some((t) => t.key === 'hr-audit' && t.path === '/hr/audit-logs'));
    assert.equal(detectModuleFromTabs(hrTabs), 'HR');
  });
});
