import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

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
});
