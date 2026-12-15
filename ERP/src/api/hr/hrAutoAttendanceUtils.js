export function buildGeoPayload(coords = {}) {
  const payload = {};
  if (typeof coords?.latitude === 'number' && typeof coords?.longitude === 'number') {
    payload.latitude = coords.latitude;
    payload.longitude = coords.longitude;
    if (typeof coords?.accuracyMeters === 'number') {
      payload.accuracyMeters = coords.accuracyMeters;
    }
  }
  return payload;
}

export function getBrowserGeoCoordinates(options = { enableHighAccuracy: true, timeout: 8000, maximumAge: 60000 }) {
  return new Promise((resolve) => {
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      resolve({});
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) =>
        resolve({
          latitude: pos.coords.latitude,
          longitude: pos.coords.longitude,
          accuracyMeters: pos.coords.accuracy,
        }),
      () => resolve({}),
      options
    );
  });
}

export function clearAutoCheckInSessionGuards(companyId = null) {
  if (typeof window === 'undefined' || !window.sessionStorage) return;
  try {
    const keysToRemove = [];
    for (let i = 0; i < window.sessionStorage.length; i++) {
      const key = window.sessionStorage.key(i);
      if (!key) continue;
      if (key.startsWith('erp_hr_auto_checkin_')) {
        if (!companyId || key.includes(`_${companyId}_`)) {
          keysToRemove.push(key);
        }
      }
    }
    keysToRemove.forEach((k) => window.sessionStorage.removeItem(k));
  } catch {
    // ignore storage errors
  }
}

export async function performSafeAutoCheckOut(companyId, {
  getCoords = () => getBrowserGeoCoordinates({ enableHighAccuracy: false, timeout: 2500, maximumAge: 60000 }),
  checkOutFn = null,
  clearGuardsFn = clearAutoCheckInSessionGuards,
} = {}) {
  try {
    if (companyId && typeof checkOutFn === 'function') {
      const coords = await getCoords();
      await checkOutFn(companyId, coords);
    }
  } catch {
    // Never block user logout if auto punch-out fails or is skipped
  } finally {
    clearGuardsFn(companyId);
  }
}
