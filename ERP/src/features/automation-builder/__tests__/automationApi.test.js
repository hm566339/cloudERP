import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import automationApi, {
  normalizeWorkflowRequestPayload,
  normalizeTriggerExecutionPayload,
  normalizePublishWorkflowPayload,
  normalizeValidationResult,
} from '../api/automationApi.js';

describe('Automation API Client Contract Test Suite', () => {
  it('1. Verifies all required workflow endpoints are exposed', () => {
    assert.equal(typeof automationApi.getWorkflows, 'function');
    assert.equal(typeof automationApi.getWorkflowById, 'function');
    assert.equal(typeof automationApi.createWorkflow, 'function');
    assert.equal(typeof automationApi.saveDraft, 'function');
    assert.equal(typeof automationApi.validateWorkflow, 'function');
    assert.equal(typeof automationApi.publishWorkflow, 'function');
    assert.equal(typeof automationApi.getVersionHistory, 'function');
    assert.equal(typeof automationApi.rollbackToVersion, 'function');
    assert.equal(typeof automationApi.deleteWorkflow, 'function');
  });

  it('2. Verifies all required execution and debugger endpoints are exposed', () => {
    assert.equal(typeof automationApi.triggerExecution, 'function');
    assert.equal(typeof automationApi.getExecutionById, 'function');
    assert.equal(typeof automationApi.getExecutionSteps, 'function');
    assert.equal(typeof automationApi.listExecutions, 'function');
  });

  it('3. Serializes object draftGraph and triggerConfig fields to JSON strings', () => {
    const normalized = normalizeWorkflowRequestPayload({
      name: 'ERP Sales Order Automation',
      triggerType: 'ERP_EVENT',
      triggerConfig: { eventType: 'SALES_ORDER_CREATED' },
      draftGraph: { schemaVersion: '1.0', nodes: [{ id: 't1' }], edges: [] },
    });

    assert.equal(typeof normalized.draftGraph, 'string');
    assert.equal(typeof normalized.triggerConfig, 'string');
    assert.deepEqual(JSON.parse(normalized.draftGraph).nodes, [{ id: 't1' }]);
    assert.equal(JSON.parse(normalized.triggerConfig).eventType, 'SALES_ORDER_CREATED');
  });

  it('4. Normalizes triggerExecution payload into JSON string triggerPayload', () => {
    const normalized = normalizeTriggerExecutionPayload({
      triggerSource: 'MANUAL_TEST',
      payload: { orderId: 'ORD-1001', amount: 75000 },
    });

    assert.equal(normalized.triggerSource, 'MANUAL_TEST');
    assert.equal(typeof normalized.triggerPayload, 'string');
    assert.deepEqual(JSON.parse(normalized.triggerPayload), { orderId: 'ORD-1001', amount: 75000 });
  });

  it('5. Normalizes backend /validate response supporting both valid and isValid flags', () => {
    const backendValidRes = {
      success: true,
      data: {
        valid: true,
        errors: [],
        warnings: [],
        nodeCount: 5,
        edgeCount: 4,
        triggerNodeId: 'trigger_1',
      },
    };
    const normalizedOk = normalizeValidationResult(backendValidRes, ['Orphan warning']);
    assert.equal(normalizedOk.isValid, true);
    assert.equal(normalizedOk.nodeCount, 5);
    assert.equal(normalizedOk.edgeCount, 4);
    assert.deepEqual(normalizedOk.warnings, ['Orphan warning']);

    const backendFailRes = {
      valid: false,
      errors: ['Cycle detected between node_1 and node_2'],
    };
    const normalizedFail = normalizeValidationResult(backendFailRes);
    assert.equal(normalizedFail.isValid, false);
    assert.deepEqual(normalizedFail.errors, ['Cycle detected between node_1 and node_2']);
  });

  it('6. Normalizes publishWorkflow payload with explicit non-null boolean activateImmediately', () => {
    const defaultPayload = normalizePublishWorkflowPayload({ changeSummary: 'Production release' });
    assert.equal(defaultPayload.changeSummary, 'Production release');
    assert.equal(defaultPayload.activateImmediately, true);

    const nullActivatePayload = normalizePublishWorkflowPayload({
      changeSummary: 'Production release',
      activateImmediately: null,
    });
    assert.equal(nullActivatePayload.activateImmediately, true);

    const explicitFalsePayload = normalizePublishWorkflowPayload({
      changeSummary: 'Stage release',
      activateImmediately: false,
    });
    assert.equal(explicitFalsePayload.activateImmediately, false);
  });

  it('7. Exposes SystemAdmin global default workflow template and toggle endpoints', () => {
    assert.equal(typeof automationApi.toggleWorkflowActive, 'function');
    assert.equal(typeof automationApi.getAdminTemplates, 'function');
    assert.equal(typeof automationApi.getAdminTemplateById, 'function');
    assert.equal(typeof automationApi.createAdminTemplate, 'function');
    assert.equal(typeof automationApi.updateAdminTemplate, 'function');
    assert.equal(typeof automationApi.toggleAdminTemplateActive, 'function');
    assert.equal(typeof automationApi.deleteAdminTemplate, 'function');
    assert.equal(typeof automationApi.syncAllAdminTemplates, 'function');
    assert.equal(typeof automationApi.getAdminTemplateFolders, 'function');
    assert.equal(typeof automationApi.getAdminTemplateFolderTree, 'function');
    assert.equal(typeof automationApi.createAdminTemplateFolder, 'function');
    assert.equal(typeof automationApi.updateAdminTemplateFolder, 'function');
    assert.equal(typeof automationApi.deleteAdminTemplateFolder, 'function');
  });
});
