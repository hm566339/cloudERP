import React, { useState, useEffect } from 'react';
import { useParams } from 'react-router-dom';
import { Building2, CheckCircle2 } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs, { hrTabs } from '../../../components/module-tabs';
import { Button, FormField, Input } from '../../../components/common';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import { extractHrApiError } from '../components/HrCrudModal';
import useHrPermissions from '../hooks/useHrPermissions';
import {
  useGetBranchesQuery, useCreateBranchMutation, useUpdateBranchMutation, useDeleteBranchMutation,
  useGetDepartmentsQuery, useCreateDepartmentMutation, useUpdateDepartmentMutation, useDeleteDepartmentMutation,
  useGetDesignationsQuery, useCreateDesignationMutation, useUpdateDesignationMutation, useDeleteDesignationMutation,
  useGetShiftsQuery, useCreateShiftMutation, useUpdateShiftMutation, useDeleteShiftMutation,
  useGetHrCompanySettingsQuery, useUpsertHrCompanySettingsMutation, useAssignPrimaryShiftMutation,
} from '../../../api/hr';

const SUB_TABS = [
  { key: 'branches', label: 'Branches' },
  { key: 'departments', label: 'Departments' },
  { key: 'designations', label: 'Designations' },
  { key: 'shifts', label: 'Shifts' },
  { key: 'settings', label: 'HR Settings' },
];

