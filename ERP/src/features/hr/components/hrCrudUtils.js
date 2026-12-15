const CODE_REGEX = /^[A-Z0-9][A-Z0-9_-]{1,59}$/;

export function extractEntityRecords(res) {
  const payload = res?.data ?? res;
  if (Array.isArray(payload)) return payload;
  if (!payload || typeof payload !== 'object') return [];
  const candidateKeys = ['data', 'content', 'items', 'records', 'employees', 'costCenters', 'users'];
  for (const key of candidateKeys) {
    if (Array.isArray(payload[key])) return payload[key];
  }
  if (payload.data && typeof payload.data === 'object') {
    for (const key of candidateKeys) {
      if (Array.isArray(payload.data[key])) return payload.data[key];
    }
  }
  return [];
}

export function extractHrApiError(err, fallback = 'Operation failed.') {
  if (!err) return fallback;
  const data = err?.data || err?.response?.data;
  const fieldErrors = err?.fieldErrors || data?.errors;
  const formattedFieldErrors = Array.isArray(fieldErrors)
    ? fieldErrors
        .map((e) =>
          typeof e === 'string'
            ? e
            : e?.defaultMessage || (e?.field ? `${e.field}: ${e.defaultMessage || e.message}` : '')
        )
        .filter(Boolean)
        .join('; ')
    : '';
  if (data?.message && formattedFieldErrors && !String(data.message).includes(formattedFieldErrors)) {
    return `${data.message}: ${formattedFieldErrors}`;
  }
  if (data?.message) return data.message;
  if (formattedFieldErrors) return formattedFieldErrors;
  if (err?.message) return err.message;
  return fallback;
}

export function buildHrPayload(fields = [], formData = {}, { isEditMode = false, autoCodeFlags = {} } = {}) {
  const payload = {};
  for (const f of fields) {
    if (f.type === 'geolocate') continue;
    if (f.autoCodeEntity) {
      if (isEditMode) {
        payload[f.name] = formData[f.name];
        continue;
      }
      const isAuto = Boolean(autoCodeFlags[f.name]);
      if (isAuto) {
        payload.autoGenerateCode = true;
        payload[f.name] = null;
        continue;
      }
      const normalized = String(formData[f.name] || '').trim().toUpperCase();
      if (!normalized) {
        return { error: `${f.label} is required when Auto-generate is turned off.` };
      }
      if (!CODE_REGEX.test(normalized)) {
        return { error: `${f.label} must be 2-60 characters (A-Z, 0-9, '-' or '_').` };
      }
      payload.autoGenerateCode = false;
      payload[f.name] = normalized;
      continue;
    }

    const rawVal = formData[f.name];
    const val = typeof rawVal === 'string' ? rawVal.trim() : rawVal;

    if (f.required && (val === '' || val === null || val === undefined)) {
      return { error: `${f.label} is required.` };
    }
    if (f.type === 'entity-select' || f.type === 'searchable-select') {
      payload[f.name] = val ? val : null;
      continue;
    }
    if (val === '' || val === null || val === undefined) {
      if (f.emptyValue !== undefined) {
        payload[f.name] = f.emptyValue;
        continue;
      }
      if (f.omitWhenEmpty !== false) continue;
      payload[f.name] = null;
      continue;
    }
    if (f.type === 'number') {
      const num = f.integer
        ? (/^-?\d+$/.test(String(val)) ? Number.parseInt(String(val), 10) : Number.NaN)
        : Number(val);
      if (!Number.isFinite(num) || (f.integer && !Number.isInteger(num))) {
        return { error: `${f.label} must be a valid ${f.integer ? 'whole number' : 'number'}.` };
      }
      if (f.min !== undefined && num < f.min) {
        return { error: `${f.label} must be at least ${f.min}.` };
      }
      payload[f.name] = num;
    } else if (f.type === 'checkbox') {
      payload[f.name] = Boolean(val);
    } else if (f.type === 'json') {
      try {
        payload[f.name] = typeof rawVal === 'string' ? JSON.parse(rawVal) : rawVal;
      } catch {
        return { error: `${f.label} must be valid JSON.` };
      }
    } else if (f.type === 'csv-numbers') {
      payload[f.name] = String(val)
        .split(',')
        .map((s) => Number(s.trim()))
        .filter((n) => Number.isFinite(n));
    } else {
      payload[f.name] = val;
    }
  }
  return { payload };
}

export function applySsoUserAutoFill(formData = {}, autoFilled = {}, user = null) {
  const next = { ...formData };
  const nextAuto = { ...autoFilled };
  const targetFields = ['firstName', 'lastName', 'workEmail'];

  if (!user) {
    for (const key of targetFields) {
      if (nextAuto[key] !== undefined && next[key] === nextAuto[key]) {
        next[key] = '';
      }
      delete nextAuto[key];
    }
    return { nextFormData: next, nextAutoFilled: nextAuto };
  }

  const fullName = String(user.fullName || '').trim();
  const spaceIdx = fullName.search(/\s+/);
  const firstName = spaceIdx > 0 ? fullName.slice(0, spaceIdx) : fullName;
  const lastName = spaceIdx > 0 ? fullName.slice(spaceIdx).trim() : '';
  const emailCandidate = user.email || (user.username && String(user.username).includes('@') ? user.username : '');
  const workEmail = String(emailCandidate || '').trim();

  const candidates = { firstName, lastName, workEmail };
  for (const key of targetFields) {
    const incoming = candidates[key];
    const current = next[key];
    const isBlank = current === undefined || current === null || String(current).trim() === '';
    const isUntouchedAuto = nextAuto[key] !== undefined && current === nextAuto[key];
    if (incoming && (isBlank || isUntouchedAuto)) {
      next[key] = incoming;
      nextAuto[key] = incoming;
    } else if (!incoming && isUntouchedAuto) {
      next[key] = '';
      delete nextAuto[key];
    }
  }

  return { nextFormData: next, nextAutoFilled: nextAuto };
}
