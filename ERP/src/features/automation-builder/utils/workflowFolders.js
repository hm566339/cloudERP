export const DEFAULT_WORKFLOW_FOLDERS = ['Sales', 'Purchase', 'Expenses', 'Account', 'GST', 'Inventory', 'Manufacturing', 'CRM', 'HR & Payroll', 'General'];

const memoryStorage = new Map();

const getStorage = () => {
  if (typeof window !== 'undefined' && window.localStorage) {
    return window.localStorage;
  }
  return {
    getItem: (k) => (memoryStorage.has(k) ? memoryStorage.get(k) : null),
    setItem: (k, v) => memoryStorage.set(k, String(v)),
    removeItem: (k) => memoryStorage.delete(k),
  };
};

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

const scopeKey = (companyId, suffix) => `erp_automation_${companyId || 'default'}_${suffix}`;

export function getWorkflowFolderOverrides(companyId) {
  try {
    const raw = getStorage().getItem(scopeKey(companyId, 'folder_overrides'));
    const parsed = safeParseJson(raw);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {};
  } catch {
    return {};
  }
}

export function setWorkflowFolderOverride(companyId, workflowId, folderName) {
  if (!workflowId || !folderName) return getWorkflowFolderOverrides(companyId);
  const current = getWorkflowFolderOverrides(companyId);
  const next = { ...current, [String(workflowId)]: folderName.trim() };
  try {
    getStorage().setItem(scopeKey(companyId, 'folder_overrides'), JSON.stringify(next));
  } catch {
    // ignore storage quota errors
  }
  return next;
}

export function getCustomFolders(companyId) {
  try {
    const raw = getStorage().getItem(scopeKey(companyId, 'custom_folders'));
    const parsed = safeParseJson(raw);
    return Array.isArray(parsed) ? parsed.filter((f) => typeof f === 'string' && f.trim()) : [];
  } catch {
    return [];
  }
}

export function addCustomFolder(companyId, folderName) {
  const trimmed = String(folderName || '').trim();
  if (!trimmed) return getCustomFolders(companyId);
  const existing = getCustomFolders(companyId);
  const alreadyPresent = [...DEFAULT_WORKFLOW_FOLDERS, ...existing].some(
    (f) => f.toLowerCase() === trimmed.toLowerCase()
  );
  if (alreadyPresent) return existing;
  const next = [...existing, trimmed];
  try {
    getStorage().setItem(scopeKey(companyId, 'custom_folders'), JSON.stringify(next));
  } catch {
    // ignore storage quota errors
  }
  return next;
}

export function getCollapsedFolders(companyId) {
  try {
    const raw = getStorage().getItem(scopeKey(companyId, 'collapsed_folders'));
    const parsed = safeParseJson(raw);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {};
  } catch {
    return {};
  }
}

export function setFolderCollapsed(companyId, folderName, collapsed) {
  if (!folderName) return getCollapsedFolders(companyId);
  const current = getCollapsedFolders(companyId);
  const next = { ...current, [folderName]: Boolean(collapsed) };
  try {
    getStorage().setItem(scopeKey(companyId, 'collapsed_folders'), JSON.stringify(next));
  } catch {
    // ignore storage quota errors
  }
  return next;
}

export function getFolderOptionsForCompany(companyId) {
  const custom = getCustomFolders(companyId);
  const seen = new Set(DEFAULT_WORKFLOW_FOLDERS.map((f) => f.toLowerCase()));
  const extras = custom.filter((f) => {
    const lower = f.toLowerCase();
    if (seen.has(lower)) return false;
    seen.add(lower);
    return true;
  });
  return [...DEFAULT_WORKFLOW_FOLDERS, ...extras];
}

export function isDeletableCustomFolder(folderName) {
  if (!folderName || !String(folderName).trim()) return false;
  const lower = String(folderName).trim().toLowerCase();
  return !DEFAULT_WORKFLOW_FOLDERS.some((f) => f.toLowerCase() === lower);
}

/**
 * Deletes a custom folder for the given companyId and safely reassigns
 * any workflows inside it to 'General' without deleting the workflows.
 */
