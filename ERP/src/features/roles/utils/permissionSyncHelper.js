export const ALLOWED_PERMISSION_ACTIONS = new Set([
  'READ',
  'CREATE',
  'UPDATE',
  'WRITE',
  'DELETE',
  'APPROVE',
  'REJECT',
  'RETURN',
  'DELEGATE',
  'CANCEL',
  'ACTIVATE',
  'DEACTIVATE',
  'EXPORT',
  'MANAGE',
  'SUBMIT_APPROVAL',
  'SUBMIT',
  'POST',
  'REVERSE',
  'COMPLETE',
  'CONSUME',
  'RESERVE',
  'RELEASE',
  'ASSIGN',
  'MERGE',
  'CONVERT',
  'IMPORT',
  'ONBOARD',
  'CLOSE',
  'CONVERT_ORDER',
  'SEND',
  'EXECUTE',
]);

const ACTION_ALIASES = {
  VIEW: 'READ',
  LIST: 'READ',
  GET: 'READ',
  EDIT: 'UPDATE',
  MODIFY: 'UPDATE',
  ADD: 'CREATE',
  NEW: 'CREATE',
  REMOVE: 'DELETE',
  CONFIGURE: 'MANAGE',
  SETTINGS: 'MANAGE',
  SYNC: 'EXECUTE',
  RUN: 'EXECUTE',
  TRIGGER: 'EXECUTE',
};

export function normalizePermissionAction(rawAction) {
  if (rawAction === null || rawAction === undefined) return '';
  const upper = String(rawAction).trim().toUpperCase().replace(/[\s-]+/g, '_');
  if (!upper) return '';
  return ACTION_ALIASES[upper] || upper;
}

/**
 * Normalizes, deduplicates, and filters the role permissions matrix catalog
 * before sending PUT /api/sso/role/{roleId}/permissions/sync.
 *
 * @param {Array} allPermissions
 * @param {Set<string>} rolePermissionsSet - keys formatted as `${featureCode}::${action}`
 * @returns {{ payload: Array<{featureCode: string, action: string, enabled: boolean}>, skipped: Array<{featureCode: string, action: string}> }}
 */
export function buildRolePermissionsSyncPayload(allPermissions = [], rolePermissionsSet = new Set()) {
  const deduped = new Map();
  const skipped = [];

  for (const p of allPermissions || []) {
    const rawFeature = p?.featureCode ? String(p.featureCode).trim().toUpperCase() : '';
    const rawAction = p?.action !== undefined && p?.action !== null ? String(p.action).trim() : '';
    if (!rawFeature || !rawAction) {
      if (rawFeature || rawAction) {
        skipped.push({ featureCode: rawFeature || '(missing)', action: rawAction || '(blank)' });
      }
      continue;
    }

    const normalizedAction = normalizePermissionAction(rawAction);
    if (!ALLOWED_PERMISSION_ACTIONS.has(normalizedAction)) {
      skipped.push({ featureCode: rawFeature, action: rawAction });
      continue;
    }

    const isEnabled =
      rolePermissionsSet.has(`${p.featureCode}::${p.action}`) ||
      rolePermissionsSet.has(`${rawFeature}::${rawAction.toUpperCase()}`) ||
      rolePermissionsSet.has(`${rawFeature}::${normalizedAction}`);

    const key = `${rawFeature}::${normalizedAction}`;
    const existing = deduped.get(key);
    if (!existing) {
      deduped.set(key, {
        featureCode: rawFeature,
        action: normalizedAction,
        enabled: Boolean(isEnabled),
      });
    } else if (isEnabled && !existing.enabled) {
      existing.enabled = true;
    }
  }

  return {
    payload: Array.from(deduped.values()),
    skipped,
  };
}
