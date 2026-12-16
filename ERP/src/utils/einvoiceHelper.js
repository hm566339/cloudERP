export const EINVOICE_PROVIDER_TYPES = ['MOCK', 'NIC_DIRECT', 'IRIS_IRP', 'CLEARTAX', 'MASTERS_INDIA'];

export const SANDBOX_PROVIDER_OPTIONS = [
  { value: 'MOCK', label: 'Mock / Local Simulator (Sandbox)', implemented: true },
  { value: 'NIC_DIRECT', label: 'NIC Direct IRP (Sandbox)', implemented: true },
  { value: 'IRIS_IRP', label: 'IRIS IRP (Foundation Only — Not Yet Live)', implemented: false },
  { value: 'CLEARTAX', label: 'ClearTax GSP (Not Implemented)', implemented: false },
  { value: 'MASTERS_INDIA', label: 'Masters India GSP (Not Implemented)', implemented: false },
];

export const PRODUCTION_PROVIDER_OPTIONS = [
  { value: 'NIC_DIRECT', label: 'NIC Direct IRP (Live Production)', implemented: true },
  { value: 'IRIS_IRP', label: 'IRIS IRP (Foundation Only — Not Yet Live)', implemented: false },
  { value: 'CLEARTAX', label: 'ClearTax GSP (Not Implemented)', implemented: false },
  { value: 'MASTERS_INDIA', label: 'Masters India GSP (Not Implemented)', implemented: false },
];

export const isEInvoiceFeatureEnabled = (settingData) => Boolean(settingData?.einvoiceEnabled);

export const getDefaultProviderForEnvironment = (environment = 'SANDBOX') => {
  const normalized = String(environment || 'SANDBOX').trim().toUpperCase();
  return normalized === 'PRODUCTION' ? 'NIC_DIRECT' : 'MOCK';
};

export const EINVOICE_STATUS_META = {
  NOT_REQUESTED: { label: 'Not Generated', tone: 'neutral' },
  QUEUED: { label: 'Queued', tone: 'info' },
  PENDING: { label: 'Queued', tone: 'info' },
  PROCESSING: { label: 'Processing', tone: 'info' },
  GENERATED: { label: 'Generated', tone: 'success' },
  FAILED: { label: 'Failed', tone: 'danger' },
  RECONCILIATION_REQUIRED: { label: 'Unknown / Reconciliation Required', tone: 'warning' },
  CANCELLED: { label: 'Cancelled', tone: 'muted' },
};

export const getEInvoiceStatusMeta = (status) => {
  const key = String(status || 'NOT_REQUESTED').trim().toUpperCase();
  return EINVOICE_STATUS_META[key] || EINVOICE_STATUS_META.NOT_REQUESTED;
};

export const canGenerateEInvoiceForInvoice = (einvoiceEnabled, invoice = {}) => {
  if (!einvoiceEnabled) return false;
  const eligibleStatuses = ['APPROVED', 'POSTED', 'PARTIALLY_PAID', 'PAID'];
  if (!eligibleStatuses.includes(invoice.status)) return false;
  const einvStatus = String(invoice.einvoiceStatus || 'NOT_REQUESTED').trim().toUpperCase();
  return !['QUEUED', 'PENDING', 'PROCESSING', 'GENERATED', 'CANCELLED', 'RECONCILIATION_REQUIRED'].includes(einvStatus);
};

export const canCancelEInvoiceForInvoice = (einvoiceEnabled, eInvoiceInfo = {}) => {
  if (!einvoiceEnabled) return false;
  return Boolean(eInvoiceInfo?.irn) && eInvoiceInfo?.einvoiceStatus === 'GENERATED';
};

export const canReconcileEInvoiceForInvoice = (einvoiceEnabled, eInvoiceInfo = {}) => {
  if (!einvoiceEnabled) return false;
  const status = String(eInvoiceInfo?.einvoiceStatus || '').trim().toUpperCase();
  if (status === 'RECONCILIATION_REQUIRED') return true;
  return Boolean(eInvoiceInfo?.irn) && status !== 'CANCELLED';
};

export const isSystemAdminUser = (user = null, authContext = null) => {
  const candidates = [];
  const collect = (val) => {
    if (!val) return;
    if (Array.isArray(val)) {
      val.forEach(collect);
    } else if (typeof val === 'object') {
      if (val.name) candidates.push(String(val.name));
      if (val.code) candidates.push(String(val.code));
    } else {
      candidates.push(String(val));
    }
  };
  collect(user?.role);
  collect(user?.roles);
  collect(authContext?.user?.role);
  collect(authContext?.user?.roles);
  collect(authContext?.membership?.role);

  return candidates.some((r) => {
    const norm = r.trim().toUpperCase().replace(/[\s-]+/g, '_');
    return norm === 'SYSTEM_ADMIN' || norm === 'ROLE_SYSTEM_ADMIN' || norm === 'SUPER_ADMIN';
  });
};
