import React, { useEffect, useMemo, useState } from 'react';
import {
  ShieldCheck,
  ShieldAlert,
  FileCheck2,
  Building2,
  KeyRound,
  Save,
  AlertTriangle,
  CheckCircle2,
  Lock,
} from 'lucide-react';
import { useAppDispatch, useAppSelector } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import { selectCurrentUser, selectAuthContext } from '../../auth/authSlice';
import { selectSelectedCompany } from '../../company-management/companySlice';
import { SettingsNavbar } from '../../../components/settings/SettingsNavbar';
import Modal from '../../../components/common/Modal';
import {
  isEInvoiceFeatureEnabled,
  getDefaultProviderForEnvironment,
  SANDBOX_PROVIDER_OPTIONS,
  PRODUCTION_PROVIDER_OPTIONS,
  isSystemAdminUser,
} from '../../../utils/einvoiceHelper';
import {
  useGetGstRegistrationsQuery,
  useGetOrgEInvoiceSettingQuery,
  useUpdateOrgEInvoiceSettingMutation,
  useGetEInvoiceConfigQuery,
  useSaveEInvoiceConfigMutation,
  useGetIrisReadinessQuery,
  useGetPlatformIrpConfigQuery,
  useSavePlatformIrpConfigMutation,
  useRotatePlatformIrpCredentialsMutation,
  useUpdatePlatformIrpApprovalMutation,
} from '../../../api/account/accounting.api';