export function deleteCustomFolder(companyId, folderName) {
  const trimmed = String(folderName || '').trim();
  if (!trimmed || !isDeletableCustomFolder(trimmed)) {
    return {
      customFolders: getCustomFolders(companyId),
      folderOverrides: getWorkflowFolderOverrides(companyId),
      collapsedFolders: getCollapsedFolders(companyId),
    };
  }

  const targetLower = trimmed.toLowerCase();

  const nextCustom = getCustomFolders(companyId).filter(
    (f) => f.trim().toLowerCase() !== targetLower
  );

  const currentOverrides = getWorkflowFolderOverrides(companyId);
  const nextOverrides = { ...currentOverrides };
  Object.entries(nextOverrides).forEach(([wfId, assigned]) => {
    if (String(assigned || '').trim().toLowerCase() === targetLower) {
      nextOverrides[wfId] = 'General';
    }
  });

  const currentCollapsed = getCollapsedFolders(companyId);
  const nextCollapsed = { ...currentCollapsed };
  Object.keys(nextCollapsed).forEach((key) => {
    if (key.trim().toLowerCase() === targetLower) {
      delete nextCollapsed[key];
    }
  });

  try {
    getStorage().setItem(scopeKey(companyId, 'custom_folders'), JSON.stringify(nextCustom));
    getStorage().setItem(scopeKey(companyId, 'folder_overrides'), JSON.stringify(nextOverrides));
    getStorage().setItem(scopeKey(companyId, 'collapsed_folders'), JSON.stringify(nextCollapsed));
  } catch {
    // ignore storage errors
  }

  return {
    customFolders: nextCustom,
    folderOverrides: nextOverrides,
    collapsedFolders: nextCollapsed,
  };
}

const classifyTokenToFolder = (token) => {
  if (!token) return null;
  const upper = String(token).trim().toUpperCase().replace(/\./g, '_');
  if (
    upper.startsWith('QUOTATION') ||
    upper.startsWith('PROFORMA') ||
    upper.startsWith('PI_') ||
    upper.startsWith('SALES_') ||
    upper.startsWith('DELIVERY_CHALLAN') ||
    upper.startsWith('RECEIPT_') ||
    upper === 'PAYMENT_RECEIVED' ||
    upper === 'SALES'
  ) {
    return 'Sales';
  }
  if (
    upper.startsWith('PURCHASE') ||
    upper.startsWith('GOODS_RECEIPT') ||
    upper.startsWith('AP_') ||
    upper.startsWith('SUPPLIER_') ||
    upper.startsWith('RFQ') ||
    upper === 'PURCHASE'
  ) {
    return 'Purchase';
  }
  if (upper.startsWith('EXPENSE') || upper.startsWith('REIMBURSEMENT') || upper === 'EXPENSES') {
    return 'Expenses';
  }
  if (
    upper.startsWith('CREDIT_NOTE') ||
    upper.startsWith('DEBIT_NOTE') ||
    upper.startsWith('JOURNAL') ||
    upper.startsWith('MONTHLY_FINANCIAL') ||
    upper === 'ACCOUNT' ||
    upper === 'ACCOUNTS'
  ) {
    return 'Account';
  }
  if (
    upper.startsWith('GSTR') ||
    upper.startsWith('GST_') ||
    upper.startsWith('ITC_') ||
    upper.startsWith('HSN_') ||
    upper === 'GST'
  ) {
    return 'GST';
  }
  if (
    upper.startsWith('STOCK_') ||
    upper.startsWith('OPENING_STOCK') ||
    upper.startsWith('INVENTORY_') ||
    upper.startsWith('LOW_STOCK') ||
    upper === 'INVENTORY'
  ) {
    return 'Inventory';
  }
  if (
    upper.startsWith('PRODUCTION_ORDER') ||
    upper.startsWith('BOM_') ||
    upper.startsWith('MATERIAL_CONSUMPTION') ||
    upper.startsWith('BATCH_QUALITY') ||
    upper.startsWith('JOB_CARD') ||
    upper.startsWith('WIP_') ||
    upper.startsWith('MFG_') ||
    upper === 'MANUFACTURING'
  ) {
    return 'Manufacturing';
  }
  if (
    upper.startsWith('CRM_') ||
    upper.startsWith('LEAD') ||
    upper.startsWith('OPPORTUNITY') ||
    upper.startsWith('DEAL') ||
    upper === 'CRM'
  ) {
    return 'CRM';
  }
  if (
    upper.startsWith('HR_') ||
    upper.startsWith('LEAVE_') ||
    upper.startsWith('ATTENDANCE_') ||
    upper.startsWith('PAYROLL_') ||
    upper.startsWith('PAYSLIP') ||
    upper === 'HR' ||
    upper === 'HRMS' ||
    upper === 'HR & PAYROLL'
  ) {
    return 'HR & Payroll';
  }
  return null;
};

