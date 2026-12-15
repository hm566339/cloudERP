import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

function createMockStorage(initial = {}) {
  const store = new Map(Object.entries(initial));
  return {
    get length() {
      return store.size;
    },
    key(index) {
      return Array.from(store.keys())[index] ?? null;
    },
    getItem(k) {
      return store.has(k) ? store.get(k) : null;
    },
    setItem(k, v) {
      store.set(k, String(v));
    },
    removeItem(k) {
      store.delete(k);
    },
  };
}

describe('HR Auto Punch-Out on Logout Suite', () => {
  const hrApiPath = path.resolve('ERP/src/api/hr/hr.api.js');
  const controllerPath = path.resolve('hrms-service/src/main/java/com/mark2/hrms/attendance/controller/AttendanceAutoCheckInController.java');
  const servicePath = path.resolve('hrms-service/src/main/java/com/mark2/hrms/attendance/service/AutoCheckInService.java');

  it('exposes POST /api/hr/attendance/auto-checkout and idempotent auto-checkout:<empId>:<date> contract', () => {
    const controllerSrc = fs.readFileSync(controllerPath, 'utf8');
    const serviceSrc = fs.readFileSync(servicePath, 'utf8');
    const hrApiSrc = fs.readFileSync(hrApiPath, 'utf8');

    assert.match(controllerSrc, /@PostMapping\("\/auto-checkout"\)/);
    assert.match(serviceSrc, /"auto-checkout:" \+ employee\.getId\(\) \+ ":" \+ today/);
    assert.match(serviceSrc, /HR_MODULE_NOT_SUBSCRIBED/);
    assert.match(serviceSrc, /NO_OPEN_CHECKIN/);
    assert.match(serviceSrc, /NO_EMPLOYEE_PROFILE/);
    assert.match(serviceSrc, /ALREADY_CHECKED_OUT/);
    assert.match(serviceSrc, /PunchType\.OUT/);
    assert.match(serviceSrc, /PunchSource\.WEB_ESS/);
    assert.match(hrApiSrc, /export async function triggerAutoCheckOut/);
    assert.match(hrApiSrc, /export async function performSafeAutoCheckOut/);
  });

  it('calls auto-checkout with optional GPS coords and clears sessionStorage auto-checkin guards', async () => {
    const mockSessionStorage = createMockStorage({
      'erp_hr_auto_checkin_comp-1_user-1_2026-12-15': '1',
      'erp_hr_auto_checkin_status_comp-1_2026-12-15': '{"checkedIn":true}',
      'erp_hr_auto_checkin_comp-2_user-1_2026-12-15': '1',
      'unrelated_key': 'keep',
    });

    const originalWindow = globalThis.window;
    globalThis.window = { sessionStorage: mockSessionStorage };
    try {
      const { performSafeAutoCheckOut } = await import('../../../api/hr/hrAutoAttendanceUtils.js');
      const calls = [];
      await performSafeAutoCheckOut('comp-1', {
        getCoords: async () => ({ latitude: 25.5643, longitude: 85.2097, accuracyMeters: 12 }),
        checkOutFn: async (cid, coords) => {
          calls.push({ cid, coords });
          return { checkedOut: true, reason: 'CHECKED_OUT' };
        },
      });

      assert.strictEqual(calls.length, 1);
      assert.strictEqual(calls[0].cid, 'comp-1');
      assert.deepStrictEqual(calls[0].coords, { latitude: 25.5643, longitude: 85.2097, accuracyMeters: 12 });
      assert.strictEqual(mockSessionStorage.getItem('erp_hr_auto_checkin_comp-1_user-1_2026-12-15'), null);
      assert.strictEqual(mockSessionStorage.getItem('erp_hr_auto_checkin_status_comp-1_2026-12-15'), null);
      assert.strictEqual(mockSessionStorage.getItem('erp_hr_auto_checkin_comp-2_user-1_2026-12-15'), '1');
      assert.strictEqual(mockSessionStorage.getItem('unrelated_key'), 'keep');
    } finally {
      globalThis.window = originalWindow;
    }
  });

  it('handles skipped responses (NO_OPEN_CHECKIN, NO_EMPLOYEE_PROFILE, HR_MODULE_NOT_SUBSCRIBED) and API errors without blocking logout', async () => {
    const mockSessionStorage = createMockStorage({
      'erp_hr_auto_checkin_comp-1_user-1_2026-12-15': '1',
    });
    const originalWindow = globalThis.window;
    globalThis.window = { sessionStorage: mockSessionStorage };
    try {
      const { performSafeAutoCheckOut } = await import('../../../api/hr/hrAutoAttendanceUtils.js');

      // 1. Graceful skip
      await assert.doesNotReject(() =>
        performSafeAutoCheckOut('comp-1', {
          getCoords: async () => ({}),
          checkOutFn: async () => ({ checkedOut: false, status: 'SKIPPED', reason: 'NO_OPEN_CHECKIN' }),
        })
      );

      // 2. Network / 500 failure does not reject logout
      mockSessionStorage.setItem('erp_hr_auto_checkin_comp-1_user-1_2026-12-15', '1');
      await assert.doesNotReject(() =>
        performSafeAutoCheckOut('comp-1', {
          getCoords: async () => ({}),
          checkOutFn: async () => {
            throw new Error('500 Internal Server Error');
          },
        })
      );
      assert.strictEqual(mockSessionStorage.getItem('erp_hr_auto_checkin_comp-1_user-1_2026-12-15'), null);
    } finally {
      globalThis.window = originalWindow;
    }
  });

  it('wires performSafeAutoCheckOut into CompanyLayout, AccountantLayout, and OwnerTopHeader logout handlers', () => {
    for (const rel of [
      'ERP/src/layouts/CompanyLayout.jsx',
      'ERP/src/layouts/AccountantLayout.jsx',
      'ERP/src/layouts/OwnerTopHeader.jsx',
    ]) {
      const src = fs.readFileSync(path.resolve(rel), 'utf8');
      assert.match(src, /performSafeAutoCheckOut/, `${rel} must call performSafeAutoCheckOut on logout`);
    }
  });
});