export default function HrOrganizationPage({ initialTab = 'branches' }) {
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const { org: perms, settings: settingsPerms } = useHrPermissions();
  const [activeTab, setActiveTab] = useState(initialTab);

  const { data: settingsRes, refetch: refetchSettings } = useGetHrCompanySettingsQuery({ companyId });
  const [upsertSettings, { isLoading: isSavingSettings }] = useUpsertHrCompanySettingsMutation();
  const [assignPrimaryShift] = useAssignPrimaryShiftMutation();

  const [settingsForm, setSettingsForm] = useState({
    employeeIdPrefix: 'EMP-',
    employeeIdSeq: 1,
    defaultShiftId: '',
    workingDaysPerMonth: 26,
    payrollCutoffDay: 25,
    faceRecognitionThreshold: 0.85,
    livenessRequired: true,
    duplicatePunchWindowMinutes: 5,
  });

  useEffect(() => {
    const s = settingsRes?.data || settingsRes;
    if (s && typeof s === 'object' && !Array.isArray(s)) {
      setSettingsForm({
        employeeIdPrefix: s.employeeIdPrefix ?? 'EMP-',
        employeeIdSeq: s.employeeIdSeq ?? 1,
        defaultShiftId: s.defaultShiftId ?? '',
        workingDaysPerMonth: s.workingDaysPerMonth ?? 26,
        payrollCutoffDay: s.payrollCutoffDay ?? 25,
        faceRecognitionThreshold: s.faceRecognitionThreshold ?? 0.85,
        livenessRequired: s.livenessRequired ?? true,
        duplicatePunchWindowMinutes: s.duplicatePunchWindowMinutes ?? 5,
      });
    }
  }, [settingsRes]);

  const handleSaveSettings = async (e) => {
    e.preventDefault();
    try {
      await upsertSettings({
        companyId,
        data: {
          ...settingsForm,
          employeeIdSeq: Number(settingsForm.employeeIdSeq) || 1,
          workingDaysPerMonth: Number(settingsForm.workingDaysPerMonth) || 26,
          payrollCutoffDay: Number(settingsForm.payrollCutoffDay) || 25,
          faceRecognitionThreshold: Number(settingsForm.faceRecognitionThreshold) || 0.85,
          duplicatePunchWindowMinutes: Number(settingsForm.duplicatePunchWindowMinutes) || 5,
          defaultShiftId: settingsForm.defaultShiftId || null,
        },
      }).unwrap();
      dispatch(addAlert({ type: 'success', message: 'HR company settings saved.' }));
      refetchSettings();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, 'Failed to save HR settings.') }));
    }
  };

  const handleSetPrimaryShift = async (row) => {
    try {
      await assignPrimaryShift({ shiftId: row.id, companyId }).unwrap();
      dispatch(addAlert({ type: 'success', message: `Primary shift set to "${row.name}".` }));
      refetchSettings();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, 'Failed to set primary shift.') }));
    }
  };

  return (
    <div className="space-y-4">
      <PageHeader
        title="Organization & Shifts"
        description="Configure branches, department hierarchy, cost centers, designations, shift schedules, and HR company settings."
        icon={Building2}
      />

      <ModuleTabs tabs={hrTabs} module="HR" />

      <div className="px-3 sm:px-5 space-y-4 pb-6">
        <div className="flex flex-wrap gap-2 border-b border-zinc-200 dark:border-[#2A2F3D] pb-2">
          {SUB_TABS.map((t) => (
            <button
              key={t.key}
              type="button"
              onClick={() => setActiveTab(t.key)}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-colors ${
                activeTab === t.key
                  ? 'bg-primary text-white'
                  : 'bg-zinc-100 text-zinc-700 hover:bg-zinc-200 dark:bg-[#1D212C] dark:text-[#A0A6B5] dark:hover:bg-[#252A38]'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>

        {activeTab === 'branches' && (
          <HrResourceTab
            title="Branches"
            entityName="Branch"
            companyId={companyId}
            useListQuery={useGetBranchesQuery}
            useCreateMutation={useCreateBranchMutation}
            useUpdateMutation={useUpdateBranchMutation}
            useDeleteMutation={useDeleteBranchMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'code', label: 'Code', sortable: true },
              { id: 'name', label: 'Branch Name', sortable: true },
              { id: 'city', label: 'City' },
              { id: 'state', label: 'State' },
              { id: 'isHeadOffice', label: 'HQ', render: (v) => (v ? 'Yes' : 'No') },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'code', label: 'Branch Code', required: true },
              { name: 'name', label: 'Branch Name', required: true },
              { name: 'addressLine1', label: 'Address Line 1' },
              { name: 'city', label: 'City' },
              { name: 'state', label: 'State' },
              { name: 'country', label: 'Country', defaultValue: 'India' },
              { name: 'postalCode', label: 'Postal Code' },
              { name: 'phone', label: 'Phone' },
              { name: 'email', label: 'Email', type: 'email' },
              { name: 'timezone', label: 'Timezone', defaultValue: 'Asia/Kolkata' },
              { name: 'inventoryWarehouseId', label: 'Inventory Warehouse ID (UUID)' },
              { name: 'isHeadOffice', label: 'Head Office', type: 'checkbox', defaultValue: false },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'departments' && (
          <HrResourceTab
            title="Departments"
            entityName="Department"
            companyId={companyId}
            useListQuery={useGetDepartmentsQuery}
            useCreateMutation={useCreateDepartmentMutation}
            useUpdateMutation={useUpdateDepartmentMutation}
            useDeleteMutation={useDeleteDepartmentMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'code', label: 'Code', sortable: true },
              { id: 'name', label: 'Department Name', sortable: true },
              { id: 'parentDepartmentId', label: 'Parent Dept ID', render: (v) => v ? <span className="font-mono text-[11px]">{String(v).slice(0, 8)}</span> : '-' },
              { id: 'accountCostCenterId', label: 'Cost Center ID', render: (v) => v ? <span className="font-mono text-[11px]">{String(v).slice(0, 8)}</span> : '-' },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'code', label: 'Code', required: true },
              { name: 'name', label: 'Name', required: true },
              { name: 'branchId', label: 'Branch ID (UUID)' },
              { name: 'parentDepartmentId', label: 'Parent Department ID (UUID)' },
              { name: 'headEmployeeId', label: 'Head Employee ID (UUID)' },
              { name: 'accountCostCenterId', label: 'Account Cost Center ID (UUID)' },
              { name: 'description', label: 'Description', type: 'textarea' },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'designations' && (
          <HrResourceTab
            title="Designations"
            entityName="Designation"
            companyId={companyId}
            useListQuery={useGetDesignationsQuery}
            useCreateMutation={useCreateDesignationMutation}
            useUpdateMutation={useUpdateDesignationMutation}
            useDeleteMutation={useDeleteDesignationMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            getRowLabel={(r) => r?.title || r?.code}
            columns={[
              { id: 'code', label: 'Code', sortable: true },
              { id: 'title', label: 'Title', sortable: true },
              { id: 'gradeLevel', label: 'Grade Level' },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'code', label: 'Code', required: true },
              { name: 'title', label: 'Title', required: true },
              { name: 'departmentId', label: 'Department ID (UUID)' },
              { name: 'gradeLevel', label: 'Grade Level' },
              { name: 'description', label: 'Description', type: 'textarea' },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'shifts' && (
          <HrResourceTab
            title="Shifts"
            entityName="Shift"
            companyId={companyId}
            useListQuery={useGetShiftsQuery}
            useCreateMutation={useCreateShiftMutation}
            useUpdateMutation={useUpdateShiftMutation}
            useDeleteMutation={useDeleteShiftMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            extraRowActions={[
              {
                key: 'set-primary',
                label: 'Set as Primary Shift',
                icon: CheckCircle2,
                when: () => settingsPerms.canUpdate,
                onClick: handleSetPrimaryShift,
                tooltip: 'Assign as company default shift',
                className: 'hover:text-emerald-600 hover:bg-emerald-50 dark:hover:bg-emerald-950/40',
              },
            ]}
            columns={[
              { id: 'code', label: 'Code', sortable: true },
              { id: 'name', label: 'Shift Name', sortable: true },
              { id: 'startTime', label: 'Start' },
              { id: 'endTime', label: 'End' },
              { id: 'fullDayHours', label: 'Full Day (h)' },
              { id: 'isNightShift', label: 'Night Shift', render: (v) => (v ? 'Yes' : 'No') },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'code', label: 'Shift Code', required: true },
              { name: 'name', label: 'Shift Name', required: true },
              { name: 'startTime', label: 'Start Time (HH:mm:ss)', required: true, defaultValue: '09:00:00' },
              { name: 'endTime', label: 'End Time (HH:mm:ss)', required: true, defaultValue: '18:00:00' },
              { name: 'graceMinutes', label: 'Grace Minutes', type: 'number', defaultValue: 15 },
              { name: 'halfDayHours', label: 'Half Day Hours', type: 'number', step: '0.5', defaultValue: 4 },
              { name: 'fullDayHours', label: 'Full Day Hours', type: 'number', step: '0.5', defaultValue: 8 },
              { name: 'breakMinutes', label: 'Break Minutes', type: 'number', defaultValue: 60 },
              { name: 'weeklyOffDays', label: 'Weekly Off Days', defaultValue: 'SUNDAY' },
              { name: 'isNightShift', label: 'Night Shift', type: 'checkbox', defaultValue: false },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'settings' && (
          <form onSubmit={handleSaveSettings} className="rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] p-5 space-y-4 max-w-3xl">
            <h2 className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">HR Company Settings</h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <FormField label="Employee ID Prefix">
                <Input value={settingsForm.employeeIdPrefix} onChange={(e) => setSettingsForm((p) => ({ ...p, employeeIdPrefix: e.target.value }))} />
              </FormField>
              <FormField label="Next Employee Sequence">
                <Input type="number" value={settingsForm.employeeIdSeq} onChange={(e) => setSettingsForm((p) => ({ ...p, employeeIdSeq: e.target.value }))} />
              </FormField>
              <FormField label="Default Shift ID (UUID)">
                <Input value={settingsForm.defaultShiftId} onChange={(e) => setSettingsForm((p) => ({ ...p, defaultShiftId: e.target.value }))} />
              </FormField>
              <FormField label="Working Days Per Month">
                <Input type="number" value={settingsForm.workingDaysPerMonth} onChange={(e) => setSettingsForm((p) => ({ ...p, workingDaysPerMonth: e.target.value }))} />
              </FormField>
              <FormField label="Payroll Cutoff Day">
                <Input type="number" value={settingsForm.payrollCutoffDay} onChange={(e) => setSettingsForm((p) => ({ ...p, payrollCutoffDay: e.target.value }))} />
              </FormField>
              <FormField label="Face Recognition Threshold">
                <Input type="number" step="0.01" value={settingsForm.faceRecognitionThreshold} onChange={(e) => setSettingsForm((p) => ({ ...p, faceRecognitionThreshold: e.target.value }))} />
              </FormField>
              <FormField label="Duplicate Punch Window (min)">
                <Input type="number" value={settingsForm.duplicatePunchWindowMinutes} onChange={(e) => setSettingsForm((p) => ({ ...p, duplicatePunchWindowMinutes: e.target.value }))} />
              </FormField>
              <div className="flex items-center gap-2 pt-5">
                <input
                  id="hr-liveness-required"
                  type="checkbox"
                  checked={Boolean(settingsForm.livenessRequired)}
                  onChange={(e) => setSettingsForm((p) => ({ ...p, livenessRequired: e.target.checked }))}
                  className="h-4 w-4 rounded border-zinc-300 text-primary"
                />
                <label htmlFor="hr-liveness-required" className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
                  Require Liveness Detection for Face Punches
                </label>
              </div>
            </div>
            {settingsPerms.canUpdate && (
              <div className="flex justify-end pt-2">
                <Button type="submit" disabled={isSavingSettings}>
                  {isSavingSettings ? 'Saving...' : 'Save Settings'}
                </Button>
              </div>
            )}
          </form>
        )}
      </div>
    </div>
  );
}
