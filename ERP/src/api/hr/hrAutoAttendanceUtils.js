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

export async function getBrowserGeoCoordinates(options = { enableHighAccuracy: true, timeout: 8000, maximumAge: 60000 }) {
  if (typeof navigator === 'undefined' || !navigator.geolocation) {
    return {};
  }
  try {
    if (navigator.permissions && typeof navigator.permissions.query === 'function') {
      const perm = await navigator.permissions.query({ name: 'geolocation' });
      if (perm?.state === 'denied') {
        return {};
      }
    }
  } catch {
    // Ignore permissions API errors on unsupported browsers
  }

  return new Promise((resolve) => {
    try {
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
    } catch {
      resolve({});
    }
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
  getCoords = () => getBrowserGeoCoordinates({ enableHighAccuracy: false, timeout: 1500, maximumAge: 60000 }),
  checkOutFn = null,
  clearGuardsFn = clearAutoCheckInSessionGuards,
  timeoutMs = 3500,
} = {}) {
  try {
    if (companyId && typeof checkOutFn === 'function') {
      const work = (async () => {
        const coords = await getCoords();
        return checkOutFn(companyId, coords);
      })();
      if (typeof timeoutMs === 'number' && timeoutMs > 0) {
        let timerId;
        const timeoutPromise = new Promise((resolve) => {
          timerId = setTimeout(resolve, timeoutMs);
        });
        try {
          await Promise.race([work, timeoutPromise]);
        } finally {
          clearTimeout(timerId);
        }
      } else {
        await work;
      }
    }
  } catch {
    // Never block user logout if auto punch-out fails or is skipped
  } finally {
    clearGuardsFn(companyId);
  }
}
