import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { installUnloadPolicyShim } from '../../../utils/unloadPolicyShim.js';
import { getBrowserGeoCoordinates } from '../../../api/hr/hrAutoAttendanceUtils.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const erpRoot = path.resolve(__dirname, '../../../..');

describe('HR Role & Template Permission Sync Suite', () => {
  it('RoleList.jsx does not drop HR/ERP actions like MANAGE, SUBMIT_APPROVAL, POST, REVERSE during syncRolePermissions', () => {
    const roleListPath = path.join(erpRoot, 'src/features/roles/pages/RoleList.jsx');
    const source = fs.readFileSync(roleListPath, 'utf8');

    assert.equal(
      source.includes('const validActions = new Set(['),
      false,
      'RoleList.jsx should not filter permissionsPayload through a hardcoded 13-action validActions allowlist'
    );
    assert.ok(
      source.includes('.filter(p => p.featureCode && p.action)'),
      'RoleList.jsx should preserve all catalog permissions with featureCode and action'
    );
  });

  it('OrgRolesView.jsx preview counts reflect safe merge for existing company roles when applyOverwrite is false', () => {
    const orgRolesPath = path.join(erpRoot, 'src/features/settings/components/organization/OrgRolesView.jsx');
    const source = fs.readFileSync(orgRolesPath, 'utf8');

    assert.ok(
      source.includes("applyPreview.companies?.filter((c) => c.hasRole)?.length"),
      'OrgRolesView.jsx should count existing company roles as to update (merge)'
    );
    assert.equal(
      source.includes('(!applyOverwrite ? applyPreview.companies?.filter((c) => c.hasRole)?.length : 0)'),
      false,
      'OrgRolesView.jsx should not mark existing company roles as skipped when applyOverwrite is false'
    );
  });

  it('installUnloadPolicyShim maps unload listeners to pagehide to avoid Permissions-Policy violations', () => {
    const added = [];
    const removed = [];
    const fakeWin = {
      addEventListener: (type, fn, opts) => added.push({ type, fn, opts }),
      removeEventListener: (type, fn, opts) => removed.push({ type, fn, opts }),
    };

    const installed = installUnloadPolicyShim(fakeWin);
    assert.equal(installed, true);

    const handler = () => {};
    fakeWin.addEventListener('unload', handler, false);
    fakeWin.removeEventListener('unload', handler, false);

    assert.equal(added[0].type, 'pagehide');
    assert.equal(removed[0].type, 'pagehide');
  });

  it('getBrowserGeoCoordinates returns {} silently when geolocation permission is denied', async () => {
    const originalNav = globalThis.navigator;
    let getCurrentCalled = false;
    Object.defineProperty(globalThis, 'navigator', {
      configurable: true,
      value: {
        permissions: {
          query: async () => ({ state: 'denied' }),
        },
        geolocation: {
          getCurrentPosition: () => {
            getCurrentCalled = true;
          },
        },
      },
    });

    try {
      const coords = await getBrowserGeoCoordinates();
      assert.deepEqual(coords, {});
      assert.equal(getCurrentCalled, false);
    } finally {
      Object.defineProperty(globalThis, 'navigator', {
        configurable: true,
        value: originalNav,
      });
    }
  });

  it('NotAuthorized.jsx navigates to getFirstAccessibleDashboardPath instead of hardcoded /', () => {
    const notAuthPath = path.join(erpRoot, 'src/pages/NotAuthorized.jsx');
    const source = fs.readFileSync(notAuthPath, 'utf8');

    assert.ok(
      source.includes('getFirstAccessibleDashboardPath'),
      'NotAuthorized.jsx should resolve the first accessible dashboard path'
    );
  });

  it('RolePermissionsSettings.jsx does not drop HR/ERP actions via validActionSet during handleSave', () => {
    const rpsPath = path.join(erpRoot, 'src/pages/settings/RolePermissionsSettings.jsx');
    const source = fs.readFileSync(rpsPath, 'utf8');

    assert.equal(
      source.includes('if (!validActionSet.has(action)) return;'),
      false,
      'RolePermissionsSettings.jsx should preserve catalog actions like MANAGE, SUBMIT_APPROVAL, POST, REVERSE'
    );
  });
});
