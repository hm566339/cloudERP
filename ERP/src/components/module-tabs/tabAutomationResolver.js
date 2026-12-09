import { DOC_TYPE_TO_KEY } from './tabConfig.js';

const safeParseJson = (value) => {
  if (!value) return null;
  if (typeof value === 'object') return value;
  if (typeof value !== 'string') return null;
  try {
    return JSON.parse(value);
  } catch {
    return null;
  }
};

const getNodeType = (node) => {
  if (!node || typeof node !== 'object') return '';
  if (node.type === 'automationNode' && node.data) {
    return String(node.data.nodeType || node.data.type || '').toLowerCase();
  }
  return String(node.nodeType || node.type || '').toLowerCase();
};

const getNodeConfig = (node) => {
  if (!node || typeof node !== 'object') return {};
  if (node.type === 'automationNode' && node.data) {
    return node.data.configuration || node.data.config || {};
  }
  return node.configuration || node.config || {};
};

/**
 * Maps an automation domain event name (e.g. PURCHASE_REQUISITION_CREATED, rfq.sent)
 * to its corresponding ModuleTabs item key.
 */
export const mapEventNameToTabKey = (eventName) => {
  if (!eventName) return null;
  const upper = String(eventName).trim().toUpperCase().replace(/\./g, '_');

  // Purchase lifecycle
  if (upper.startsWith('PURCHASE_REQUISITION_') || upper.startsWith('REQUISITION_') || upper.startsWith('PR_')) {
    return 'requisitions';
  }
  if (upper.startsWith('RFQ_')) return 'rfqs';
  if (upper.startsWith('SUPPLIER_QUOTE_') || upper.startsWith('SUPPLIER_QUOTATION_')) {
    return 'supplier-quotes';
  }
  if (upper.startsWith('PURCHASE_ORDER_') || upper.startsWith('PO_')) return 'purchase-orders';
  if (upper.startsWith('GOODS_RECEIPT_') || upper.startsWith('GRN_')) return 'goods-receipts';
  if (upper.startsWith('PURCHASE_INVOICE_') || upper.startsWith('AP_INVOICE_')) {
    return 'purchase-invoices';
  }
  if (
    upper.startsWith('AP_PAYMENT_') ||
    upper.startsWith('VENDOR_PAYMENT_') ||
    upper === 'PAYMENT_CREATED' ||
    upper === 'PAYMENT_POSTED'
  ) {
    return 'payments';
  }

  // Sales lifecycle
  if (upper.startsWith('QUOTATION_')) return 'quotations';
  if (upper.startsWith('PROFORMA_') || upper.startsWith('PI_')) return 'proforma';
  if (upper.startsWith('SALES_ORDER_')) return 'orders';
  if (upper.startsWith('DELIVERY_CHALLAN_')) return 'delivery-challans';
  if (upper.startsWith('SALES_INVOICE_')) return 'sales-invoices';
  if (upper === 'PAYMENT_RECEIVED' || upper.startsWith('RECEIPT_')) return 'receipt-vouchers';

  // Expenses lifecycle
  if (upper.startsWith('EXPENSE_REQUEST_')) return 'requests';
  if (upper.startsWith('REIMBURSEMENT_')) return 'reimbursements';
  if (upper.startsWith('EXPENSE_')) return 'expenses';

  // Accounting
  if (upper.startsWith('JOURNAL_')) return 'journal';
  if (upper.startsWith('CREDIT_NOTE_')) return 'credit-notes';
  if (upper.startsWith('DEBIT_NOTE_')) return 'debit-notes';

  // Inventory
  if (upper.startsWith('OPENING_STOCK_')) return 'opening-stock';
  if (upper.startsWith('STOCK_RESERVATION_')) return 'stock-reservations';
  if (upper.startsWith('STOCK_TRANSFER_')) return 'stock-transfers';
  if (upper.startsWith('STOCK_ADJUSTMENT_')) return 'stock-adjustments';
  if (upper.startsWith('STOCK_MOVEMENT_')) return 'stock-movements';
  if (upper.startsWith('INVENTORY_POSTING_')) return 'inventory-posting';

  // Sales & CRM
  if (upper.startsWith('LEAD_') || upper.startsWith('CUSTOMER_LEAD_')) return 'leads';
  if (upper.startsWith('OPPORTUNITY_')) return 'opportunities';
  if (upper.startsWith('CRM_TASK_')) return 'tasks';
  if (upper.startsWith('CRM_ACTIVITY_')) return 'activities';
  if (upper.startsWith('CRM_COMMUNICATION_')) return 'communications';
  if (upper.startsWith('CRM_AUTOMATION_')) return 'automation';
  if (upper.startsWith('CRM_ACCOUNT_')) return 'accounts';
  if (upper.startsWith('CRM_CONTACT_')) return 'contacts';

  // Manufacturing lifecycle
  if (upper.startsWith('PRODUCTION_ORDER_')) return 'production-orders';
  if (upper.startsWith('BOM_')) return 'boms';
  if (upper.startsWith('MATERIAL_CONSUMPTION_')) return 'material-consumption';
  if (upper.startsWith('BATCH_QUALITY_') || upper.startsWith('BATCH_')) return 'batches';
  if (upper.startsWith('WORK_CENTER_')) return 'work-centers';
  if (upper.startsWith('JOB_CARD_')) return 'job-cards';
  if (upper.startsWith('WIP_')) return 'wip';

  // HR & Payroll lifecycle
  if (upper === 'HR_PAYROLL_JOURNAL_POSTED') return 'postings';
  if (upper.startsWith('HR_PAYROLL_')) return 'runs';
  if (upper.startsWith('HR_PAYSLIP')) return 'payslips';
  if (upper.startsWith('HR_LEAVE_')) return 'applications';
  if (upper.startsWith('HR_ATTENDANCE_')) return 'records';

  return null;
};

