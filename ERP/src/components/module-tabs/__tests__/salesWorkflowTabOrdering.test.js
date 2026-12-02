import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';

import { salesTabs } from '../tabConfig.js';
import {
  resolveSalesWorkflowNavigation,
  getCachedModuleTabs,
  setCachedModuleTabs,
  clearModuleTabCache,
  invalidateSalesNavigationCache,
} from '../salesWorkflowTabOrdering.js';

describe('Sales Strict Flow-Only Sub-Navigation Tab Filtering Test Suite', () => {
  beforeEach(() => {
    clearModuleTabCache();
  });

  it('(a) Renders ONLY Quotations when active workflows only have Quotation steps (no PI/Invoice/Order steps)', () => {
    const quotationOnlyResult = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      documentFlowTabs: [],
      activeWorkflows: [
        {
          id: 'wf-quote-approval',
          status: 'ACTIVE',
          isSystemTemplate: false,
          templateKey: 'QUOTATION_APPROVAL_AND_PI_FLOW',
          triggerConfig: JSON.stringify({ eventName: 'QUOTATION_CREATED' }),
          publishedGraph: JSON.stringify({
            nodes: [
              { id: 't1', nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_CREATED' } },
              { id: 'a1', nodeType: 'erp:approval:submit', configuration: { documentType: 'QUOTATION' } },
            ],
            edges: [{ id: 'e1', source: 't1', target: 'a1' }],
          }),
        },
        {
          id: 'wf-quote-pi-notify',
          status: 'ACTIVE',
          isSystemTemplate: false,
          templateKey: 'QUOTATION_APPROVED_AUTO_PI',
          triggerConfig: JSON.stringify({ eventName: 'QUOTATION_APPROVED' }),
          publishedGraph: JSON.stringify({
            nodes: [
              { id: 't2', nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_APPROVED' } },
              { id: 'n2', nodeType: 'connector:email', configuration: { subject: 'Quotation unlocked for PI' } },
            ],
            edges: [{ id: 'e2', source: 't2', target: 'n2' }],
          }),
        },
      ],
    });

    assert.deepEqual(
      quotationOnlyResult.tabs.map((t) => t.key),
      ['quotations'],
      'Only Quotations tab must render when no PI/Order/DC/Invoice/Receipt step exists in active workflows'
    );
    assert.deepEqual(
      quotationOnlyResult.hiddenTabKeys,
      ['proforma', 'orders', 'delivery-challans', 'sales-invoices', 'receipt-vouchers']
    );
    assert.equal(quotationOnlyResult.nextStepByTabKey.quotations, undefined);
    assert.equal(quotationOnlyResult.flowMode, 'QUOTATION_ONLY');
  });

  it('(b) Reveals PROFORMA_INVOICE or SALES_INVOICE in flow order only when present in active workflow steps', () => {
    const quoteToPiResult = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      documentFlowTabs: [],
      activeWorkflows: [
        {
          id: 'wf-pi-step',
          status: 'ACTIVE',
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
      quoteToPiResult.tabs.map((t) => t.key),
      ['quotations', 'proforma']
    );
    assert.equal(quoteToPiResult.nextStepByTabKey.quotations, 'proforma');
    assert.equal(quoteToPiResult.flowMode, 'QUOTATION_TO_PI');

    const quoteToInvoiceResult = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      documentFlowTabs: [],
      activeWorkflows: [
        {
          id: 'wf-direct-inv',
          status: 'ACTIVE',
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
                  configuration: { documentType: 'SALES_INVOICE' },
                },
              },
            ],
            edges: [{ id: 'e1', source: 't1', target: 'a1' }],
          }),
        },
      ],
    });

    assert.deepEqual(
      quoteToInvoiceResult.tabs.map((t) => t.key),
      ['quotations', 'sales-invoices']
    );
    assert.ok(quoteToInvoiceResult.hiddenTabKeys.includes('proforma'));
    assert.equal(quoteToInvoiceResult.nextStepByTabKey.quotations, 'sales-invoices');
    assert.equal(quoteToInvoiceResult.flowMode, 'QUOTATION_TO_INVOICE');
  });

  it('(c) Isolates visible flow tabs and NEXT badge per companyId across tenant switches & live invalidation', () => {
    const kaseraId = 'f29bed4e-9fa0-49c2-8921-a525834e99e9';
    const otherCompanyId = '22222222-2222-2222-2222-222222222222';

    const navKasera = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      activeWorkflows: [
        {
          id: 'wf-kasera',
          status: 'ACTIVE',
          triggerConfig: { eventName: 'QUOTATION_CREATED' },
          draftGraph: {
            nodes: [
              { id: 't1', nodeType: 'trigger:event', configuration: { eventType: 'QUOTATION_CREATED' } },
              { id: 'a1', nodeType: 'erp:approval:submit', configuration: { documentType: 'QUOTATION' } },
            ],
            edges: [],
          },
        },
      ],
    });

    const navOther = resolveSalesWorkflowNavigation({
      defaultTabs: salesTabs,
      activeWorkflows: [
        {
          id: 'wf-other',
          status: 'ACTIVE',
          triggerConfig: { eventName: 'QUOTATION_APPROVED' },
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

    setCachedModuleTabs(kaseraId, 'SALES', navKasera);
    setCachedModuleTabs(otherCompanyId, 'SALES', navOther);

    assert.deepEqual(getCachedModuleTabs(kaseraId, 'SALES').tabs.map((t) => t.key), ['quotations']);
    assert.equal(getCachedModuleTabs(kaseraId, 'SALES').nextStepByTabKey.quotations, undefined);

    assert.deepEqual(
      getCachedModuleTabs(otherCompanyId, 'SALES').tabs.map((t) => t.key),
      ['quotations', 'sales-invoices']
    );
    assert.equal(getCachedModuleTabs(otherCompanyId, 'SALES').nextStepByTabKey.quotations, 'sales-invoices');

    // Live invalidation for kasera must clear kasera cache without touching otherCompanyId
    invalidateSalesNavigationCache(kaseraId);
    assert.equal(getCachedModuleTabs(kaseraId, 'SALES'), null);
    assert.ok(getCachedModuleTabs(otherCompanyId, 'SALES'));
  });
});
