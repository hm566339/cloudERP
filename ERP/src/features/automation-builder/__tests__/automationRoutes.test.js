import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import PATHS from '../../../routes/paths.js';
import { CANONICAL_MODULES } from '../../../utils/moduleNormalization.js';
import {
  getModuleNavigationBlueprint,
  hasPermission,
} from '../../../layouts/dynamicSidebarConfig.js';

describe('Automation Builder Routing & Authorization Test Suite', () => {
  it('1. Verifies PATHS.AUTOMATION routes are properly defined', () => {
    assert.ok(PATHS.AUTOMATION, 'PATHS.AUTOMATION must exist');
    assert.equal(PATHS.AUTOMATION.ROOT, '/automation');
    assert.equal(PATHS.AUTOMATION.WORKFLOWS, '/automation/workflows');
    assert.equal(PATHS.AUTOMATION.WORKFLOW_DETAIL('wf-101'), '/automation/workflows/wf-101');
    assert.equal(PATHS.AUTOMATION.WORKFLOW_DETAIL(), '/automation/workflows/:workflowId');
    assert.equal(PATHS.AUTOMATION.EXECUTIONS, '/automation/executions');
    assert.equal(PATHS.AUTOMATION.EXECUTION_DETAIL('exec-202'), '/automation/executions/exec-202');
    assert.equal(PATHS.AUTOMATION.EXECUTION_DETAIL(), '/automation/executions/:executionId');
    assert.equal(PATHS.AUTOMATION.BUILDER('wf-101'), '/automation/wf-101');
    assert.equal(PATHS.AUTOMATION.BUILDER(), '/automation/:id');
  });

  it('2. Verifies module blueprint generates Automation Builder item for Workflow module', () => {
    const authContext = {
      user: { role: 'system_admin', email: 'admin@mark2.in' },
      activeCompanyId: 'comp-101',
      currentCompany: { id: 'comp-101', name: 'Mark2 Corp' },
      modules: [{ name: 'WORKFLOW', active: true }],
      permissions: ['WORKFLOW_DEFINITIONS:READ', 'WORKFLOW:READ', 'WORKFLOW_DEFINITIONS:CREATE'],
    };

    const items = getModuleNavigationBlueprint(CANONICAL_MODULES.WORKFLOW, '', authContext);
    assert.ok(Array.isArray(items) && items.length > 0, 'Workflow blueprint must return items');

    const automationItem = items.find((c) => c.id === 'workflow-automation-builder');
    assert.ok(automationItem, 'Automation Builder item must be present in Workflow navigation blueprint');
    assert.equal(automationItem.path, '/automation');
    assert.equal(automationItem.featureCode, 'WORKFLOW_DEFINITIONS');
    assert.equal(automationItem.action, 'READ');
  });

  it('3. Verifies authorization checks: permission required to read workflow definitions', () => {
    const authorizedContext = {
      user: { role: 'admin' },
      modules: [{ name: 'WORKFLOW', active: true }],
      permissions: ['WORKFLOW_DEFINITIONS:READ'],
    };

    const unauthorizedContext = {
      user: { role: 'viewer' },
      modules: [{ name: 'WORKFLOW', active: true }],
      permissions: ['SOME_OTHER_PERMISSION:READ'],
    };

    const isAuthorized = hasPermission(
      authorizedContext,
      'WORKFLOW_DEFINITIONS',
      'READ',
      CANONICAL_MODULES.WORKFLOW
    );
    assert.equal(isAuthorized, true, 'User with WORKFLOW_DEFINITIONS:READ must be authorized');

    const isUnauthorized = hasPermission(
      unauthorizedContext,
      'WORKFLOW_DEFINITIONS',
      'READ',
      CANONICAL_MODULES.WORKFLOW
    );
    assert.equal(isUnauthorized, false, 'User without WORKFLOW_DEFINITIONS:READ must NOT be authorized');
  });
});
