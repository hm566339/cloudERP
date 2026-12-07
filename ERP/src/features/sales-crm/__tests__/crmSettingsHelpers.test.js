import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  DEFAULT_CRM_SETTINGS,
  normalizeCrmSettingsForm,
  validateCrmSettingsForm,
  buildCrmSettingsPayload,
} from '../utils/crmSettingsHelpers.js';

describe('CRM Operational Settings Form Helpers', () => {
  it('applies expected defaults when settings payload is empty', () => {
    const form = normalizeCrmSettingsForm(null);
    assert.equal(form.quotationValidityDays, 30);
    assert.equal(form.taxDisplayMode, 'EXCLUSIVE');
    assert.equal(form.maxSalesRepDiscountPct, 10);
    assert.equal(form.staleDealThresholdDays, 7);
    assert.equal(form.hotLeadScoreThreshold, 75);
    assert.equal(form.duplicateLeadHandling, 'MERGE_BY_CONTACT');
    assert.equal(form.defaultLeadAssignmentMode, 'ROUND_ROBIN_POOL');
    assert.equal(form.workingTimezone, 'Asia/Kolkata');
    assert.equal(form.activityReminderMinutesBefore, 30);
  });

  it('validates score ranges and positive day/hour thresholds', () => {
    assert.equal(validateCrmSettingsForm(DEFAULT_CRM_SETTINGS), null);

    assert.match(
      validateCrmSettingsForm({ ...DEFAULT_CRM_SETTINGS, leadQualificationScoreThreshold: 105 }),
      /0 and 100/
    );
    assert.match(
      validateCrmSettingsForm({ ...DEFAULT_CRM_SETTINGS, hotLeadScoreThreshold: -1 }),
      /0 and 100/
    );
    assert.match(
      validateCrmSettingsForm({ ...DEFAULT_CRM_SETTINGS, staleDealThresholdDays: 0 }),
      /greater than 0/
    );
    assert.match(
      validateCrmSettingsForm({ ...DEFAULT_CRM_SETTINGS, slaFirstResponseHours: 0 }),
      /greater than 0/
    );
    assert.match(
      validateCrmSettingsForm({ ...DEFAULT_CRM_SETTINGS, activityReminderMinutesBefore: -5 }),
      /cannot be negative/
    );
  });

  it('builds normalized API payload with HH:mm:ss times and autoAssignLeads flag', () => {
    const payload = buildCrmSettingsPayload({
      ...DEFAULT_CRM_SETTINGS,
      baseCurrency: 'usd',
      defaultLeadAssignmentMode: 'ROUND_ROBIN_POOL',
      businessHoursStart: '10:00',
      businessHoursEnd: '19:00',
    });

    assert.equal(payload.baseCurrency, 'USD');
    assert.equal(payload.autoAssignLeads, true);
    assert.equal(payload.businessHoursStart, '10:00:00');
    assert.equal(payload.businessHoursEnd, '19:00:00');
    assert.equal(payload.defaultRoundRobinPoolId, null);
  });
});
