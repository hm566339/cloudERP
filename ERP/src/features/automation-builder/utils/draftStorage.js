/**
 * @fileoverview Per-workflow local draft backup, recovery, and state-sync guards
 * for AutomationEditorPage to prevent accidental loss of unsaved canvas edits.
 */

const DRAFT_KEY_PREFIX = 'erp_automation_draft_';

const getDefaultStorage = () => {
  try {
    if (typeof window !== 'undefined' && window.localStorage) {
      return window.localStorage;
    }
  } catch {
    // Ignore storage access errors in restricted contexts
  }
  return null;
};

const parseGraphNodesEdges = (graphData) => {
  if (!graphData) return { nodes: [], edges: [] };
  let parsed = graphData;
  if (typeof graphData === 'string') {
    try {
      parsed = JSON.parse(graphData);
    } catch {
      return { nodes: [], edges: [] };
    }
  }
  return {
    nodes: Array.isArray(parsed?.nodes) ? parsed.nodes : [],
    edges: Array.isArray(parsed?.edges) ? parsed.edges : [],
  };
};

export function getDraftStorageKey(workflowId, companyId) {
  if (!workflowId) return null;
  const tenantPart = companyId ? String(companyId).trim() : 'default';
  return `${DRAFT_KEY_PREFIX}${tenantPart}_${String(workflowId).trim()}`;
}

export function saveLocalDraftBackup(
  { workflowId, companyId, graph, triggerType = null, triggerConfig = null, serverUpdatedAt = null },
  storage = getDefaultStorage()
) {
  const key = getDraftStorageKey(workflowId, companyId);
  if (!key || !storage || !graph) return false;

  try {
    const draftGraph = typeof graph === 'string' ? graph : JSON.stringify(graph);
    const payload = {
      draftGraph,
      triggerType: triggerType || null,
      triggerConfig: triggerConfig ? (typeof triggerConfig === 'string' ? triggerConfig : JSON.stringify(triggerConfig)) : null,
      serverUpdatedAt: serverUpdatedAt || null,
      savedAt: new Date().toISOString(),
    };
    storage.setItem(key, JSON.stringify(payload));
    return true;
  } catch {
    return false;
  }
}

export function readLocalDraftBackup(workflowId, companyId, storage = getDefaultStorage()) {
  const key = getDraftStorageKey(workflowId, companyId);
  if (!key || !storage) return null;

  try {
    const raw = storage.getItem(key);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object' || !parsed.draftGraph) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export function clearLocalDraftBackup(workflowId, companyId, storage = getDefaultStorage()) {
  const key = getDraftStorageKey(workflowId, companyId);
  if (!key || !storage) return false;

  try {
    storage.removeItem(key);
    return true;
  } catch {
    return false;
  }
}

export function shouldOfferDraftRestore({ serverGraph, localBackup }) {
  if (!localBackup?.draftGraph) return false;

  const localParsed = parseGraphNodesEdges(localBackup.draftGraph);
  if (localParsed.nodes.length === 0) return false;

  const serverParsed = parseGraphNodesEdges(serverGraph);
  if (serverParsed.nodes.length === 0) {
    return true;
  }

  return (
    JSON.stringify({ nodes: localParsed.nodes, edges: localParsed.edges }) !==
    JSON.stringify({ nodes: serverParsed.nodes, edges: serverParsed.edges })
  );
}

export function shouldPreserveUnsavedEditsOnReload({
  loadedWorkflowId,
  nextWorkflowId,
  hasUnsavedChanges,
}) {
  return Boolean(
    hasUnsavedChanges &&
      loadedWorkflowId &&
      nextWorkflowId &&
      String(loadedWorkflowId) === String(nextWorkflowId)
  );
}

export function isMeaningfulGraphChange(changes = []) {
  if (!Array.isArray(changes) || changes.length === 0) return false;
  return changes.some((change) => change && change.type !== 'select' && change.type !== 'dimensions');
}