/**
 * Infers a workflow's folder/module from explicit metadata, trigger event, graph nodes, or name.
 */
export function inferWorkflowFolder(workflow, folderOverrides = {}) {
  if (!workflow || typeof workflow !== 'object') return 'General';

  const override = folderOverrides[String(workflow.id)];
  if (override && String(override).trim()) {
    return String(override).trim();
  }

  const explicit = workflow.folderName || workflow.folder || workflow.moduleGroup || workflow.category;
  if (explicit && String(explicit).trim()) {
    const trimmed = String(explicit).trim();
    return trimmed.toLowerCase() === 'accounts' ? 'Account' : trimmed;
  }

  const triggerCfg = safeParseJson(workflow.triggerConfig) || {};
  if (triggerCfg.folder && String(triggerCfg.folder).trim()) {
    return String(triggerCfg.folder).trim();
  }

  const triggerEvent = triggerCfg.eventName || triggerCfg.eventType;
  const fromTrigger = classifyTokenToFolder(triggerEvent);
  if (fromTrigger) return fromTrigger;

  const graph = safeParseJson(workflow.publishedGraph || workflow.draftGraph || workflow.graphJson);
  if (graph?.settings?.folder && String(graph.settings.folder).trim()) {
    return String(graph.settings.folder).trim();
  }

  const nodes = Array.isArray(graph?.nodes) ? graph.nodes : [];
  for (const node of nodes) {
    const cfg = node?.type === 'automationNode' && node?.data
      ? node.data.configuration || node.data.config || {}
      : node?.configuration || node?.config || {};
    const nodeMatch =
      classifyTokenToFolder(cfg.eventType || cfg.eventName) ||
      classifyTokenToFolder(cfg.moduleName || cfg.module) ||
      classifyTokenToFolder(cfg.documentType);
    if (nodeMatch) return nodeMatch;
  }

  const fromTemplateKey = classifyTokenToFolder(workflow.templateKey);
  if (fromTemplateKey) return fromTemplateKey;

  const nameUpper = String(workflow.name || '').toUpperCase();
  if (nameUpper.includes('QUOTATION') || nameUpper.includes('PROFORMA') || nameUpper.includes('SALES')) {
    return 'Sales';
  }
  if (nameUpper.includes('PURCHASE') || nameUpper.includes('GOODS RECEIPT') || nameUpper.includes('AP INVOICE')) {
    return 'Purchase';
  }
  if (nameUpper.includes('EXPENSE') || nameUpper.includes('REIMBURSEMENT')) {
    return 'Expenses';
  }
  if (
    nameUpper.includes('CREDIT NOTE') ||
    nameUpper.includes('DEBIT NOTE') ||
    nameUpper.includes('JOURNAL') ||
    nameUpper.includes('FINANCIAL STATEMENT')
  ) {
    return 'Account';
  }
  if (nameUpper.includes('CRM') || nameUpper.includes('LEAD')) {
    return 'CRM';
  }
  if (
    nameUpper.includes('HR & PAYROLL') ||
    nameUpper.includes('LEAVE') ||
    nameUpper.includes('ATTENDANCE') ||
    nameUpper.includes('PAYROLL') ||
    nameUpper.includes('PAYSLIP')
  ) {
    return 'HR & Payroll';
  }

  return 'General';
}

/**
 * Groups workflows into ordered folder sections ({ folder, workflows }).
 */
export function groupWorkflowsByFolder(
  workflows = [],
  { folderOverrides = {}, customFolders = [] } = {}
) {
  const buckets = new Map();

  (Array.isArray(workflows) ? workflows : []).forEach((wf) => {
    const folder = inferWorkflowFolder(wf, folderOverrides);
    if (!buckets.has(folder)) {
      buckets.set(folder, []);
    }
    buckets.get(folder).push(wf);
  });

  const orderedFolders = [];
  DEFAULT_WORKFLOW_FOLDERS.forEach((f) => {
    if (buckets.has(f)) {
      orderedFolders.push(f);
    }
  });

  const extraFolders = new Set([...customFolders, ...buckets.keys()]);
  Array.from(extraFolders)
    .filter((f) => !DEFAULT_WORKFLOW_FOLDERS.includes(f) && buckets.has(f))
    .sort((a, b) => a.localeCompare(b))
    .forEach((f) => orderedFolders.push(f));

  return orderedFolders.map((folder) => ({
    folder,
    workflows: buckets.get(folder) || [],
  }));
}
