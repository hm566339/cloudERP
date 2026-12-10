const HR_MODULE_CODES = new Set(['HR', 'HRMS', 'PAYROLL', 'HUMAN_RESOURCES']);
const BLOCKED_SUBSCRIPTION_STATUSES = new Set(['EXPIRED', 'BLOCKED', 'SUSPENDED', 'CANCELLED', 'PENDING']);

function normalizeModuleEntry(entry) {
  if (!entry) return null;
  if (typeof entry === 'string') {
    return { code: entry.trim().toUpperCase(), active: true };
  }
  if (typeof entry !== 'object') return null;
  const rawCode = entry.code || entry.moduleCode || entry.moduleName || entry.name || '';
  const code = String(rawCode).trim().toUpperCase();
  if (!code) return null;
  const active =
    entry.active !== false &&
    entry.enabled !== false &&
    String(entry.status || 'ACTIVE').toUpperCase() !== 'INACTIVE';
  return { code, active };
}

/**
 * Authoritative check determining whether the active company's subscription plan
 * entitles the session to HR / HRMS / Payroll features.
 * Fails closed when modules are loading, empty, or disabled.
 */
export function hasHrModuleEntitlement(authContext) {
  if (!authContext || typeof authContext !== 'object') return false;

  const activeCompanyId = authContext.activeCompanyId || authContext.currentCompany?.id;
  if (!activeCompanyId) return false;

  const accessMode = String(
    authContext.accessMode ||
      authContext.subscription?.accessMode ||
      authContext.organization?.accessMode ||
      'FULL'
  ).toUpperCase();
  if (accessMode === 'BLOCKED' || accessMode === 'READ_ONLY') {
    return false;
  }

  const subStatus = String(authContext.subscription?.status || 'ACTIVE').toUpperCase();
  if (BLOCKED_SUBSCRIPTION_STATUSES.has(subStatus)) {
    return false;
  }

  const companyModules = Array.isArray(authContext.currentCompany?.modules)
    ? authContext.currentCompany.modules
    : [];
  const contextModules = Array.isArray(authContext.modules) ? authContext.modules : [];
  const planModules = Array.isArray(authContext.subscription?.modules)
    ? authContext.subscription.modules
    : [];

  const sourceModules =
    companyModules.length > 0
      ? companyModules
      : contextModules.length > 0
        ? contextModules
        : planModules;

  if (sourceModules.length === 0) {
    return false;
  }

  return sourceModules.some((entry) => {
    const normalized = normalizeModuleEntry(entry);
    return Boolean(normalized && normalized.active && HR_MODULE_CODES.has(normalized.code));
  });
}