/**
 * Extracts all tab keys touched by an ACTIVE automation workflow (via trigger event
 * or ERP document action/approval nodes).
 */
export const getWorkflowTabKeys = (workflow) => {
  if (!workflow || typeof workflow !== 'object') return [];
  if (workflow.status && String(workflow.status).toUpperCase() !== 'ACTIVE') return [];

  const keys = new Set();
  const triggerCfg = safeParseJson(workflow.triggerConfig) || {};
  const triggerTab = mapEventNameToTabKey(triggerCfg.eventName || triggerCfg.eventType);
  if (triggerTab) keys.add(triggerTab);

  const graph = safeParseJson(workflow.publishedGraph || workflow.draftGraph || workflow.graphJson);
  const nodes = Array.isArray(graph?.nodes) ? graph.nodes : [];

  nodes.forEach((node) => {
    const nodeType = getNodeType(node);
    const cfg = getNodeConfig(node);

    if (nodeType.startsWith('trigger')) {
      const eventTab = mapEventNameToTabKey(cfg.eventName || cfg.eventType);
      if (eventTab) keys.add(eventTab);
      return;
    }

    if (nodeType === 'erp:crm:account:create') {
      keys.add('accounts');
    } else if (nodeType === 'erp:crm:contact:create') {
      keys.add('contacts');
    }

    const docType = String(cfg.documentType || cfg.targetDocumentType || cfg.entityType || '')
      .trim()
      .toUpperCase();
    if (docType && DOC_TYPE_TO_KEY[docType]) {
      keys.add(DOC_TYPE_TO_KEY[docType]);
    }
  });

  return Array.from(keys);
};

/**
 * Aggregates active automation workflows per tab key.
 * Returns { [tabKey]: { count: number, workflows: Array<{ id, name, templateKey }> } }.
 */
export const resolveTabAutomations = (activeWorkflows = []) => {
  if (!Array.isArray(activeWorkflows) || activeWorkflows.length === 0) {
    return {};
  }

  const result = {};
  const seenWorkflowsByTab = new Map();

  activeWorkflows.forEach((workflow) => {
    if (!workflow || typeof workflow !== 'object') return;
    if (workflow.status && String(workflow.status).toUpperCase() !== 'ACTIVE') return;

    const tabKeys = getWorkflowTabKeys(workflow);
    if (tabKeys.length === 0) return;

    const wfId = workflow.id || workflow.templateKey || workflow.name;
    const wfSummary = {
      id: workflow.id || null,
      name: workflow.name || workflow.templateKey || 'Active Automation',
      templateKey: workflow.templateKey || null,
    };

    tabKeys.forEach((tabKey) => {
      if (!seenWorkflowsByTab.has(tabKey)) {
        seenWorkflowsByTab.set(tabKey, new Set());
        result[tabKey] = { count: 0, workflows: [] };
      }
      const seen = seenWorkflowsByTab.get(tabKey);
      if (wfId && seen.has(wfId)) return;
      if (wfId) seen.add(wfId);

      result[tabKey].workflows.push(wfSummary);
      result[tabKey].count = result[tabKey].workflows.length;
    });
  });

  return result;
};
