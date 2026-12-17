import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  EINVOICE_PROVIDER_TYPES,
  SANDBOX_PROVIDER_OPTIONS,
  PRODUCTION_PROVIDER_OPTIONS,
  isEInvoiceFeatureEnabled,
  getDefaultProviderForEnvironment,
  canGenerateEInvoiceForInvoice,
  canCancelEInvoiceForInvoice,
  canReconcileEInvoiceForInvoice,
  getEInvoiceStatusMeta,
  isSystemAdminUser,
} from '../../../utils/einvoiceHelper.js';

test('isEInvoiceFeatureEnabled defaults to false when missing or disabled', () => {
  assert.equal(isEInvoiceFeatureEnabled(undefined), false);
  assert.equal(isEInvoiceFeatureEnabled(null), false);
  assert.equal(isEInvoiceFeatureEnabled({}), false);
  assert.equal(isEInvoiceFeatureEnabled({ einvoiceEnabled: false }), false);
  assert.equal(isEInvoiceFeatureEnabled({ einvoiceEnabled: true }), true);
});

test('getDefaultProviderForEnvironment does not default PRODUCTION to MOCK', () => {
  assert.equal(getDefaultProviderForEnvironment('SANDBOX'), 'MOCK');
  assert.equal(getDefaultProviderForEnvironment('PRODUCTION'), 'NIC_DIRECT');
  assert.equal(getDefaultProviderForEnvironment('production'), 'NIC_DIRECT');
});

test('E-Invoice actions are hidden when organization setting is disabled', () => {
  const approvedInvoice = { status: 'APPROVED', einvoiceStatus: 'NOT_REQUESTED' };
  const generatedInfo = { irn: 'IRN-123', einvoiceStatus: 'GENERATED' };

  assert.equal(canGenerateEInvoiceForInvoice(false, approvedInvoice), false);
  assert.equal(canCancelEInvoiceForInvoice(false, generatedInfo), false);
  assert.equal(canReconcileEInvoiceForInvoice(false, generatedInfo), false);
});

test('E-Invoice actions respect invoice lifecycle when organization setting is enabled', () => {
  assert.equal(canGenerateEInvoiceForInvoice(true, { status: 'DRAFT', einvoiceStatus: 'NOT_REQUESTED' }), false);
  assert.equal(canGenerateEInvoiceForInvoice(true, { status: 'APPROVED', einvoiceStatus: 'NOT_REQUESTED' }), true);
  assert.equal(canGenerateEInvoiceForInvoice(true, { status: 'APPROVED', einvoiceStatus: 'GENERATED' }), false);

  assert.equal(canCancelEInvoiceForInvoice(true, { irn: 'IRN-123', einvoiceStatus: 'GENERATED' }), true);
  assert.equal(canCancelEInvoiceForInvoice(true, { irn: 'IRN-123', einvoiceStatus: 'CANCELLED' }), false);

  assert.equal(canReconcileEInvoiceForInvoice(true, { irn: 'IRN-123', einvoiceStatus: 'RECONCILIATION_REQUIRED' }), true);
  assert.equal(canReconcileEInvoiceForInvoice(true, { irn: '', einvoiceStatus: 'NOT_REQUESTED' }), false);
});

