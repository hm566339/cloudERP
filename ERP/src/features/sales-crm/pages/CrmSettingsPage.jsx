import React, { useState, useEffect } from 'react';
import { useParams } from 'react-router-dom';
import {
  Settings,
  Save,
  Plus,
  Tag,
  CheckCircle2,
  AlertCircle,
  Sliders,
  Shield,
  Layers,
  Users,
  Bell
} from 'lucide-react';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs from '../../../components/module-tabs';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../../features/notifications/notificationSlice';
import {
  useGetCrmCompanySettingsQuery,
  useUpdateCrmCompanySettingsMutation,
  useGetCrmRoundRobinPoolsQuery,
  useGetCrmLeadSourcesQuery,
  useGetCrmLeadStatusesQuery,
  useGetCrmLostReasonsQuery,
  useGetCrmTagsQuery,
} from '../../../api/sales-crm/crm.api';
import {
  DEFAULT_CRM_SETTINGS,
  normalizeCrmSettingsForm,
  validateCrmSettingsForm,
  buildCrmSettingsPayload,
} from '../utils/crmSettingsHelpers';
import TaxonomyModal from '../components/TaxonomyModal';
import GlobalIntegrationProvidersPage from './GlobalIntegrationProvidersPage';
import GlobalCrmDefaultsPage from './GlobalCrmDefaultsPage';
import { useRBAC } from '../../../utils/rbac';

