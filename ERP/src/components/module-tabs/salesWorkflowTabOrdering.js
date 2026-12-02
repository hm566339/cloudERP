import { DOC_TYPE_TO_KEY } from './tabConfig.js';

const CACHE_TTL_MS = 60_000;
const moduleTabCache = new Map();
export const WORKFLOWS_UPDATED_EVENT = 'erp:workflows-updated';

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

export const extractWorkflowsList = (response) => {
  if (!response) return [];
  if (Array.isArray(response)) return response;
  if (Array.isArray(response.content)) return response.content;
  if (Array.isArray(response.data)) return response.data;
  if (Array.isArray(response.data?.content)) return response.data.content;
  return [];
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

const mapEventNameToSalesStage = (eventName) => {
  if (!eventName) return null;
  const upper = String(eventName).trim().toUpperCase().replace(/\./g, '_');
  if (upper.startsWith('QUOTATION_')) return 'quotations';
  if (upper.startsWith('PROFORMA_') || upper.startsWith('PI_')) return 'proforma';
  if (upper.startsWith('SALES_ORDER_')) return 'orders';
  if (upper.startsWith('DELIVERY_CHALLAN_')) return 'delivery-challans';
  if (upper.startsWith('SALES_INVOICE_')) return 'sales-invoices';
  if (upper === 'PAYMENT_RECEIVED' || upper.startsWith('RECEIPT_')) return 'receipt-vouchers';
  return null;
};

const detectNodeTargetSalesStage = (node) => {
  const nodeType = getNodeType(node);
  const cfg = getNodeConfig(node);
  const docType = String(
    cfg.documentType || cfg.targetDocumentType || cfg.entityType || ''
  ).trim().toUpperCase();
  const actionType = String(cfg.actionType || cfg.action || '').trim().toUpperCase();
  const url = String(cfg.url || cfg.endpoint || '').toLowerCase();
  const label = String(node?.data?.label || node?.label || '').toLowerCase();

  // Explicit documentType mapping
  if (docType === 'QUOTATION') return 'quotations';
  if (docType === 'PROFORMA_INVOICE' || docType === 'PI') return 'proforma';
  if (docType === 'SALES_ORDER') return 'orders';
  if (docType === 'DELIVERY_CHALLAN') return 'delivery-challans';
  if (docType === 'SALES_INVOICE' || docType === 'TAX_INVOICE') return 'sales-invoices';
  if (docType === 'RECEIPT_VOUCHER') return 'receipt-vouchers';

  // Account invoice creation action
  if (nodeType === 'erp:account:invoice:create' || (nodeType === 'erp:action' && actionType.includes('INVOICE'))) {
    if (actionType.includes('PROFORMA') || actionType.includes('PI') || url.includes('proforma')) {
      return 'proforma';
    }
    return 'sales-invoices';
  }

  // Outbound HTTP / ERP actions targeting specific endpoints
  if (url.includes('proforma-invoices') || url.includes('/proforma')) return 'proforma';
  if (url.includes('sales-invoices') || url.includes('generate-invoice') || url.includes('/accounts/transactions/sales')) {
    return 'sales-invoices';
  }
  if (url.includes('sales-orders')) return 'orders';
  if (url.includes('delivery-challans')) return 'delivery-challans';
  if (url.includes('receipt')) return 'receipt-vouchers';

  // Fallback label/action hints for PI vs Sales Invoice creation
  if (actionType.includes('PROFORMA') || label.includes('proforma')) return 'proforma';
  if (label.includes('sales invoice') || label.includes('create invoice')) return 'sales-invoices';

  return null;
};

const inspectWorkflowSalesRouting = (workflow) => {
  if (!workflow || typeof workflow !== 'object') return null;
  if (workflow.status && String(workflow.status).toUpperCase() !== 'ACTIVE') return null;

  const triggerCfg = safeParseJson(workflow.triggerConfig) || {};
  const graph = safeParseJson(workflow.publishedGraph || workflow.draftGraph || workflow.graphJson);
  const nodes = Array.isArray(graph?.nodes) ? graph.nodes : [];

  let sourceStage = mapEventNameToSalesStage(
    triggerCfg.eventName || triggerCfg.eventType
  );
  if (!sourceStage) {
    const triggerNode = nodes.find((n) => getNodeType(n).startsWith('trigger'));
    if (triggerNode) {
      const cfg = getNodeConfig(triggerNode);
      sourceStage = mapEventNameToSalesStage(cfg.eventName || cfg.eventType);
    }
  }

  if (!sourceStage) return null;

  const targets = new Set();
  nodes.forEach((node) => {
    if (getNodeType(node).startsWith('trigger')) return;
    const targetStage = detectNodeTargetSalesStage(node);
    if (targetStage && targetStage !== sourceStage) targets.add(targetStage);
  });

  const isCustom = !workflow.isSystemTemplate && !workflow.systemTemplate;
  return {
    sourceStage,
    targets: Array.from(targets),
    isCustom,
    targetsSalesInvoiceDirectly:
      sourceStage === 'quotations' && targets.has('sales-invoices') && !targets.has('proforma'),
    targetsProforma: sourceStage === 'quotations' && targets.has('proforma'),
  };
};

const applyDocumentFlowOrdering = (defaultTabs, documentFlowTabs) => {
  if (!Array.isArray(documentFlowTabs) || documentFlowTabs.length === 0) {
    return null;
  }

  const tabMap = new Map();
  defaultTabs.forEach((t) => {
    tabMap.set(t.key, t);
  });

  const ordered = [];
  const explicitlyDisabledKeys = new Set();
  documentFlowTabs.forEach((item) => {
    const mappedKey = DOC_TYPE_TO_KEY[item.documentType] || item.key;
    if (item.isActive === false) {
      if (mappedKey) explicitlyDisabledKeys.add(mappedKey);
      return;
    }
    const existing = tabMap.get(mappedKey);
    if (existing) {
      ordered.push({
        ...existing,
        label: item.label || existing.label,
        orderIndex: item.orderIndex,
      });
      tabMap.delete(mappedKey);
    }
  });

  // Preserve any remaining non-disabled tabs so no unconfigured tab is accidentally lost
  tabMap.forEach((v, key) => {
    if (!explicitlyDisabledKeys.has(key)) {
      ordered.push(v);
    }
  });
  return {
    tabs: ordered.length > 0 ? ordered : null,
    explicitlyDisabledKeys,
  };
};

const placeTabAfter = (tabs, tabKeyToMove, afterTabKey) => {
  const afterIdx = tabs.findIndex((t) => t.key === afterTabKey);
  const moveIdx = tabs.findIndex((t) => t.key === tabKeyToMove);
  if (afterIdx === -1 || moveIdx === -1) return tabs;
  if (moveIdx === afterIdx + 1) return tabs;

  const reordered = [...tabs];
  const [movedTab] = reordered.splice(moveIdx, 1);
  const updatedAfterIdx = reordered.findIndex((t) => t.key === afterTabKey);
  reordered.splice(updatedAfterIdx + 1, 0, movedTab);
  return reordered;
};

const buildWorkflowNextStepMap = (routingSignals, docFlowExplicitlyDirect) => {
  const map = {};
  const bySource = new Map();

  routingSignals.forEach((signal) => {
    if (!signal.sourceStage || !Array.isArray(signal.targets) || signal.targets.length === 0) {
      return;
    }
    const list = bySource.get(signal.sourceStage) || [];
    list.push(signal);
    bySource.set(signal.sourceStage, list);
  });

  bySource.forEach((signals, sourceStage) => {
    // Prefer custom company workflows over system default templates
    const customSignals = signals.filter((s) => s.isCustom);
    const effective = customSignals.length > 0 ? customSignals : signals;

    // Prefer explicit downstream routing targets; if custom workflow skips PI, do not mark PI as next
    const allTargets = effective.flatMap((s) => s.targets);
    if (allTargets.length > 0) {
      map[sourceStage] = allTargets[0];
    }
  });

  if (docFlowExplicitlyDirect && !map.quotations) {
    map.quotations = 'sales-invoices';
  }

  return map;
};

/**
 * Resolves Sales sub-navigation tab order and primary next-step cues from
 * company-scoped document flow configuration and active Automation Studio workflows.
 */
export function resolveSalesWorkflowNavigation({
  defaultTabs = [],
  documentFlowTabs = null,
  activeWorkflows = [],
} = {}) {
  if (!Array.isArray(defaultTabs) || defaultTabs.length === 0) {
    return { tabs: [], nextStepByTabKey: {}, hiddenTabKeys: [], flowMode: 'DEFAULT' };
  }

  const flowResult = applyDocumentFlowOrdering(defaultTabs, documentFlowTabs);
  const flowOrdered = flowResult?.tabs || null;
  const hiddenKeys = new Set(flowResult?.explicitlyDisabledKeys || []);
  let resolvedTabs = flowOrdered || [...defaultTabs];
  let flowMode = flowOrdered ? 'DOCUMENT_FLOW' : 'DEFAULT';

  const workflows = extractWorkflowsList(activeWorkflows);
  const routingSignals = workflows
    .map(inspectWorkflowSalesRouting)
    .filter(Boolean);

  const hasCustomDirectInvoice = routingSignals.some((r) => r.isCustom && r.targetsSalesInvoiceDirectly);
  const hasCustomProforma = routingSignals.some((r) => r.isCustom && r.targetsProforma);
  const hasAnyDirectInvoice = routingSignals.some((r) => r.targetsSalesInvoiceDirectly);
  const hasAnyProforma = routingSignals.some((r) => r.targetsProforma);

  const hasDirectOrderFromQuotation = routingSignals.some(
    (r) =>
      r.sourceStage === 'quotations' &&
      r.targets.includes('orders') &&
      !r.targets.includes('proforma') &&
      (r.isCustom || !hasCustomProforma)
  );

  const docFlowInvoiceIdx = flowOrdered ? flowOrdered.findIndex((t) => t.key === 'sales-invoices') : -1;
  const docFlowPiIdx = flowOrdered ? flowOrdered.findIndex((t) => t.key === 'proforma') : -1;
  const docFlowExplicitlyDirect = docFlowInvoiceIdx !== -1 && docFlowPiIdx !== -1 && docFlowInvoiceIdx < docFlowPiIdx;

  // Strict flow-only filtering: when active Sales workflows exist, render ONLY stages present in those flows.
  const presentStages = new Set();
  routingSignals.forEach((signal) => {
    if (signal.sourceStage) presentStages.add(signal.sourceStage);
    if (Array.isArray(signal.targets)) {
      signal.targets.forEach((t) => presentStages.add(t));
    }
  });

  if (presentStages.size > 0) {
    resolvedTabs = resolvedTabs.filter((t) => {
      if (presentStages.has(t.key)) return true;
      hiddenKeys.add(t.key);
      return false;
    });
  }

  // Order visible tabs according to the active workflow transitions
  if (docFlowExplicitlyDirect || hasCustomDirectInvoice || (!hasCustomProforma && hasAnyDirectInvoice && !hasAnyProforma)) {
    if (presentStages.size === 0) {
      hiddenKeys.add('proforma');
      resolvedTabs = resolvedTabs.filter((t) => t.key !== 'proforma');
    }
    resolvedTabs = placeTabAfter(resolvedTabs, 'sales-invoices', 'quotations');
    flowMode = 'QUOTATION_TO_INVOICE';
  } else if (!hasCustomProforma && !hasAnyProforma && hasDirectOrderFromQuotation) {
    if (presentStages.size === 0) {
      hiddenKeys.add('proforma');
      resolvedTabs = resolvedTabs.filter((t) => t.key !== 'proforma');
    }
    resolvedTabs = placeTabAfter(resolvedTabs, 'orders', 'quotations');
    flowMode = 'QUOTATION_TO_ORDER';
  } else if (hasCustomProforma || hasAnyProforma) {
    flowMode = 'QUOTATION_TO_PI';
  } else if (presentStages.size === 1 && presentStages.has('quotations')) {
    flowMode = 'QUOTATION_ONLY';
  }

  const visibleKeySet = new Set(resolvedTabs.map((t) => t.key));
  const rawNextMap = buildWorkflowNextStepMap(routingSignals, docFlowExplicitlyDirect);
  const nextStepByTabKey = {};
  Object.entries(rawNextMap).forEach(([src, dst]) => {
    if (visibleKeySet.has(src) && visibleKeySet.has(dst)) {
      nextStepByTabKey[src] = dst;
    }
  });

  return {
    tabs: resolvedTabs,
    nextStepByTabKey,
    hiddenTabKeys: Array.from(hiddenKeys),
    flowMode,
  };
}

export function getCachedModuleTabs(companyId, moduleName) {
  if (!moduleName) return null;
  const cacheKey = `${companyId || 'default'}::${moduleName}`;
  const entry = moduleTabCache.get(cacheKey);
  if (!entry) return null;
  if (Date.now() - entry.timestamp > CACHE_TTL_MS) {
    moduleTabCache.delete(cacheKey);
    return null;
  }
  return entry.value;
}

export function setCachedModuleTabs(companyId, moduleName, value) {
  if (!moduleName || !value) return;
  const cacheKey = `${companyId || 'default'}::${moduleName}`;
  moduleTabCache.set(cacheKey, {
    timestamp: Date.now(),
    value,
  });
}

export function clearModuleTabCache(companyId) {
  if (!companyId) {
    moduleTabCache.clear();
    return;
  }
  const prefix = `${companyId}::`;
  for (const key of moduleTabCache.keys()) {
    if (key.startsWith(prefix)) {
      moduleTabCache.delete(key);
    }
  }
}

export function invalidateSalesNavigationCache(companyId) {
  clearModuleTabCache(companyId);
  if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function') {
    window.dispatchEvent(
      new CustomEvent(WORKFLOWS_UPDATED_EVENT, { detail: { companyId: companyId || null } })
    );
  }
}
