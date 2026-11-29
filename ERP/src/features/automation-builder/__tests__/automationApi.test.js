import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import automationApi from '../api/automationApi.js';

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
});
