import React, { useState, useEffect, useMemo } from 'react';
import { useParams } from 'react-router-dom';
import { Building2, CheckCircle2, Plus, GitBranch, Layers, Award, Clock, Settings, Info } from 'lucide-react';
import { useAppDispatch, useAppSelector } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import { selectAuthContext } from '../../auth/authSlice';
import { hasModule, hasPermission } from '../../../utils/moduleNormalization';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs from '../../../components/module-tabs';
import { Button, FormField, Input, EntitySearchSelect } from '../../../components/common';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import { extractHrApiError } from '../components/HrCrudModal';
import useHrPermissions from '../hooks/useHrPermissions';
import { useGetWarehousesQuery } from '../../../api/inventory/inventory.api';
import {
  useGetBranchesQuery, useCreateBranchMutation, useUpdateBranchMutation, useDeleteBranchMutation,
  useGetDepartmentsQuery, useCreateDepartmentMutation, useUpdateDepartmentMutation, useDeleteDepartmentMutation,
  useGetDesignationsQuery, useCreateDesignationMutation, useUpdateDesignationMutation, useDeleteDesignationMutation,
  useGetShiftsQuery, useCreateShiftMutation, useUpdateShiftMutation, useDeleteShiftMutation,
  useGetHrCompanySettingsQuery, useUpsertHrCompanySettingsMutation, useAssignPrimaryShiftMutation,
} from '../../../api/hr';

const SUB_TABS = [
  { key: 'branches', label: 'Branches', icon: GitBranch },
  { key: 'departments', label: 'Departments', icon: Layers },
  { key: 'designations', label: 'Designations', icon: Award },
  { key: 'shifts', label: 'Shifts', icon: Clock },
  { key: 'settings', label: 'HR Settings', icon: Settings },
];

const TAB_CREATE_LABELS = {
  branches: 'New Branch',
  departments: 'New Department',
  designations: 'New Designation',
  shifts: 'New Shift',
};

