import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  ALLOWED_PERMISSION_ACTIONS,
  buildRolePermissionsSyncPayload,
  normalizePermissionAction,
} from '../utils/permissionSyncHelper.js';

describe('Role Permission Sync Payload Normalization', () => {
  it('normalizes casing, whitespace, and known action aliases', () => {
    assert.equal(normalizePermissionAction(' read '), 'READ');
    assert.equal(normalizePermissionAction('view'), 'READ');
    assert.equal(normalizePermissionAction('edit'), 'UPDATE');
    assert.equal(normalizePermissionAction('configure'), 'MANAGE');
    assert.equal(normalizePermissionAction('submit-approval'), 'SUBMIT_APPROVAL');
    assert.equal(normalizePermissionAction(''), '');
  });

  it('keeps valid HR/CRM actions (MANAGE, SUBMIT_APPROVAL, POST, REVERSE, ASSIGN, CONVERT_ORDER)', () => {
    const catalog = [
      { featureCode: 'CRM', action: 'MANAGE' },
      { featureCode: 'CRM_QUOTATIONS', action: 'CONVERT_ORDER' },
      { featureCode: 'PAYROLL', action: 'POST' },
      { featureCode: 'PAYROLL', action: 'REVERSE' },
      { featureCode: 'ATTENDANCE', action: 'SUBMIT_APPROVAL' },
      { featureCode: 'CRM_LEADS', action: 'ASSIGN' },
      { featureCode: 'MANUFACTURING', action: 'RELEASE' },
      { featureCode: 'MFG_PRODUCTION', action: 'RELEASE' },
    ];
    const selected = new Set(['CRM::MANAGE', 'PAYROLL::POST', 'MANUFACTURING::RELEASE']);
    const { payload, skipped } = buildRolePermissionsSyncPayload(catalog, selected);

    assert.equal(skipped.length, 0);
    assert.equal(payload.length, 8);
    assert.deepEqual(payload.find((p) => p.featureCode === 'CRM' && p.action === 'MANAGE'), {
      featureCode: 'CRM',
      action: 'MANAGE',
      enabled: true,
    });
    assert.deepEqual(payload.find((p) => p.featureCode === 'PAYROLL' && p.action === 'REVERSE'), {
      featureCode: 'PAYROLL',
      action: 'REVERSE',
      enabled: false,
    });
  });

  it('filters unsupported/blank actions and deduplicates aliases safely', () => {
    const catalog = [
      { featureCode: 'crm_leads', action: 'view' },
      { featureCode: 'CRM_LEADS', action: 'READ' },
      { featureCode: 'CRM_LEADS', action: 'UNKNOWN_CUSTOM_ACTION' },
      { featureCode: 'CRM_LEADS', action: '   ' },
    ];
    const selected = new Set(['crm_leads::view']);
    const { payload, skipped } = buildRolePermissionsSyncPayload(catalog, selected);

    assert.equal(payload.length, 1);
    assert.deepEqual(payload[0], { featureCode: 'CRM_LEADS', action: 'READ', enabled: true });
    assert.equal(skipped.length, 2);
    assert.equal(skipped[0].action, 'UNKNOWN_CUSTOM_ACTION');
    assert.ok(ALLOWED_PERMISSION_ACTIONS.has('MANAGE'));
  });
});
