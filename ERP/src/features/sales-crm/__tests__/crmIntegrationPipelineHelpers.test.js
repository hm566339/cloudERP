import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  DEFAULT_CRM_SYSTEM_WORKFLOWS,
  extractActiveCrmWorkflows,
  buildIntegrationRoutingSummary,
} from '../utils/crmIntegrationPipelineHelpers.js';

describe('CRM Integration Pipeline & Routing Helpers', () => {
  it('exposes the 4 System Default CRM workflows for the Integrations banner', () => {
    assert.equal(DEFAULT_CRM_SYSTEM_WORKFLOWS.length, 4);
    const keys = DEFAULT_CRM_SYSTEM_WORKFLOWS.map((w) => w.templateKey);
    assert.deepEqual(keys, [
      'CRM_NEW_LEAD_INSTANT_FOLLOWUP',
      'CRM_HOT_LEAD_PRIORITY_ALERT',
      'CRM_INBOUND_CHANNEL_LEAD_INTAKE',
      'CRM_INTEGRATION_SYNC_FAILURE_ALERT',
    ]);
  });

  it('extractActiveCrmWorkflows filters CRM folder and templateKey workflows from wrapped responses', () => {
    const res = {
      data: {
        content: [
          { id: '1', folderName: 'CRM', templateKey: 'CRM_NEW_LEAD_INSTANT_FOLLOWUP' },
          { id: '2', folderName: 'Purchase', templateKey: 'PURCHASE_ORDER_APPROVAL' },
          { id: '3', folderName: 'Sales', templateKey: 'CRM_INTEGRATION_SYNC_FAILURE_ALERT' },
        ],
      },
    };
    const filtered = extractActiveCrmWorkflows(res);
    assert.equal(filtered.length, 2);
    assert.deepEqual(
      filtered.map((w) => w.id),
      ['1', '3']
    );
  });

  it('buildIntegrationRoutingSummary binds assigned pool or default pool and active workflow badge', () => {
    const pools = [
      { id: 'pool-default', poolName: 'Default Inbound Sales Pool', isDefault: true },
      { id: 'pool-ent', poolName: 'Enterprise Sales Pool', isDefault: false },
    ];
    const activeCrmWorkflows = [{ id: 'wf-1', folderName: 'CRM' }];

    const defaultSummary = buildIntegrationRoutingSummary(
      { routingConfig: { autoQualify: true } },
      pools,
      [],
      activeCrmWorkflows
    );
    assert.equal(defaultSummary.poolLabel, 'Default Inbound Sales Pool');
    assert.equal(defaultSummary.workflowBadge, 'Active • Auto-Task & Alert');
    assert.equal(defaultSummary.autoQualify, true);

    const explicitSummary = buildIntegrationRoutingSummary(
      { routingConfig: { poolId: 'pool-ent', autoQualify: false } },
      pools,
      [],
      []
    );
    assert.equal(explicitSummary.poolLabel, 'Enterprise Sales Pool');
    assert.equal(explicitSummary.workflowBadge, 'CRM_LEAD_CREATED');
    assert.equal(explicitSummary.autoQualify, false);
  });
});