export default function CrmSettingsPage() {
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const { isSuperAdmin } = useRBAC();
  const [activeTab, setActiveTab] = useState('general');
  const [isTagModalOpen, setIsTagModalOpen] = useState(false);
  const [savedSuccess, setSavedSuccess] = useState(false);
  const [errorMsg, setErrorMsg] = useState(null);

  const { data: settingsRes, refetch: refetchSettings } = useGetCrmCompanySettingsQuery(companyId);
  const { data: poolsRes } = useGetCrmRoundRobinPoolsQuery(companyId);
  const [updateSettings, { isLoading: isSaving }] = useUpdateCrmCompanySettingsMutation();

  const toArray = (res) => {
    if (Array.isArray(res)) return res;
    if (Array.isArray(res?.data)) return res.data;
    if (Array.isArray(res?.data?.content)) return res.data.content;
    return [];
  };

  const { data: sourcesRes } = useGetCrmLeadSourcesQuery(companyId);
  const { data: statusesRes } = useGetCrmLeadStatusesQuery(companyId);
  const { data: reasonsRes } = useGetCrmLostReasonsQuery(companyId);
  const { data: tagsRes, refetch: refetchTags } = useGetCrmTagsQuery(companyId);

  const pools = toArray(poolsRes);
  const sources = toArray(sourcesRes);
  const statuses = toArray(statusesRes);
  const reasons = toArray(reasonsRes);
  const tags = toArray(tagsRes);

  const [formData, setFormData] = useState({ ...DEFAULT_CRM_SETTINGS });

  useEffect(() => {
    const s = settingsRes?.data || (settingsRes?.id ? settingsRes : null);
    if (s) {
      setFormData(normalizeCrmSettingsForm(s));
    }
  }, [settingsRes]);

  const handleSaveSettings = async (e) => {
    e.preventDefault();
    const validationError = validateCrmSettingsForm(formData);
    if (validationError) {
      setErrorMsg(validationError);
      return;
    }
    try {
      setErrorMsg(null);
      await updateSettings({
        companyId,
        data: buildCrmSettingsPayload(formData),
      }).unwrap();
      setSavedSuccess(true);
      setTimeout(() => setSavedSuccess(false), 3000);
      dispatch(addAlert({ type: 'success', message: 'CRM operational settings updated successfully!' }));
      refetchSettings();
    } catch (err) {
      const msg = err?.data?.message || err.message || 'Failed to save settings';
      setErrorMsg(msg);
      dispatch(addAlert({ type: 'error', message: msg }));
    }
  };

  return (
    <div className="flex flex-col h-full bg-zinc-50/50 dark:bg-[#0F1117]">
      <PageHeader
        title="CRM Configuration & Master Taxonomy"
        description="Operational defaults, SLA thresholds, and lead qualification scoring rules"
      />

      <ModuleTabs
        tabs={[
          { key: 'general', label: 'Operational Defaults & SLAs', icon: Sliders },
          { key: 'taxonomy', label: 'Sources, Statuses & Tags', icon: Tag },
          ...(isSuperAdmin
            ? [
                { key: 'providers', label: 'Global Providers (System Admin)', icon: Shield },
                { key: 'systemDefaults', label: 'Global CRM Defaults (System Admin)', icon: Layers },
              ]
            : []),
        ]}
        activeKey={activeTab}
        onTabChange={(tab) => setActiveTab(tab.key)}
      />

      <div className="flex-1 p-6 overflow-auto flex flex-col">
        {activeTab === 'general' && (
          <form onSubmit={handleSaveSettings} className="bg-white dark:bg-[#161922] p-6 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] shadow-sm space-y-6">
            {savedSuccess && (
              <div className="p-3 bg-emerald-50 dark:bg-emerald-950/20 text-emerald-700 border border-emerald-200 rounded-lg text-xs flex items-center gap-2">
                <CheckCircle2 size={15} />
                <span>CRM operational settings updated successfully!</span>
              </div>
            )}

            {errorMsg && (
              <div className="p-3 bg-rose-50 dark:bg-rose-950/20 text-rose-700 border border-rose-200 rounded-lg text-xs flex items-center gap-2">
                <AlertCircle size={15} />
                <span>{errorMsg}</span>
              </div>
            )}

            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              {/* 1. Quotation & Deal Rules */}
              <div className="p-5 bg-zinc-50 dark:bg-[#1C202B] rounded-xl border border-zinc-200 dark:border-[#2A2F3D] space-y-4">
                <h2 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5] flex items-center gap-1.5">
                  <Sliders size={13} /> Quotation &amp; Deal Rules
                </h2>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Default Quotation Validity (Days)
                    </label>
                    <input
                      type="number"
                      min="1"
                      max="365"
                      value={formData.quotationValidityDays}
                      onChange={(e) => setFormData({ ...formData, quotationValidityDays: Number(e.target.value) })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Default Currency
                    </label>
                    <input
                      type="text"
                      maxLength={3}
                      value={formData.baseCurrency}
                      onChange={(e) => setFormData({ ...formData, baseCurrency: e.target.value.toUpperCase() })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white font-mono"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Tax Mode
                    </label>
                    <select
                      value={formData.taxDisplayMode}
                      onChange={(e) => setFormData({ ...formData, taxDisplayMode: e.target.value })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    >
                      <option value="EXCLUSIVE">Exclusive of Tax</option>
                      <option value="INCLUSIVE">Inclusive of Tax</option>
                    </select>
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Max Sales Rep Discount Limit (%)
                    </label>
                    <input
                      type="number"
                      min="0"
                      max="100"
                      step="0.5"
                      value={formData.maxSalesRepDiscountPct}
                      onChange={(e) => setFormData({ ...formData, maxSalesRepDiscountPct: Number(e.target.value) })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>

                  <div className="sm:col-span-2">
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Stale Deal Threshold (Days)
                    </label>
                    <input
                      type="number"
                      min="1"
                      max="365"
                      value={formData.staleDealThresholdDays}
                      onChange={(e) => setFormData({ ...formData, staleDealThresholdDays: Number(e.target.value) })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>
                </div>

                <div className="space-y-2.5 pt-2 border-t border-zinc-200/70 dark:border-[#2A2F3D]">
                  <label className="flex items-center gap-2 text-xs text-zinc-700 dark:text-[#A0A6B5] cursor-pointer">
                    <input
                      type="checkbox"
                      checked={Boolean(formData.autoConvertOnApproval)}
                      onChange={(e) => setFormData({ ...formData, autoConvertOnApproval: e.target.checked })}
                      className="rounded border-zinc-300 dark:border-[#2A2F3D] text-primary"
                    />
                    Auto-convert approved quotations into booked Sales Orders
                  </label>

                  <label className="flex items-center gap-2 text-xs text-zinc-700 dark:text-[#A0A6B5] cursor-pointer">
                    <input
                      type="checkbox"
                      checked={Boolean(formData.requireClosedLostReason)}
                      onChange={(e) => setFormData({ ...formData, requireClosedLostReason: e.target.checked })}
                      className="rounded border-zinc-300 dark:border-[#2A2F3D] text-primary"
                    />
                    Require Reason on Closed-Lost Opportunity
                  </label>
                </div>
              </div>

              {/* 2. SLA, Scoring & Lead Deduplication */}
              <div className="p-5 bg-zinc-50 dark:bg-[#1C202B] rounded-xl border border-zinc-200 dark:border-[#2A2F3D] space-y-4">
                <h2 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5] flex items-center gap-1.5">
                  <Shield size={13} /> SLA, Scoring &amp; Lead Deduplication
                </h2>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Lead Qualification Score Threshold (0 - 100)
                    </label>
                    <input
                      type="number"
                      min="0"
                      max="100"
                      value={formData.leadQualificationScoreThreshold}
                      onChange={(e) => setFormData({ ...formData, leadQualificationScoreThreshold: Number(e.target.value) })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Hot Lead Score Threshold (0 - 100)
                    </label>
                    <input
                      type="number"
                      min="0"
                      max="100"
                      value={formData.hotLeadScoreThreshold}
                      onChange={(e) => setFormData({ ...formData, hotLeadScoreThreshold: Number(e.target.value) })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      First Touch SLA Deadline (Hours)
                    </label>
                    <input
                      type="number"
                      min="1"
                      max="168"
                      value={formData.slaFirstResponseHours}
                      onChange={(e) => setFormData({ ...formData, slaFirstResponseHours: Number(e.target.value) })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Follow-Up Cadence (Days)
                    </label>
                    <input
                      type="number"
                      min="1"
                      max="90"
                      value={formData.followUpCadenceDays}
                      onChange={(e) => setFormData({ ...formData, followUpCadenceDays: Number(e.target.value) })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>

                  <div className="sm:col-span-2">
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Duplicate Lead Handling
                    </label>
                    <select
                      value={formData.duplicateLeadHandling}
                      onChange={(e) => setFormData({ ...formData, duplicateLeadHandling: e.target.value })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    >
                      <option value="MERGE_BY_CONTACT">Merge by Email / Phone</option>
                      <option value="BLOCK">Block Duplicate</option>
                      <option value="ALLOW_WITH_WARNING">Allow with Warning</option>
                    </select>
                  </div>
                </div>
              </div>

              {/* 3. Lead Routing, Automation & SLA Working Hours */}
              <div className="p-5 bg-zinc-50 dark:bg-[#1C202B] rounded-xl border border-zinc-200 dark:border-[#2A2F3D] space-y-4">
                <h2 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5] flex items-center gap-1.5">
                  <Users size={13} /> Lead Routing, Automation &amp; SLA Working Hours
                </h2>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Default Lead Assignment Mode
                    </label>
                    <select
                      value={formData.defaultLeadAssignmentMode}
                      onChange={(e) => setFormData({ ...formData, defaultLeadAssignmentMode: e.target.value })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    >
                      <option value="ROUND_ROBIN_POOL">Round-Robin Pool</option>
                      <option value="SALES_MANAGER">Sales Manager</option>
                      <option value="UNASSIGNED">Unassigned</option>
                    </select>
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Default Round-Robin Pool
                    </label>
                    <select
                      value={formData.defaultRoundRobinPoolId}
                      disabled={formData.defaultLeadAssignmentMode !== 'ROUND_ROBIN_POOL'}
                      onChange={(e) => setFormData({ ...formData, defaultRoundRobinPoolId: e.target.value })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white disabled:opacity-50"
                    >
                      <option value="">Default Inbound Sales Pool</option>
                      {pools.map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.poolName}
                        </option>
                      ))}
                    </select>
                  </div>

                  <div className="sm:col-span-2">
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Working Timezone
                    </label>
                    <select
                      value={formData.workingTimezone}
                      onChange={(e) => setFormData({ ...formData, workingTimezone: e.target.value })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    >
                      <option value="Asia/Kolkata">Asia/Kolkata (IST)</option>
                      <option value="UTC">UTC</option>
                      <option value="America/New_York">America/New_York (EST)</option>
                      <option value="Europe/London">Europe/London (GMT)</option>
                      <option value="Asia/Singapore">Asia/Singapore (SGT)</option>
                    </select>
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Business Hours Start
                    </label>
                    <input
                      type="time"
                      value={formData.businessHoursStart}
                      onChange={(e) => setFormData({ ...formData, businessHoursStart: e.target.value })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>

                  <div>
                    <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                      Business Hours End
                    </label>
                    <input
                      type="time"
                      value={formData.businessHoursEnd}
                      onChange={(e) => setFormData({ ...formData, businessHoursEnd: e.target.value })}
                      className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                    />
                  </div>
                </div>

                <div className="space-y-2.5 pt-2 border-t border-zinc-200/70 dark:border-[#2A2F3D]">
                  <label className="flex items-center gap-2 text-xs text-zinc-700 dark:text-[#A0A6B5] cursor-pointer">
                    <input
                      type="checkbox"
                      checked={Boolean(formData.autoCreateOpportunityOnConversion)}
                      onChange={(e) => setFormData({ ...formData, autoCreateOpportunityOnConversion: e.target.checked })}
                      className="rounded border-zinc-300 dark:border-[#2A2F3D] text-primary"
                    />
                    Auto-create Opportunity on Lead conversion
                  </label>

                  <label className="flex items-center gap-2 text-xs text-zinc-700 dark:text-[#A0A6B5] cursor-pointer">
                    <input
                      type="checkbox"
                      checked={Boolean(formData.autoScheduleStageFollowUpTasks)}
                      onChange={(e) => setFormData({ ...formData, autoScheduleStageFollowUpTasks: e.target.checked })}
                      className="rounded border-zinc-300 dark:border-[#2A2F3D] text-primary"
                    />
                    Auto-schedule Stage Follow-Up tasks
                  </label>
                </div>
              </div>

              {/* 4. Reminders & Notifications */}
              <div className="p-5 bg-zinc-50 dark:bg-[#1C202B] rounded-xl border border-zinc-200 dark:border-[#2A2F3D] space-y-4">
                <h2 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5] flex items-center gap-1.5">
                  <Bell size={13} /> Reminders &amp; Notifications
                </h2>

                <div>
                  <label className="block text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] mb-1">
                    Activity Reminder Lead Time (Minutes Before)
                  </label>
                  <input
                    type="number"
                    min="0"
                    max="1440"
                    value={formData.activityReminderMinutesBefore}
                    onChange={(e) => setFormData({ ...formData, activityReminderMinutesBefore: Number(e.target.value) })}
                    className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-900 dark:text-white"
                  />
                </div>

                <div className="space-y-2.5 pt-2 border-t border-zinc-200/70 dark:border-[#2A2F3D]">
                  <label className="flex items-center gap-2 text-xs text-zinc-700 dark:text-[#A0A6B5] cursor-pointer">
                    <input
                      type="checkbox"
                      checked={Boolean(formData.notifyAssigneeOnLeadOrTask)}
                      onChange={(e) => setFormData({ ...formData, notifyAssigneeOnLeadOrTask: e.target.checked })}
                      className="rounded border-zinc-300 dark:border-[#2A2F3D] text-primary"
                    />
                    Notify assignee on new lead or task assignment
                  </label>
                </div>
              </div>
            </div>

            <div className="flex justify-end pt-3 border-t border-zinc-100 dark:border-[#2A2F3D]">
              <button
                type="submit"
                disabled={isSaving}
                className="btn-primary inline-flex items-center gap-1.5 text-xs font-semibold"
              >
                <Save size={13} />
                {isSaving ? 'Saving Settings...' : 'Save Settings'}
              </button>
            </div>
          </form>
        )}

        {activeTab === 'taxonomy' && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            {/* Custom Tags */}
            <div className="bg-white dark:bg-[#161922] p-6 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] shadow-sm space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h2 className="text-sm font-bold text-zinc-900 dark:text-white">Custom Lead & Deal Tags</h2>
                  <p className="text-xs text-zinc-500">Universal classification badges</p>
                </div>
                <button
                  onClick={() => setIsTagModalOpen(true)}
                  className="flex items-center gap-1 px-3 py-1.5 border border-zinc-300 dark:border-[#2A2F3D] text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-100 dark:hover:bg-[#1C202B] text-xs font-semibold rounded-lg shadow-sm transition-all"
                >
                  <Plus size={12} /> Add Tag
                </button>
              </div>

              <div className="flex flex-wrap gap-2 pt-2">
                {tags.length === 0 ? (
                  <p className="text-xs text-zinc-400">No custom tags created yet.</p>
                ) : (
                  tags.map((tg) => (
                    <span
                      key={tg.id}
                      className="px-2.5 py-1 rounded-full text-xs font-semibold text-white inline-flex items-center gap-1 shadow-sm"
                      style={{ backgroundColor: tg.colorCode || '#6366F1' }}
                    >
                      <Tag size={11} /> {tg.tagName}
                    </span>
                  ))
                )}
              </div>
            </div>

            {/* Lead Statuses */}
            <div className="bg-white dark:bg-[#161922] p-6 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] shadow-sm space-y-4">
              <h2 className="text-sm font-bold text-zinc-900 dark:text-white">Active Lead Statuses</h2>
              <div className="divide-y divide-zinc-200 dark:divide-[#2A2F3D] text-xs">
                {statuses.map((s) => (
                  <div key={s.id} className="py-2.5 flex items-center justify-between">
                    <span className="font-semibold text-zinc-800 dark:text-[#E6E8EE]">{s.statusName}</span>
                    <span className="text-[11px] font-mono text-zinc-400 uppercase">{s.category}</span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'providers' && (
          <div className="flex-1 -m-6 flex flex-col">
            <GlobalIntegrationProvidersPage />
          </div>
        )}

        {activeTab === 'systemDefaults' && (
          <div className="flex-1 -m-6 flex flex-col">
            <GlobalCrmDefaultsPage />
          </div>
        )}
      </div>

      <TaxonomyModal
        isOpen={isTagModalOpen}
        onClose={() => setIsTagModalOpen(false)}
        companyId={companyId}
        onSuccess={() => refetchTags()}
      />
    </div>
  );
}