test('saveEInvoiceConfig uses PUT /api/account/v1/einvoice/config matching backend @PutMapping', () => {
  const apiPath = path.resolve(import.meta.dirname, '../../../api/account/accounting.api.js');
  const source = fs.readFileSync(apiPath, 'utf8');
  const match = source.match(/saveEInvoiceConfig:\s*builder\.mutation\(\{[\s\S]*?invalidatesTags/);
  assert.ok(match, 'saveEInvoiceConfig mutation should exist in accounting.api.js');
  assert.match(match[0], /url:\s*['"]\/api\/account\/v1\/einvoice\/config['"]/);
  assert.match(match[0], /method:\s*['"]PUT['"]/);
});

test('Provider enum options align with backend EInvoiceProviderType and mark unimplemented GSPs', () => {
  assert.deepEqual(EINVOICE_PROVIDER_TYPES, ['MOCK', 'NIC_DIRECT', 'IRIS_IRP', 'CLEARTAX', 'MASTERS_INDIA']);
  const allValues = [...SANDBOX_PROVIDER_OPTIONS, ...PRODUCTION_PROVIDER_OPTIONS].map((o) => o.value);
  assert.equal(allValues.includes('CLEAR_TAX'), false);
  assert.equal(allValues.includes('IRIS_IRP'), true);
  assert.equal(allValues.includes('CLEARTAX'), true);
  assert.equal(allValues.includes('MASTERS_INDIA'), true);

  const iris = SANDBOX_PROVIDER_OPTIONS.find((o) => o.value === 'IRIS_IRP');
  const cleartax = SANDBOX_PROVIDER_OPTIONS.find((o) => o.value === 'CLEARTAX');
  const nic = PRODUCTION_PROVIDER_OPTIONS.find((o) => o.value === 'NIC_DIRECT');
  assert.equal(iris.implemented, false);
  assert.equal(cleartax.implemented, false);
  assert.equal(nic.implemented, true);
});

test('getIrisReadiness query uses GET /api/account/v1/einvoice/iris/readiness', () => {
  const apiPath = path.resolve(import.meta.dirname, '../../../api/account/accounting.api.js');
  const source = fs.readFileSync(apiPath, 'utf8');
  assert.match(source, /getIrisReadiness:\s*builder\.query/);
  assert.match(source, /\/api\/account\/v1\/einvoice\/iris\/readiness/);
  assert.match(source, /getPlatformIrpConfig:\s*builder\.query/);
  assert.match(source, /savePlatformIrpConfig:\s*builder\.mutation/);
  assert.match(source, /rotatePlatformIrpCredentials:\s*builder\.mutation/);
  assert.match(source, /updatePlatformIrpApproval:\s*builder\.mutation/);
});

test('isSystemAdminUser grants System Admin only and excludes Organization Admins', () => {
  assert.equal(isSystemAdminUser({ role: 'ORGANIZATION_OWNER' }, null), false);
  assert.equal(isSystemAdminUser({ role: 'ADMIN' }, null), false);
  assert.equal(isSystemAdminUser({ role: 'ACCOUNTANT' }, null), false);
  assert.equal(isSystemAdminUser({ role: 'SYSTEM_ADMIN' }, null), true);
  assert.equal(isSystemAdminUser(null, { user: { roles: ['ROLE_SYSTEM_ADMIN'] } }), true);
});

test('TaxComplianceSettings gates approval behind isSystemAdmin and documents two-person internal approval', () => {
  const pagePath = path.resolve(import.meta.dirname, '../pages/TaxComplianceSettings.jsx');
  const source = fs.readFileSync(pagePath, 'utf8');
  assert.match(source, /\{isSystemAdmin && \(/);
  assert.match(source, /Internal Two-Person Approval Workflow/);
  assert.match(source, /Does Not Verify Live IRIS Portal/);
  assert.match(source, /platformIris\?\.approvalStatus \|\| 'NOT_CONFIGURED'/);
  assert.match(source, /!platformForm\.approvalReference\.trim\(\)/);
});

test('getEInvoiceStatusMeta maps all 7 E-Invoice lifecycle statuses clearly', () => {
  assert.equal(getEInvoiceStatusMeta('NOT_REQUESTED').label, 'Not Generated');
  assert.equal(getEInvoiceStatusMeta('QUEUED').label, 'Queued');
  assert.equal(getEInvoiceStatusMeta('PROCESSING').label, 'Processing');
  assert.equal(getEInvoiceStatusMeta('GENERATED').label, 'Generated');
  assert.equal(getEInvoiceStatusMeta('FAILED').label, 'Failed');
  assert.equal(getEInvoiceStatusMeta('RECONCILIATION_REQUIRED').label, 'Unknown / Reconciliation Required');
  assert.equal(getEInvoiceStatusMeta('CANCELLED').label, 'Cancelled');
});

test('canGenerateEInvoiceForInvoice blocks QUEUED, PROCESSING, and RECONCILIATION_REQUIRED; canReconcile allows RECONCILIATION_REQUIRED without IRN', () => {
  assert.equal(canGenerateEInvoiceForInvoice(true, { status: 'POSTED', einvoiceStatus: 'QUEUED' }), false);
  assert.equal(canGenerateEInvoiceForInvoice(true, { status: 'POSTED', einvoiceStatus: 'PROCESSING' }), false);
  assert.equal(canGenerateEInvoiceForInvoice(true, { status: 'POSTED', einvoiceStatus: 'RECONCILIATION_REQUIRED' }), false);
  assert.equal(canGenerateEInvoiceForInvoice(true, { status: 'POSTED', einvoiceStatus: 'FAILED' }), true);

  assert.equal(canReconcileEInvoiceForInvoice(true, { einvoiceStatus: 'RECONCILIATION_REQUIRED', irn: null }), true);
  assert.equal(canReconcileEInvoiceForInvoice(true, { einvoiceStatus: 'CANCELLED', irn: 'IRN-1' }), false);
});

test('SalesInvoiceDetails downloads real PDF instead of calling window.print() for Download PDF / E-Invoice PDF', () => {
  const detailsPath = path.resolve(import.meta.dirname, '../../sales/pages/SalesInvoiceDetails.jsx');
  const overviewPath = path.resolve(import.meta.dirname, '../../sales/components/sales-invoice-details/SalesInvoiceOverviewTab.jsx');
  const detailsSrc = fs.readFileSync(detailsPath, 'utf8');
  const overviewSrc = fs.readFileSync(overviewPath, 'utf8');

  assert.match(detailsSrc, /salesInvoicesApi\.downloadPdf\(inv\.id, companyId\)/);
  assert.doesNotMatch(detailsSrc, /label:\s*'Download PDF',\s*onClick:\s*\(\)\s*=>\s*window\.print\(\)/);
  assert.doesNotMatch(detailsSrc, /Download eInvoice/);
  assert.match(overviewSrc, /Signed QR Code Payload/);
  assert.match(overviewSrc, /getEInvoiceStatusMeta/);
});

test('SalesSettings includes Tax & Compliance tab and embeds TaxComplianceSettings cleanly', () => {
  const salesSettingsPath = path.resolve(import.meta.dirname, '../pages/SalesSettings.jsx');
  const taxPagePath = path.resolve(import.meta.dirname, '../pages/TaxComplianceSettings.jsx');
  const salesSrc = fs.readFileSync(salesSettingsPath, 'utf8');
  const taxSrc = fs.readFileSync(taxPagePath, 'utf8');

  assert.match(salesSrc, /value:\s*'TAX_COMPLIANCE',\s*label:\s*'Tax & Compliance'/);
  assert.match(salesSrc, /isTaxComplianceTab/);
  assert.match(salesSrc, /<TaxComplianceSettings\s+embedded\s*\/>/);
  assert.match(salesSrc, /useSearchParams/);
  assert.match(taxSrc, /export default function TaxComplianceSettings\(\{\s*embedded\s*=\s*false\s*\}\s*=\s*\{\}\)/);
  assert.doesNotMatch(taxSrc, /\b(indigo|purple|violet)-\d+/);
  assert.match(taxSrc, /import Button from '\.\.\/\.\.\/\.\.\/components\/common\/Button'/);
  assert.match(taxSrc, /import \{ Card \} from '\.\.\/\.\.\/\.\.\/components\/common\/Card'/);
  assert.match(taxSrc, /import Badge from '\.\.\/\.\.\/\.\.\/components\/common\/Badge'/);

  const sidebarPath = path.resolve(import.meta.dirname, '../../../layouts/dynamicSidebarConfig.js');
  const sidebarSrc = fs.readFileSync(sidebarPath, 'utf8');
  assert.doesNotMatch(sidebarSrc, /acc-set-tax-compliance/);
});