export default function TaxComplianceSettings() {
  const dispatch = useAppDispatch();
  const currentUser = useAppSelector(selectCurrentUser);
  const authContext = useAppSelector(selectAuthContext);
  const selectedCompany = useAppSelector(selectSelectedCompany);

  const companyId = selectedCompany?.id || currentUser?.companyId || null;

  const {
    data: orgSettingRes,
    isLoading: isLoadingSetting,
    isFetching: isFetchingSetting,
    refetch: refetchOrgSetting,
  } = useGetOrgEInvoiceSettingQuery({ companyId }, { skip: !companyId });

  const orgSetting = orgSettingRes?.data || orgSettingRes || { einvoiceEnabled: false };
  const einvoiceEnabled = isEInvoiceFeatureEnabled(orgSetting);

  const [updateOrgEInvoiceSetting, { isLoading: isToggling }] = useUpdateOrgEInvoiceSettingMutation();

  const [confirmOpen, setConfirmOpen] = useState(false);
  const [pendingEnableValue, setPendingEnableValue] = useState(false);
  const [toggleReason, setToggleReason] = useState('');
  const [toggleError, setToggleError] = useState('');

  // Company GST Registrations
  const { data: gstRegsRes, isLoading: isLoadingGstRegs } = useGetGstRegistrationsQuery(
    { companyId, page: 0, size: 100 },
    { skip: !companyId }
  );

  const gstRegistrations = useMemo(() => {
    const raw = gstRegsRes?.data?.content || gstRegsRes?.content || gstRegsRes?.data || gstRegsRes || [];
    return Array.isArray(raw) ? raw.filter((r) => !r.isDeleted) : [];
  }, [gstRegsRes]);

  const [selectedGstId, setSelectedGstId] = useState('');
  const [environment, setEnvironment] = useState('SANDBOX');

  useEffect(() => {
    if (!selectedGstId && gstRegistrations.length > 0) {
      const def = gstRegistrations.find((g) => g.isDefault) || gstRegistrations[0];
      setSelectedGstId(def?.id || '');
    }
  }, [gstRegistrations, selectedGstId]);

  const { data: configRes, isFetching: isFetchingConfig } = useGetEInvoiceConfigQuery(
    { companyId, gstRegistrationId: selectedGstId, environment },
    { skip: !companyId || !selectedGstId }
  );

  const { data: irisReadinessRes, isFetching: isFetchingIrisReadiness, refetch: refetchIrisReadiness } = useGetIrisReadinessQuery(
    { companyId, environment },
    { skip: !companyId }
  );
  const irisReadiness = irisReadinessRes?.data || irisReadinessRes || null;

  const isSystemAdmin = isSystemAdminUser(currentUser, authContext);
  const { data: platformIrisRes, refetch: refetchPlatformIris } = useGetPlatformIrpConfigQuery(
    { environment },
    { skip: !isSystemAdmin }
  );
  const platformIris = platformIrisRes?.data || platformIrisRes || null;

  const [savePlatformIrpConfig, { isLoading: isSavingPlatformIris }] = useSavePlatformIrpConfigMutation();
  const [rotatePlatformIrpCredentials, { isLoading: isRotatingPlatformIris }] = useRotatePlatformIrpCredentialsMutation();
  const [updatePlatformIrpApproval, { isLoading: isUpdatingPlatformApproval }] = useUpdatePlatformIrpApprovalMutation();

  const [platformForm, setPlatformForm] = useState({
    portalBaseUrl: '',
    coreBaseUrl: '',
    portalId: '',
    portalUsername: '',
    portalPassword: '',
    coreClientId: '',
    coreClientSecret: '',
    approvalReference: '',
    verifiedApprovalRecordConfirmed: false,
  });

  useEffect(() => {
    if (platformIris) {
      setPlatformForm((prev) => ({
        ...prev,
        portalBaseUrl: platformIris.portalBaseUrl || '',
        coreBaseUrl: platformIris.coreBaseUrl || '',
        portalId: '',
        portalUsername: '',
        portalPassword: '',
        coreClientId: '',
        coreClientSecret: '',
        approvalReference: platformIris.approvalReference || '',
        verifiedApprovalRecordConfirmed: false,
      }));
    }
  }, [platformIris, environment]);

  const handleSavePlatformIris = async (e) => {
    e.preventDefault();
    try {
      await savePlatformIrpConfig({
        environment,
        portalBaseUrl: platformForm.portalBaseUrl.trim(),
        coreBaseUrl: platformForm.coreBaseUrl.trim(),
        portalId: platformForm.portalId.trim() || undefined,
        portalUsername: platformForm.portalUsername.trim() || undefined,
        portalPassword: platformForm.portalPassword.trim() || undefined,
        coreClientId: platformForm.coreClientId.trim() || undefined,
        coreClientSecret: platformForm.coreClientSecret.trim() || undefined,
      }).unwrap();
      dispatch(addAlert({ type: 'success', message: `Platform IRIS (${environment}) configuration saved.` }));
      setPlatformForm((p) => ({
        ...p,
        portalId: '',
        portalUsername: '',
        portalPassword: '',
        coreClientId: '',
        coreClientSecret: '',
      }));
      refetchPlatformIris();
      refetchIrisReadiness();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: err?.data?.message || 'Failed to save platform IRIS config.' }));
    }
  };

  const handleRotatePlatformIris = async () => {
    try {
      await rotatePlatformIrpCredentials({ environment, remarks: 'Manual rotation from System Admin UI' }).unwrap();
      dispatch(addAlert({ type: 'success', message: `Platform IRIS (${environment}) credentials rotated.` }));
      refetchPlatformIris();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: err?.data?.message || 'Failed to rotate platform credentials.' }));
    }
  };

  const handleUpdatePlatformApproval = async (approvalStatus) => {
    try {
      await updatePlatformIrpApproval({
        environment,
        approvalStatus,
        approvalReference: platformForm.approvalReference.trim(),
        verifiedApprovalRecordConfirmed: platformForm.verifiedApprovalRecordConfirmed,
      }).unwrap();
      dispatch(addAlert({ type: 'success', message: `Platform IRIS (${environment}) approval updated to ${approvalStatus}.` }));
      refetchPlatformIris();
      refetchIrisReadiness();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: err?.data?.message || 'Failed to update approval status.' }));
    }
  };

  const [saveEInvoiceConfig, { isLoading: isSavingConfig }] = useSaveEInvoiceConfigMutation();

  const [formState, setFormState] = useState({
    providerName: 'MOCK',
    clientId: '',
    clientSecret: '',
    portalUsername: '',
    portalPassword: '',
    isActive: true,
    autoGenerateOnApproval: false,
  });
  const [configError, setConfigError] = useState('');

  useEffect(() => {
    const cfg = configRes?.data || configRes;
    if (cfg) {
      setFormState({
        providerName:
          cfg.providerName || getDefaultProviderForEnvironment(environment),
        clientId: cfg.clientId || '',
        clientSecret: '',
        portalUsername: cfg.portalUsername || '',
        portalPassword: '',
        isActive: cfg.isActive !== undefined ? Boolean(cfg.isActive) : environment === 'SANDBOX',
        autoGenerateOnApproval: Boolean(cfg.autoGenerateOnApproval),
      });
    } else {
      setFormState({
        providerName: getDefaultProviderForEnvironment(environment),
        clientId: '',
        clientSecret: '',
        portalUsername: '',
        portalPassword: '',
        isActive: false,
        autoGenerateOnApproval: false,
      });
    }
    setConfigError('');
  }, [configRes, environment, selectedGstId]);

  const openToggleConfirm = (nextEnabled) => {
    setPendingEnableValue(nextEnabled);
    setToggleReason('');
    setToggleError('');
    setConfirmOpen(true);
  };

  const handleConfirmToggle = async () => {
    setToggleError('');
    try {
      await updateOrgEInvoiceSetting({
        companyId,
        enabled: pendingEnableValue,
        reason: toggleReason.trim() || undefined,
      }).unwrap();
      dispatch(addAlert({
        type: 'success',
        message: pendingEnableValue
          ? 'Organization E-Invoice has been enabled.'
          : 'Organization E-Invoice has been disabled. Existing IRNs remain preserved.',
      }));
      setConfirmOpen(false);
      refetchOrgSetting();
    } catch (err) {
      const msg =
        err?.data?.message ||
        err?.message ||
        'Failed to update organization E-Invoice setting.';
      setToggleError(msg);
    }
  };

  const handleSaveConfig = async (e) => {
    e.preventDefault();
    setConfigError('');
    if (!einvoiceEnabled) {
      setConfigError('Enable E-Invoice at the organization level before saving provider credentials.');
      return;
    }
    if (!selectedGstId) {
      setConfigError('Please select a company GST registration.');
      return;
    }
    try {
      await saveEInvoiceConfig({
        companyId,
        gstRegistrationId: selectedGstId,
        environment,
        providerName: formState.providerName,
        clientId: formState.clientId.trim(),
        clientSecret: formState.clientSecret.trim() || undefined,
        portalUsername: formState.portalUsername.trim(),
        portalPassword: formState.portalPassword.trim() || undefined,
        isActive: formState.isActive,
        autoGenerateOnApproval: formState.autoGenerateOnApproval,
      }).unwrap();
      dispatch(addAlert({
        type: 'success',
        message: `${environment} E-Invoice configuration saved.`,
      }));
      setFormState((prev) => ({ ...prev, clientSecret: '', portalPassword: '' }));
    } catch (err) {
      const msg =
        err?.data?.message ||
        err?.message ||
        'Failed to save E-Invoice provider configuration.';
      setConfigError(msg);
    }
  };

  const providerOptions = environment === 'PRODUCTION' ? PRODUCTION_PROVIDER_OPTIONS : SANDBOX_PROVIDER_OPTIONS;
  const orgName = authContext?.organization?.name || selectedCompany?.name || 'Current Organization';

  return (
    <div className="min-h-screen bg-slate-50 pb-12">
      <SettingsNavbar />

      <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 pt-6 space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div>
            <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
              <FileCheck2 className="w-6 h-6 text-indigo-600" />
              Tax & Compliance — E-Invoice
            </h1>
            <p className="text-sm text-slate-600 mt-1">
              Manage organization-wide E-Invoice activation and company-specific GSTIN / NIC credentials.
            </p>
          </div>
          <span
            className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold border ${
              einvoiceEnabled
                ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                : 'bg-slate-100 text-slate-700 border-slate-300'
            }`}
          >
            {einvoiceEnabled ? (
              <>
                <CheckCircle2 className="w-3.5 h-3.5" />
                E-Invoice Enabled
              </>
            ) : (
              <>
                <Lock className="w-3.5 h-3.5" />
                E-Invoice Disabled (Default)
              </>
            )}
          </span>
        </div>

        {/* Organization-Level Toggle Card */}
        <div className="bg-white rounded-xl border border-slate-200 shadow-sm p-6">
          <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                {einvoiceEnabled ? (
                  <ShieldCheck className="w-5 h-5 text-emerald-600" />
                ) : (
                  <ShieldAlert className="w-5 h-5 text-amber-600" />
                )}
                <h2 className="text-base font-semibold text-slate-900">
                  Organization E-Invoice Activation ({orgName})
                </h2>
              </div>
              <p className="text-sm text-slate-600 max-w-2xl">
                This setting applies across all companies in your organization. By default, E-Invoice is{' '}
                <strong>OFF</strong>. Disabling E-Invoice blocks all new IRN generation, cancellation, and
                reconciliation requests while preserving existing IRNs, signed QR codes, and audit history.
              </p>
              {orgSetting?.updatedAt && (
                <p className="text-xs text-slate-500 pt-1">
                  Last updated {new Date(orgSetting.updatedAt).toLocaleString()}
                  {orgSetting.updatedByName ? ` by ${orgSetting.updatedByName}` : ''}
                </p>
              )}
            </div>

            <div className="flex items-center gap-3 shrink-0">
              {isLoadingSetting || isFetchingSetting ? (
                <span className="text-xs text-slate-500">Loading...</span>
              ) : einvoiceEnabled ? (
                <button
                  type="button"
                  onClick={() => openToggleConfirm(false)}
                  disabled={isToggling}
                  className="px-4 py-2 text-sm font-medium rounded-lg border border-red-300 text-red-700 bg-red-50 hover:bg-red-100 transition disabled:opacity-50"
                >
                  Disable E-Invoice
                </button>
              ) : (
                <button
                  type="button"
                  onClick={() => openToggleConfirm(true)}
                  disabled={isToggling}
                  className="px-4 py-2 text-sm font-medium rounded-lg bg-indigo-600 text-white hover:bg-indigo-700 transition disabled:opacity-50"
                >
                  Enable E-Invoice
                </button>
              )}
            </div>
          </div>
        </div>

        {/* Company GSTIN & Provider Configuration Card */}
        <div className="bg-white rounded-xl border border-slate-200 shadow-sm p-6 space-y-5">
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 border-b border-slate-100 pb-4">
            <div>
              <h2 className="text-base font-semibold text-slate-900 flex items-center gap-2">
                <Building2 className="w-5 h-5 text-indigo-600" />
                Company GSTIN &amp; NIC Provider Credentials
              </h2>
              <p className="text-xs text-slate-500 mt-0.5">
                Configure separate Sandbox and Production IRP/GSP credentials per company GSTIN.
              </p>
            </div>

            <div className="inline-flex rounded-lg border border-slate-200 bg-slate-100 p-0.5">
              {['SANDBOX', 'PRODUCTION'].map((env) => (
                <button
                  key={env}
                  type="button"
                  onClick={() => setEnvironment(env)}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-md transition ${
                    environment === env
                      ? 'bg-white text-indigo-700 shadow-sm'
                      : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  {env === 'SANDBOX' ? 'Sandbox' : 'Production'}
                </button>
              ))}
            </div>
          </div>

          {!einvoiceEnabled && (
            <div className="flex items-start gap-3 p-4 rounded-lg bg-amber-50 border border-amber-200 text-amber-900 text-sm">
              <AlertTriangle className="w-5 h-5 text-amber-600 shrink-0 mt-0.5" />
              <div>
                <p className="font-medium">E-Invoice is currently disabled for this organization.</p>
                <p className="text-xs text-amber-800 mt-0.5">
                  Enable E-Invoice above to configure GSTIN provider credentials or generate/cancel IRNs on
                  Sales Invoices. Existing IRNs and signed QR codes remain viewable on invoices.
                </p>
              </div>
            </div>
          )}

          {configError && (
            <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-sm text-red-700">
              {configError}
            </div>
          )}

          <form onSubmit={handleSaveConfig} className="space-y-4">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">
                  Company GST Registration (GSTIN)
                </label>
                <select
                  value={selectedGstId}
                  onChange={(e) => setSelectedGstId(e.target.value)}
                  disabled={!einvoiceEnabled || isLoadingGstRegs}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white disabled:bg-slate-100"
                >
                  {gstRegistrations.length === 0 ? (
                    <option value="">No active GST registrations found</option>
                  ) : (
                    gstRegistrations.map((reg) => (
                      <option key={reg.id} value={reg.id}>
                        {reg.gstin} — {reg.legalName || reg.tradeName || 'Primary'}
                        {reg.isDefault ? ' (Default)' : ''}
                      </option>
                    ))
                  )}
                </select>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">
                  IRP / GSP Provider ({environment})
                </label>
                <select
                  value={formState.providerName}
                  onChange={(e) => setFormState((p) => ({ ...p, providerName: e.target.value }))}
                  disabled={!einvoiceEnabled || isFetchingConfig}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white disabled:bg-slate-100"
                >
                  {providerOptions.map((opt) => (
                    <option key={opt.value} value={opt.value} disabled={opt.implemented === false}>
                      {opt.label}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">
                  Client ID
                </label>
                <input
                  type="text"
                  value={formState.clientId}
                  onChange={(e) => setFormState((p) => ({ ...p, clientId: e.target.value }))}
                  disabled={!einvoiceEnabled || formState.providerName === 'MOCK'}
                  placeholder={formState.providerName === 'MOCK' ? 'Not required for Mock' : 'Enter GSP/NIC Client ID'}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">
                  Client Secret (leave blank to keep existing)
                </label>
                <input
                  type="password"
                  value={formState.clientSecret}
                  onChange={(e) => setFormState((p) => ({ ...p, clientSecret: e.target.value }))}
                  disabled={!einvoiceEnabled || formState.providerName === 'MOCK'}
                  placeholder="••••••••"
                  autoComplete="new-password"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">
                  NIC / IRP Portal Username
                </label>
                <input
                  type="text"
                  value={formState.portalUsername}
                  onChange={(e) => setFormState((p) => ({ ...p, portalUsername: e.target.value }))}
                  disabled={!einvoiceEnabled || formState.providerName === 'MOCK'}
                  placeholder={formState.providerName === 'MOCK' ? 'Not required for Mock' : 'Enter IRP API Username'}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700 mb-1">
                  NIC / IRP Portal Password (leave blank to keep existing)
                </label>
                <input
                  type="password"
                  value={formState.portalPassword}
                  onChange={(e) => setFormState((p) => ({ ...p, portalPassword: e.target.value }))}
                  disabled={!einvoiceEnabled || formState.providerName === 'MOCK'}
                  placeholder="••••••••"
                  autoComplete="new-password"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-6 pt-2">
              <label className="inline-flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={formState.isActive}
                  onChange={(e) => setFormState((p) => ({ ...p, isActive: e.target.checked }))}
                  disabled={!einvoiceEnabled}
                  className="rounded border-slate-300 text-indigo-600"
                />
                Active for {environment}
              </label>

              <label className="inline-flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={formState.autoGenerateOnApproval}
                  onChange={(e) =>
                    setFormState((p) => ({ ...p, autoGenerateOnApproval: e.target.checked }))
                  }
                  disabled={!einvoiceEnabled}
                  className="rounded border-slate-300 text-indigo-600"
                />
                Auto-generate IRN on invoice approval
              </label>
            </div>

            <div className="flex justify-end pt-2">
              <button
                type="submit"
                disabled={!einvoiceEnabled || isSavingConfig || !selectedGstId}
                className="inline-flex items-center gap-2 px-4 py-2 text-sm font-medium rounded-lg bg-indigo-600 text-white hover:bg-indigo-700 transition disabled:opacity-50"
              >
                <Save className="w-4 h-4" />
                {isSavingConfig ? 'Saving...' : `Save ${environment} Config`}
              </button>
            </div>
          </form>
        </div>

        {/* IRIS IRP Platform Readiness Card (Phase 2 Foundation - Read-Only) */}
        <div className="bg-white rounded-xl border border-slate-200 shadow-sm p-6 space-y-3">
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
            <div>
              <h2 className="text-base font-semibold text-slate-900">
                IRIS IRP Platform Integrator Readiness ({environment})
              </h2>
              <p className="text-xs text-slate-500 mt-0.5">
                Platform API Integrator credentials and approval status (separate from customer GSTIN credentials).
              </p>
            </div>
            <span
              className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold border ${
                irisReadiness?.readyForOnboarding
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                  : 'bg-amber-50 text-amber-800 border-amber-200'
              }`}
            >
              {isFetchingIrisReadiness
                ? 'Checking...'
                : irisReadiness?.readyForOnboarding
                ? 'Platform Ready'
                : irisReadiness?.statusCode || 'IRIS_PLATFORM_NOT_CONFIGURED'}
            </span>
          </div>

          <p className="text-sm text-slate-700">
            {irisReadiness?.message ||
              'Platform IRIS API Integrator onboarding is not yet configured or approved.'}
          </p>

          {Array.isArray(irisReadiness?.missingConfigurationFields) &&
            irisReadiness.missingConfigurationFields.length > 0 && (
              <div className="p-3 rounded-lg bg-slate-50 border border-slate-200 text-xs text-slate-700">
                <p className="font-semibold mb-1">Missing Platform Configuration Fields:</p>
                <div className="flex flex-wrap gap-1.5">
                  {irisReadiness.missingConfigurationFields.map((field) => (
                    <code
                      key={field}
                      className="px-2 py-0.5 rounded bg-white border border-slate-200 text-slate-800"
                    >
                      {field}
                    </code>
                  ))}
                </div>
              </div>
            )}
        </div>

        {/* System Admin-only Platform IRIS Configuration */}
        {isSystemAdmin && (
          <div className="bg-white rounded-xl border border-indigo-200 shadow-sm p-6 space-y-4">
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 border-b border-slate-100 pb-3">
              <div>
                <h2 className="text-base font-semibold text-slate-900">
                  System Admin: Platform IRIS IRP Integrator Configuration ({environment})
                </h2>
                <p className="text-xs text-slate-500 mt-0.5">
                  Encrypted at rest in database. Only configured flags and masked values are returned.
                </p>
              </div>
              <span className="px-2.5 py-1 rounded-full text-xs font-semibold bg-indigo-50 text-indigo-700 border border-indigo-200">
                {platformIris?.approvalStatus || 'NOT_CONFIGURED'}
              </span>
            </div>

            <form onSubmit={handleSavePlatformIris} className="space-y-3">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">Portal Base URL</label>
                  <input
                    type="text"
                    value={platformForm.portalBaseUrl}
                    onChange={(e) => setPlatformForm((p) => ({ ...p, portalBaseUrl: e.target.value }))}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">Core Base URL</label>
                  <input
                    type="text"
                    value={platformForm.coreBaseUrl}
                    onChange={(e) => setPlatformForm((p) => ({ ...p, coreBaseUrl: e.target.value }))}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">
                    Portal ID {platformIris?.hasPortalId ? `(${platformIris.maskedPortalId})` : ''}
                  </label>
                  <input
                    type="password"
                    value={platformForm.portalId}
                    onChange={(e) => setPlatformForm((p) => ({ ...p, portalId: e.target.value }))}
                    placeholder="Leave blank to keep existing"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">
                    Portal Username {platformIris?.hasPortalUsername ? `(${platformIris.maskedPortalUsername})` : ''}
                  </label>
                  <input
                    type="password"
                    value={platformForm.portalUsername}
                    onChange={(e) => setPlatformForm((p) => ({ ...p, portalUsername: e.target.value }))}
                    placeholder="Leave blank to keep existing"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">
                    Portal Password {platformIris?.hasPortalPassword ? '(Configured)' : '(Not Set)'}
                  </label>
                  <input
                    type="password"
                    value={platformForm.portalPassword}
                    onChange={(e) => setPlatformForm((p) => ({ ...p, portalPassword: e.target.value }))}
                    placeholder="Leave blank to keep existing"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">
                    Core Client ID {platformIris?.hasCoreClientId ? `(${platformIris.maskedCoreClientId})` : ''}
                  </label>
                  <input
                    type="password"
                    value={platformForm.coreClientId}
                    onChange={(e) => setPlatformForm((p) => ({ ...p, coreClientId: e.target.value }))}
                    placeholder="Leave blank to keep existing"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">
                    Core Client Secret {platformIris?.hasCoreClientSecret ? '(Configured)' : '(Not Set)'}
                  </label>
                  <input
                    type="password"
                    value={platformForm.coreClientSecret}
                    onChange={(e) => setPlatformForm((p) => ({ ...p, coreClientSecret: e.target.value }))}
                    placeholder="Leave blank to keep existing"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              </div>

              <div className="flex flex-wrap gap-2 justify-end">
                <button
                  type="button"
                  onClick={handleRotatePlatformIris}
                  disabled={isRotatingPlatformIris || !platformIris?.configured}
                  className="px-3 py-2 text-xs font-medium rounded-lg border border-slate-300 text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                >
                  {isRotatingPlatformIris ? 'Rotating...' : 'Rotate Credentials'}
                </button>
                <button
                  type="submit"
                  disabled={isSavingPlatformIris}
                  className="px-4 py-2 text-xs font-medium rounded-lg bg-indigo-600 text-white hover:bg-indigo-700 disabled:opacity-50"
                >
                  {isSavingPlatformIris ? 'Saving...' : `Save ${environment} Platform Config`}
                </button>
              </div>
            </form>

            <div className="border-t border-slate-100 pt-3 space-y-2">
              <p className="text-xs font-semibold text-slate-700">
                Internal Two-Person Approval Workflow (Does Not Verify Live IRIS Portal)
              </p>
              <p className="text-xs text-slate-500">
                A second System Admin (different from the creator/last updater) must supply a verified approval
                reference. Checking confirmation alone does not grant approval.
              </p>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-3 items-center">
                <input
                  type="text"
                  value={platformForm.approvalReference}
                  onChange={(e) => setPlatformForm((p) => ({ ...p, approvalReference: e.target.value }))}
                  placeholder="Mandatory IRIS Approval Reference / Ticket ID"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
                <label className="inline-flex items-center gap-2 text-xs text-slate-700">
                  <input
                    type="checkbox"
                    checked={platformForm.verifiedApprovalRecordConfirmed}
                    onChange={(e) =>
                      setPlatformForm((p) => ({ ...p, verifiedApprovalRecordConfirmed: e.target.checked }))
                    }
                    className="rounded border-slate-300 text-indigo-600"
                  />
                  Acknowledge internal two-person approval review
                </label>
              </div>
              <div className="flex gap-2 justify-end">
                <button
                  type="button"
                  onClick={() => handleUpdatePlatformApproval('REVOKED')}
                  disabled={isUpdatingPlatformApproval}
                  className="px-3 py-1.5 text-xs font-medium rounded-lg border border-red-300 text-red-700 hover:bg-red-50"
                >
                  Revoke Approval
                </button>
                <button
                  type="button"
                  onClick={() => handleUpdatePlatformApproval('VERIFIED_APPROVED')}
                  disabled={
                    isUpdatingPlatformApproval ||
                    !platformIris?.configured ||
                    !platformForm.approvalReference.trim() ||
                    !platformForm.verifiedApprovalRecordConfirmed
                  }
                  className="px-3 py-1.5 text-xs font-medium rounded-lg bg-emerald-600 text-white hover:bg-emerald-700 disabled:opacity-50"
                >
                  Approve (Second System Admin)
                </button>
              </div>
            </div>
          </div>
        )}
      </div>

      {/* Enable / Disable Confirmation Modal */}
      <Modal
        isOpen={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        title={pendingEnableValue ? 'Enable Organization E-Invoice?' : 'Disable Organization E-Invoice?'}
        onSave={handleConfirmToggle}
      >
        <div className="space-y-4">
          <div className="flex items-start gap-3 p-3 rounded-lg bg-slate-50 border border-slate-200 text-sm text-slate-700">
            <KeyRound className="w-5 h-5 text-indigo-600 shrink-0 mt-0.5" />
            <p>
              {pendingEnableValue
                ? 'Enabling E-Invoice allows authorized users across all companies in this organization to configure GSTIN provider credentials and generate, cancel, or reconcile IRNs on eligible Sales Invoices.'
                : 'Disabling E-Invoice blocks all new IRN generation, cancellation, and reconciliation requests across the organization. Existing IRNs, signed QR codes, and audit logs remain preserved.'}
            </p>
          </div>

          {toggleError && (
            <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-sm text-red-700">
              {toggleError}
            </div>
          )}

          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">
              Audit Reason (optional)
            </label>
            <input
              type="text"
              value={toggleReason}
              onChange={(e) => setToggleReason(e.target.value)}
              placeholder={
                pendingEnableValue ? 'e.g., Enabling GST E-Invoice compliance' : 'e.g., Pausing E-Invoice operations'
              }
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setConfirmOpen(false)}
              className="px-4 py-2 text-sm font-medium rounded-lg border border-slate-300 text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="button"
              onClick={handleConfirmToggle}
              disabled={isToggling}
              className={`px-4 py-2 text-sm font-medium rounded-lg text-white disabled:opacity-50 ${
                pendingEnableValue
                  ? 'bg-indigo-600 hover:bg-indigo-700'
                  : 'bg-red-600 hover:bg-red-700'
              }`}
            >
              {isToggling
                ? 'Updating...'
                : pendingEnableValue
                ? 'Confirm Enable'
                : 'Confirm Disable'}
            </button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