export default function HrOrganizationPage({ initialTab = 'branches' }) {
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const authState = useAppSelector((state) => state.auth || state);
  const { currentCompany, companies, organization } = useAppSelector(selectAuthContext);
  const activeCompany = currentCompany || companies?.[0] || null;
  const canReadWarehouses =
    hasModule(authState, 'INVENTORY') && hasPermission(authState, 'WAREHOUSES', 'READ', 'INVENTORY');
  const { org: perms, settings: settingsPerms } = useHrPermissions();
  const [activeTab, setActiveTab] = useState(initialTab);
  const [createTrigger, setCreateTrigger] = useState(0);

  const { data: settingsRes, error: settingsError, refetch: refetchSettings } = useGetHrCompanySettingsQuery({ companyId });
  const isSettingsUninitialized = settingsError?.status === 404 || (!settingsRes?.data?.id && !settingsRes?.id);
  const [upsertSettings, { isLoading: isSavingSettings }] = useUpsertHrCompanySettingsMutation();
  const [assignPrimaryShift] = useAssignPrimaryShiftMutation();

  const {
    data: warehousesRes,
    isLoading: isLoadingWarehouses,
    isFetching: isFetchingWarehouses,
    isError: isWarehousesError,
    refetch: refetchWarehouses,
  } = useGetWarehousesQuery({ companyId, size: 200 }, { skip: !companyId || !canReadWarehouses });

  const { activeWarehouseOptions, inactiveWarehouseOptions } = useMemo(() => {
    const raw = Array.isArray(warehousesRes)
      ? warehousesRes
      : Array.isArray(warehousesRes?.data)
        ? warehousesRes.data
        : Array.isArray(warehousesRes?.content)
          ? warehousesRes.content
          : [];
    const toOption = (w, inactive = false) => {
      const code = w.warehouseCode || w.code;
      const name = w.warehouseName || w.name || code || w.id;
      return {
        value: w.id,
        label: code && name && code !== name ? `${code} — ${name}` : name,
        subtext: [w.city, w.state, w.country].filter(Boolean).join(', '),
        searchText: `${code || ''} ${name || ''} ${w.city || ''}`,
        inactive,
      };
    };
    const active = [];
    const inactive = [];
    raw.forEach((w) => {
      if (!w || w.isDeleted === true) return;
      const isActive = !w.status || String(w.status).toUpperCase() === 'ACTIVE';
      if (isActive) {
        active.push(toOption(w, false));
      } else {
        inactive.push(toOption(w, true));
      }
    });
    return { activeWarehouseOptions: active, inactiveWarehouseOptions: inactive };
  }, [warehousesRes]);

  const defaultPrefix = activeCompany?.code
    ? `${String(activeCompany.code).toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 6) || 'EMP'}-`
    : 'EMP-';

  const [settingsForm, setSettingsForm] = useState({
    employeeIdPrefix: defaultPrefix,
    employeeIdSeq: 1,
    defaultShiftId: '',
    workingDaysPerMonth: 26,
    payrollCutoffDay: 25,
    faceRecognitionThreshold: 0.85,
    livenessRequired: true,
    duplicatePunchWindowMinutes: 5,
    geofencingEnabled: false,
    defaultGeofenceRadiusMeters: 150,
  });

  useEffect(() => {
    const s = settingsRes?.data || settingsRes;
    if (s && typeof s === 'object' && !Array.isArray(s) && s.id) {
      setSettingsForm({
        employeeIdPrefix: s.employeeIdPrefix ?? defaultPrefix,
        employeeIdSeq: s.employeeIdSeq ?? 1,
        defaultShiftId: s.defaultShiftId ?? '',
        workingDaysPerMonth: s.workingDaysPerMonth ?? 26,
        payrollCutoffDay: s.payrollCutoffDay ?? 25,
        faceRecognitionThreshold: s.faceRecognitionThreshold ?? 0.85,
        livenessRequired: s.livenessRequired ?? true,
        duplicatePunchWindowMinutes: s.duplicatePunchWindowMinutes ?? 5,
        geofencingEnabled: s.geofencingEnabled ?? false,
        defaultGeofenceRadiusMeters: s.defaultGeofenceRadiusMeters ?? 150,
      });
    } else if (isSettingsUninitialized) {
      setSettingsForm((prev) => ({
        ...prev,
        employeeIdPrefix: prev.employeeIdPrefix === 'EMP-' ? defaultPrefix : prev.employeeIdPrefix,
      }));
    }
  }, [settingsRes, isSettingsUninitialized, defaultPrefix]);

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
          geofencingEnabled: Boolean(settingsForm.geofencingEnabled),
          defaultGeofenceRadiusMeters: Number(settingsForm.defaultGeofenceRadiusMeters) || 150,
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

  const activeCreateLabel = TAB_CREATE_LABELS[activeTab];

  const branchFields = useMemo(
    () => [
      { name: 'code', label: 'Branch Code', autoCodeEntity: 'BRANCH', scopeHintField: 'city' },
      { name: 'name', label: 'Branch Name', required: true },
      { name: 'addressLine1', label: 'Address Line 1', omitWhenEmpty: false },
      { name: 'city', label: 'City', omitWhenEmpty: false },
      { name: 'state', label: 'State', omitWhenEmpty: false },
      { name: 'country', label: 'Country', defaultValue: 'India', omitWhenEmpty: false },
      { name: 'postalCode', label: 'Postal Code', omitWhenEmpty: false },
      { name: 'phone', label: 'Phone', omitWhenEmpty: false },
      { name: 'email', label: 'Email', type: 'email', omitWhenEmpty: false },
      { name: 'timezone', label: 'Timezone', defaultValue: 'Asia/Kolkata' },
      {
        name: 'inventoryWarehouseId',
        label: 'Default Inventory Warehouse',
        optionalLabel: 'Optional',
        helperText: canReadWarehouses
          ? 'Optional: Link this branch to its primary inventory warehouse.'
          : 'Optional: Inventory warehouse lookup requires Inventory access; enter UUID manually if needed.',
        placeholder: canReadWarehouses ? 'Select default warehouse (optional)...' : 'Warehouse lookup unavailable',
        searchPlaceholder: 'Search by warehouse code or name...',
        type: 'searchable-select',
        omitWhenEmpty: false,
        options: activeWarehouseOptions,
        inactiveOptions: inactiveWarehouseOptions,
        isLoading: isLoadingWarehouses || isFetchingWarehouses,
        isError: canReadWarehouses ? isWarehousesError : true,
        errorText: canReadWarehouses ? "Couldn't load warehouses right now." : 'Inventory access not enabled.',
        loadingText: 'Loading warehouses...',
        emptyText: 'No active warehouses found',
        onRetry: canReadWarehouses ? refetchWarehouses : undefined,
        allowManualUuidFallback: true,
      },
      { name: 'latitude', label: 'Latitude', type: 'number', step: 'any', placeholder: 'e.g. 28.613939', omitWhenEmpty: false },
      { name: 'longitude', label: 'Longitude', type: 'number', step: 'any', placeholder: 'e.g. 77.209021', omitWhenEmpty: false },
      { name: 'geofenceRadiusMeters', label: 'Geofence Radius (meters)', type: 'number', defaultValue: 150, omitWhenEmpty: false },
      { name: '_geolocate', label: 'Use Current Location', type: 'geolocate', latField: 'latitude', lngField: 'longitude', fullWidth: true },
      { name: 'isHeadOffice', label: 'Head Office', type: 'checkbox', defaultValue: false },
      { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
    ],
    [
      canReadWarehouses,
      activeWarehouseOptions,
      inactiveWarehouseOptions,
      isLoadingWarehouses,
      isFetchingWarehouses,
      isWarehousesError,
      refetchWarehouses,
    ]
  );

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <PageHeader
        title="Organization & Shifts"
        description="Configure branches, department hierarchy, cost centers, designations, shift schedules, and HR company settings."
        icon={Building2}
      >
        {activeCreateLabel && perms.canCreate && (
          <button
            type="button"
            onClick={() => setCreateTrigger((c) => c + 1)}
            className="btn-primary flex items-center gap-2"
          >
            <Plus size={16} /> <span>{activeCreateLabel}</span>
          </button>
        )}
      </PageHeader>

      <ModuleTabs
        tabs={SUB_TABS}
        module="HR"
        activeTab={activeTab}
        onTabChange={(nextTab) => {
          setActiveTab(nextTab);
          setCreateTrigger(0);
        }}
      />

 <div className="flex-1 overflow-hidden flex flex-col min-h-0">
        {activeTab === 'branches' && (
          <HrResourceTab
            title="Branches"
            entityName="Branch"
            companyId={companyId}
            createSignal={createTrigger}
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
              { id: 'geofenceRadiusMeters', label: 'Geofence (m)', render: (v, row) => (row?.latitude != null && row?.longitude != null ? `${v || 150}m` : '-') },
              { id: 'isHeadOffice', label: 'HQ', render: (v) => (v ? 'Yes' : 'No') },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={branchFields}
          />
        )}

        {activeTab === 'departments' && (
          <HrResourceTab
            title="Departments"
            entityName="Department"
            companyId={companyId}
            createSignal={createTrigger}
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
              { name: 'code', label: 'Code', autoCodeEntity: 'DEPARTMENT' },
              { name: 'name', label: 'Name', required: true },
              { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches', emptyText: 'No branches found' },
              { name: 'parentDepartmentId', label: 'Parent Department', type: 'entity-select', endpoint: '/api/hr/departments', excludeSelf: true, emptyText: 'No departments found' },
              { name: 'headEmployeeId', label: 'Department Head', type: 'entity-select', endpoint: '/api/hr/employees', emptyText: 'No employees found' },
              {
                name: 'accountCostCenterId',
                label: 'Cost Center',
                optionalLabel: 'Optional',
                type: 'entity-select',
                endpoint: '/api/hr/cost-centers',
                emptyText: 'No cost centers found',
                placeholder: 'Select cost center (optional)...',
                helperText: 'Optional: Link a cost center for department expense/payroll allocation.',
              },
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
            createSignal={createTrigger}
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
              { name: 'code', label: 'Code', autoCodeEntity: 'DESIGNATION' },
              { name: 'title', label: 'Title', required: true },
              { name: 'departmentId', label: 'Department', type: 'entity-select', endpoint: '/api/hr/departments' },
              {
                name: 'gradeLevel',
                label: 'Grade Level',
                type: 'number',
                min: 1,
                step: '1',
                integer: true,
                omitWhenEmpty: false,
                placeholder: 'e.g. 1, 2, 3 (optional numeric level)',
                helperText: 'Optional numeric level (1 or higher; defaults to 1 if left blank).',
              },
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
            createSignal={createTrigger}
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
              { name: 'code', label: 'Shift Code', autoCodeEntity: 'SHIFT' },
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
          <div className="flex-1 overflow-y-auto min-h-0 flex flex-col bg-white dark:bg-[#161922]">
            <form onSubmit={handleSaveSettings} className="w-full flex-1 bg-white dark:bg-[#161922] p-5 space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-zinc-200 dark:border-[#2A2F3D]">
              <h2 className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">HR Company Settings</h2>
              {activeCompany && (
                <span className="text-[11px] font-medium px-2.5 py-1 rounded-full bg-zinc-100 dark:bg-[#1D212C] text-zinc-600 dark:text-[#A0A6B5]">
                  {activeCompany.name || activeCompany.legalName}{activeCompany.code ? ` (${activeCompany.code})` : ''}
                  {organization?.timezone ? ` · ${organization.timezone}` : ''}
                </span>
              )}
            </div>
            {isSettingsUninitialized && (
              <div className="p-3 rounded-lg bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 flex items-start gap-2.5 text-xs text-[var(--color-primary)] dark:text-[var(--color-primary)]">
                <Info size={15} className="shrink-0 mt-0.5" />
                <span>
                  HR company settings have not been configured for {activeCompany?.name || 'this company'} yet. Review the pre-filled defaults below and click Save Settings to initialize.
                </span>
              </div>
            )}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <FormField label="Employee ID Prefix">
                <Input value={settingsForm.employeeIdPrefix} onChange={(e) => setSettingsForm((p) => ({ ...p, employeeIdPrefix: e.target.value }))} />
              </FormField>
              <FormField label="Next Employee Sequence">
                <Input type="number" value={settingsForm.employeeIdSeq} onChange={(e) => setSettingsForm((p) => ({ ...p, employeeIdSeq: e.target.value }))} />
              </FormField>
              <EntitySearchSelect
                label="Default Shift"
                optionalLabel="Optional"
                value={settingsForm.defaultShiftId || null}
                onChange={(val) => setSettingsForm((p) => ({ ...p, defaultShiftId: val || '' }))}
                endpoint="/api/hr/shifts"
                companyId={companyId}
                placeholder="Select default shift..."
              />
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
              <FormField label="Default Geofence Radius (meters)">
                <Input type="number" min="10" value={settingsForm.defaultGeofenceRadiusMeters} onChange={(e) => setSettingsForm((p) => ({ ...p, defaultGeofenceRadiusMeters: e.target.value }))} />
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
              <div className="flex items-center gap-2 pt-5">
                <input
                  id="hr-geofencing-enabled"
                  type="checkbox"
                  checked={Boolean(settingsForm.geofencingEnabled)}
                  onChange={(e) => setSettingsForm((p) => ({ ...p, geofencingEnabled: e.target.checked }))}
                  className="h-4 w-4 rounded border-zinc-300 text-primary"
                />
                <label htmlFor="hr-geofencing-enabled" className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
                  Require Factory Geofence for Web/Login Attendance
                </label>
              </div>
            </div>
            {settingsPerms.canUpdate && (
              <div className="flex justify-end pt-4 border-t border-zinc-200 dark:border-[#2A2F3D]">
                <Button type="submit" disabled={isSavingSettings}>
                  {isSavingSettings ? 'Saving...' : 'Save Settings'}
                </Button>
              </div>
            )}
            </form>
          </div>
        )}
      </div>
    </div>
  );
}
