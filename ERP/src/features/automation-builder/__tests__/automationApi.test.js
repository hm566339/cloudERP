import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import automationApi, {
  normalizeWorkflowRequestPayload,
  normalizeTriggerExecutionPayload,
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
});
