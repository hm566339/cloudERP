import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';

import { salesTabs } from '../tabConfig.js';
import {
  resolveSalesWorkflowNavigation,
  getCachedModuleTabs,
  setCachedModuleTabs,
  clearModuleTabCache,
} from '../salesWorkflowTabOrdering.js';

describe('Sales Workflow-Driven Sub-Navigation Tab Ordering Test Suite', () => {
  beforeEach(() => {
    clearModuleTabCache();
  });

  it('(a) Omits NEXT badge when no workflow routes from Quotations, and shows NEXT on PI when Quotation -> PI workflow is active', () => {
    const fallbackResult = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      documentFlowTabs: [],
      activeWorkflows: [],
    });

    assert.deepEqual(
      fallbackResult.tabs.map((t) => t.key),
      ['quotations', 'proforma', 'orders', 'delivery-challans', 'sales-invoices', 'receipt-vouchers']
    );
    assert.equal(
      fallbackResult.nextStepByTabKey.quotations,
      undefined,
      'Must NOT show NEXT badge on Proforma Invoices (PI) when no workflow rule routes there'
    );
    assert.equal(fallbackResult.flowMode, 'DEFAULT');

    const notificationOnlyResult = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      documentFlowTabs: [],
      activeWorkflows: [
        {
          id: 'wf-notify-only',
          status: 'ACTIVE',
          triggerConfig: JSON.stringify({ eventName: 'QUOTATION_CREATED' }),
          publishedGraph: JSON.stringify({
            nodes: [
              { id: 't1', nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_CREATED' } },
              { id: 'e1', nodeType: 'connector:email', configuration: { subject: 'New quote' } },
            ],
            edges: [{ id: 'edge-1', source: 't1', target: 'e1' }],
          }),
        },
      ],
    });
    assert.equal(
      notificationOnlyResult.nextStepByTabKey.quotations,
      undefined,
      'Must NOT show NEXT badge on PI when workflow only sends email/notification'
    );

    const piSystemTemplateResult = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      documentFlowTabs: [],
      activeWorkflows: [
        {
          id: 'wf-pi-1',
          status: 'ACTIVE',
          isSystemTemplate: false,
          templateKey: 'QUOTATION_APPROVED_AUTO_PI',
          triggerType: 'ERP_EVENT',
          triggerConfig: JSON.stringify({ eventName: 'QUOTATION_APPROVED' }),
          publishedGraph: JSON.stringify({
            nodes: [
              {
                id: 't1',
                type: 'automationNode',
                data: { nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_APPROVED' } },
              },
              {
                id: 'a1',
                type: 'automationNode',
                data: {
                  nodeType: 'erp:action',
                  configuration: { documentType: 'PROFORMA_INVOICE', actionType: 'CREATE_PROFORMA' },
                },
              },
            ],
            edges: [{ id: 'e1', source: 't1', target: 'a1' }],
          }),
        },
      ],
    });

    assert.deepEqual(
      piSystemTemplateResult.tabs.map((t) => t.key),
      ['quotations', 'proforma', 'orders', 'delivery-challans', 'sales-invoices', 'receipt-vouchers']
    );
    assert.equal(piSystemTemplateResult.nextStepByTabKey.quotations, 'proforma');
    assert.equal(piSystemTemplateResult.flowMode, 'QUOTATION_TO_PI');
  });

  it('(b) Places Sales Invoices immediately after Quotations when custom/active workflow routes Quotation -> Sales Invoice while keeping PI accessible', () => {
    const directInvoiceResult = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      documentFlowTabs: [],
      activeWorkflows: [
        // Seeded PI template also present
        {
          id: 'wf-sys-pi',
          status: 'ACTIVE',
          isSystemTemplate: true,
          templateKey: 'QUOTATION_APPROVED_AUTO_PI',
          triggerConfig: JSON.stringify({ eventName: 'QUOTATION_APPROVED' }),
          publishedGraph: JSON.stringify({
            nodes: [
              { id: 't0', nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_APPROVED' } },
              { id: 'a0', nodeType: 'erp:action', configuration: { documentType: 'PROFORMA_INVOICE' } },
            ],
            edges: [],
          }),
        },
        // Company's custom active workflow routing Quotation -> Sales Invoice
        {
          id: 'wf-custom-inv',
          status: 'ACTIVE',
          isSystemTemplate: false,
          triggerType: 'ERP_EVENT',
          triggerConfig: JSON.stringify({ eventName: 'QUOTATION_APPROVED' }),
          publishedGraph: JSON.stringify({
            nodes: [
              {
                id: 't1',
                type: 'automationNode',
                data: { nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_APPROVED' } },
              },
              {
                id: 'a1',
                type: 'automationNode',
                data: {
                  nodeType: 'erp:account:invoice:create',
                  label: 'Create Sales Invoice',
                  configuration: { documentType: 'SALES_INVOICE' },
                },
              },
            ],
            edges: [{ id: 'e1', source: 't1', target: 'a1' }],
          }),
        },
      ],
    });

    assert.equal(directInvoiceResult.tabs.length, 5, 'Skipped Proforma Invoices (PI) tab must be hidden/removed');
    assert.deepEqual(
      directInvoiceResult.tabs.map((t) => t.key),
      ['quotations', 'sales-invoices', 'orders', 'delivery-challans', 'receipt-vouchers']
    );
    assert.ok(directInvoiceResult.hiddenTabKeys.includes('proforma'));
    assert.equal(directInvoiceResult.nextStepByTabKey.quotations, 'sales-invoices');
    assert.equal(directInvoiceResult.flowMode, 'QUOTATION_TO_INVOICE');
  });

  it('(c) Isolates cached Sales tab ordering and NEXT badge strictly per companyId when switching companies', () => {
    const companyA = '11111111-1111-1111-1111-111111111111';
    const companyB = '22222222-2222-2222-2222-222222222222';
    const companyC = '33333333-3333-3333-3333-333333333333';

    const navA = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      activeWorkflows: [
        {
          id: 'wf-a',
          status: 'ACTIVE',
          triggerConfig: { eventName: 'quotation.approved' },
          draftGraph: {
            nodes: [
              { id: 't1', nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_APPROVED' } },
              { id: 'a1', nodeType: 'erp:account:invoice:create', configuration: { documentType: 'SALES_INVOICE' } },
            ],
            edges: [],
          },
        },
      ],
    });

    const navB = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      activeWorkflows: [
        {
          id: 'wf-b',
          status: 'ACTIVE',
          templateKey: 'QUOTATION_APPROVED_AUTO_PI',
          triggerConfig: { eventName: 'QUOTATION_APPROVED' },
          draftGraph: {
            nodes: [
              { id: 't1', nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_APPROVED' } },
              { id: 'a1', nodeType: 'erp:action', configuration: { documentType: 'PROFORMA_INVOICE' } },
            ],
            edges: [],
          },
        },
      ],
    });

    const navC = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      activeWorkflows: [],
    });

    setCachedModuleTabs(companyA, 'SALES', navA);
    setCachedModuleTabs(companyB, 'SALES', navB);
    setCachedModuleTabs(companyC, 'SALES', navC);

    const cachedA = getCachedModuleTabs(companyA, 'SALES');
    const cachedB = getCachedModuleTabs(companyB, 'SALES');
    const cachedC = getCachedModuleTabs(companyC, 'SALES');

    assert.deepEqual(
      cachedA.tabs.map((t) => t.key),
      ['quotations', 'sales-invoices', 'orders', 'delivery-challans', 'receipt-vouchers']
    );
    assert.ok(cachedA.hiddenTabKeys.includes('proforma'));
    assert.equal(cachedA.nextStepByTabKey.quotations, 'sales-invoices');

    assert.deepEqual(
      cachedB.tabs.map((t) => t.key),
      ['quotations', 'proforma', 'orders', 'delivery-challans', 'sales-invoices', 'receipt-vouchers']
    );
    assert.equal(cachedB.nextStepByTabKey.quotations, 'proforma');

    assert.equal(cachedC.nextStepByTabKey.quotations, undefined);

    // Clearing Company A cache must not affect Company B or C
    clearModuleTabCache(companyA);
    assert.equal(getCachedModuleTabs(companyA, 'SALES'), null);
    assert.ok(getCachedModuleTabs(companyB, 'SALES'));
    assert.ok(getCachedModuleTabs(companyC, 'SALES'));
  });
});
