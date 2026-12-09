import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import {
  DEFAULT_WORKFLOW_FOLDERS,
  inferWorkflowFolder,
  groupWorkflowsByFolder,
  getWorkflowFolderOverrides,
  setWorkflowFolderOverride,
  getCustomFolders,
  addCustomFolder,
  getCollapsedFolders,
  setFolderCollapsed,
  getFolderOptionsForCompany,
  isDeletableCustomFolder,
  deleteCustomFolder,
} from '../utils/workflowFolders.js';

describe('Automation Studio Folder Grouping & Tenant Isolation Test Suite', () => {
  const sampleWorkflows = [
    {
      id: 'wf-q1',
      name: 'ERP Quotation Approval & PI Flow',
      status: 'ACTIVE',
      triggerType: 'ERP_EVENT',
      triggerConfig: JSON.stringify({ eventName: 'QUOTATION_CREATED' }),
    },
    {
      id: 'wf-q2',
      name: 'ERP Quotation Approved -> Auto Transfer to PI',
      status: 'ACTIVE',
      triggerType: 'ERP_EVENT',
      triggerConfig: JSON.stringify({ eventName: 'QUOTATION_APPROVED' }),
    },
    {
      id: 'wf-p1',
      name: 'High-Value Purchase Order Approval',
      status: 'ACTIVE',
      triggerType: 'ERP_EVENT',
      triggerConfig: JSON.stringify({ eventName: 'PURCHASE_ORDER_CREATED' }),
    },
    {
      id: 'wf-e1',
      name: 'Expense Claim Threshold Check',
      status: 'DRAFT',
      triggerType: 'ERP_EVENT',
      triggerConfig: JSON.stringify({ eventName: 'EXPENSE_REQUEST_SUBMITTED' }),
    },
    {
      id: 'wf-c1',
      name: 'Lead Capture Sync',
      status: 'INACTIVE',
      triggerType: 'ERP_EVENT',
      triggerConfig: JSON.stringify({ eventName: 'CRM_LEAD_CREATED' }),
    },
    {
      id: 'wf-g1',
      name: 'Nightly Webhook Ping',
      status: 'ACTIVE',
      triggerType: 'WEBHOOK',
      triggerConfig: JSON.stringify({}),
    },
  ];

  it('1. Automatically infers and groups Sales, Purchase, Expenses, CRM, and General folders', () => {
    assert.deepEqual(DEFAULT_WORKFLOW_FOLDERS, ['Sales', 'Purchase', 'Expenses', 'Account', 'GST', 'Inventory', 'Manufacturing', 'CRM', 'HR & Payroll', 'General']);

    assert.equal(inferWorkflowFolder(sampleWorkflows[0]), 'Sales');
    assert.equal(inferWorkflowFolder(sampleWorkflows[1]), 'Sales');
    assert.equal(inferWorkflowFolder(sampleWorkflows[2]), 'Purchase');
    assert.equal(inferWorkflowFolder(sampleWorkflows[3]), 'Expenses');
    assert.equal(inferWorkflowFolder(sampleWorkflows[4]), 'CRM');
    assert.equal(inferWorkflowFolder(sampleWorkflows[5]), 'General');
    assert.equal(
      inferWorkflowFolder({ id: 'wf-acc', name: 'Credit Note Approval', triggerConfig: JSON.stringify({ eventName: 'CREDIT_NOTE_CREATED' }) }),
      'Account'
    );
    assert.equal(
      inferWorkflowFolder({ id: 'wf-explicit', name: 'Generic', folderName: 'Sales' }),
      'Sales'
    );
    assert.equal(
      inferWorkflowFolder({ id: 'wf-hr-1', name: 'Leave Request Submitted', triggerConfig: JSON.stringify({ eventName: 'HR_LEAVE_REQUESTED' }) }),
      'HR & Payroll'
    );
    assert.equal(
      inferWorkflowFolder({ id: 'wf-hr-2', name: 'Payroll Finalized', templateKey: 'HR_PAYROLL_FINALIZED', triggerConfig: JSON.stringify({ eventName: 'HR_PAYROLL_FINALIZED' }) }),
      'HR & Payroll'
    );

    const groups = groupWorkflowsByFolder(sampleWorkflows);
    assert.deepEqual(
      groups.map((g) => ({ folder: g.folder, count: g.workflows.length })),
      [
        { folder: 'Sales', count: 2 },
        { folder: 'Purchase', count: 1 },
        { folder: 'Expenses', count: 1 },
        { folder: 'CRM', count: 1 },
        { folder: 'General', count: 1 },
      ]
    );
  });

  it('2. Supports filtering by status/search inside folders and moving workflows to custom folders', () => {
    const activeOnly = sampleWorkflows.filter((w) => w.status === 'ACTIVE');
    const activeGroups = groupWorkflowsByFolder(activeOnly);
    assert.deepEqual(
      activeGroups.map((g) => g.folder),
      ['Sales', 'Purchase', 'General']
    );

    const companyId = 'f29bed4e-9fa0-49c2-8921-a525834e99e9';
    addCustomFolder(companyId, 'Inventory & Logistics');
    const options = getFolderOptionsForCompany(companyId);
    assert.ok(options.includes('Inventory & Logistics'));

    const overrides = setWorkflowFolderOverride(companyId, 'wf-g1', 'Inventory & Logistics');
    const customGroups = groupWorkflowsByFolder(sampleWorkflows, {
      folderOverrides: overrides,
      customFolders: getCustomFolders(companyId),
    });
    const customBucket = customGroups.find((g) => g.folder === 'Inventory & Logistics');
    assert.ok(customBucket);
    assert.equal(customBucket.workflows.length, 1);
    assert.equal(customBucket.workflows[0].id, 'wf-g1');
  });

  it('3. Isolates folder overrides, custom folders, and collapsed states strictly per companyId', () => {
    const kaseraId = 'f29bed4e-9fa0-49c2-8921-a525834e99e9';
    const otherId = '22222222-2222-2222-2222-222222222222';

    setWorkflowFolderOverride(kaseraId, 'wf-1', 'Sales');
    addCustomFolder(kaseraId, 'Kasera Ops');
    setFolderCollapsed(kaseraId, 'Sales', true);

    setWorkflowFolderOverride(otherId, 'wf-1', 'Purchase');
    setFolderCollapsed(otherId, 'Sales', false);

    assert.equal(getWorkflowFolderOverrides(kaseraId)['wf-1'], 'Sales');
    assert.equal(getWorkflowFolderOverrides(otherId)['wf-1'], 'Purchase');

    assert.ok(getCustomFolders(kaseraId).includes('Kasera Ops'));
    assert.equal(getCustomFolders(otherId).includes('Kasera Ops'), false);

    assert.equal(getCollapsedFolders(kaseraId).Sales, true);
    assert.equal(getCollapsedFolders(otherId).Sales, false);
  });

  it('4. Deletes a custom folder safely, reassigns its workflows to General, and protects built-in folders', () => {
    const kaseraId = 'f29bed4e-9fa0-49c2-8921-a525834e99e9';
    const otherId = '22222222-2222-2222-2222-222222222222';

    DEFAULT_WORKFLOW_FOLDERS.forEach((core) => {
      assert.equal(isDeletableCustomFolder(core), false, `${core} must be protected from deletion`);
    });
    assert.equal(isDeletableCustomFolder('Custom Temp'), true);

    addCustomFolder(kaseraId, 'Custom Temp');
    addCustomFolder(otherId, 'Custom Temp');
    setWorkflowFolderOverride(kaseraId, 'wf-q1', 'Custom Temp');
    setWorkflowFolderOverride(otherId, 'wf-q1', 'Custom Temp');
    setFolderCollapsed(kaseraId, 'Custom Temp', true);

    const res = deleteCustomFolder(kaseraId, 'Custom Temp');
    assert.equal(res.customFolders.includes('Custom Temp'), false);
    assert.equal(res.folderOverrides['wf-q1'], 'General');
    assert.equal(res.collapsedFolders['Custom Temp'], undefined);

    // Other tenant's custom folder and assignment remain untouched
    assert.ok(getCustomFolders(otherId).includes('Custom Temp'));
    assert.equal(getWorkflowFolderOverrides(otherId)['wf-q1'], 'Custom Temp');
  });
});
