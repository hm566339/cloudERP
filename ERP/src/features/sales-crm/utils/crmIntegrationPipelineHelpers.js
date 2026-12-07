export const DEFAULT_CRM_SYSTEM_WORKFLOWS = [
  {
    templateKey: 'CRM_NEW_LEAD_INSTANT_FOLLOWUP',
    name: 'New Lead Instant Follow-Up Task',
    triggerLabel: 'CRM_LEAD_CREATED',
    actionSummary: '+2h Call Task',
  },
  {
    templateKey: 'CRM_HOT_LEAD_PRIORITY_ALERT',
    name: 'Hot Lead Priority Alert',
    triggerLabel: 'Score >= 70',
    actionSummary: 'Demo Task + Activity Note',
  },
  {
    templateKey: 'CRM_INBOUND_CHANNEL_LEAD_INTAKE',
    name: 'Inbound Channel Lead Intake',
    triggerLabel: 'CRM_LEAD_CREATED',
    actionSummary: 'Auto-log Source Activity',
  },
  {
    templateKey: 'CRM_INTEGRATION_SYNC_FAILURE_ALERT',
    name: 'Integration Sync Failure Alert',
    triggerLabel: 'CRM_INTEGRATION_SYNC_FAILED',
    actionSummary: 'Admin/Sales Alert',
  },
];

export function extractActiveCrmWorkflows(workflowsRes) {
  const raw = Array.isArray(workflowsRes)
    ? workflowsRes
    : Array.isArray(workflowsRes?.data)
    ? workflowsRes.data
    : Array.isArray(workflowsRes?.data?.content)
    ? workflowsRes.data.content
    : Array.isArray(workflowsRes?.content)
    ? workflowsRes.content
    : [];

  return raw.filter((w) => {
    const folder = String(w?.folderName || '').trim().toUpperCase();
    const key = String(w?.templateKey || '').trim().toUpperCase();
    return folder === 'CRM' || key.startsWith('CRM_');
  });
}

export function buildIntegrationRoutingSummary(item, pools = [], automationRules = [], activeCrmWorkflows = []) {
  const configuredPoolId = item?.routingConfig?.poolId;
  const matchedPool =
    pools.find((p) => p.id === configuredPoolId) ||
    pools.find((p) => p.isDefault || p.isSystemDefault);
  const poolLabel = matchedPool?.poolName || matchedPool?.name || 'Default Inbound Sales Pool';

  const hasLeadCreatedRule = automationRules.some(
    (r) => r?.isActive && String(r?.triggerEvent || '').includes('LEAD_CREATED')
  );
  const hasActiveWorkflow = activeCrmWorkflows.length > 0 || hasLeadCreatedRule;
  const autoQualify = item?.routingConfig?.autoQualify ?? true;

  return {
    poolLabel,
    workflowBadge: hasActiveWorkflow ? 'Active • Auto-Task & Alert' : 'CRM_LEAD_CREATED',
    autoQualify,
  };
}
