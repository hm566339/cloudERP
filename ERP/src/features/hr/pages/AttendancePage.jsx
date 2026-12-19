import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { Clock, Send, ShieldOff, RefreshCw, Plus, MapPin, AlertTriangle } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs from '../../../components/module-tabs';
import { Button } from '../../../components/common';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import HrWorkflowCell from '../components/HrWorkflowCell';
import HrCrudModal, { extractHrApiError } from '../components/HrCrudModal';
import AttendanceCalendarView from '../components/AttendanceCalendarView';
import useHrPermissions from '../hooks/useHrPermissions';
import useHrTabWorkflows from '../hooks/useHrTabWorkflows';
import { triggerAutoCheckIn, getBrowserGeoCoordinates } from '../../../api/hr/hr.api';
import {
  useGetAttendanceRecordsQuery, useCreateAttendanceRecordMutation, useUpdateAttendanceRecordMutation, useDeleteAttendanceRecordMutation, useRollupAttendanceMutation,
  useGetAttendancePunchesQuery, useCreateAttendancePunchMutation,
  useGetAttendanceCorrectionsQuery, useCreateAttendanceCorrectionMutation, useUpdateAttendanceCorrectionMutation, useDeleteAttendanceCorrectionMutation, useSubmitAttendanceCorrectionMutation,
  useGetFaceCamerasQuery, useCreateFaceCameraMutation, useUpdateFaceCameraMutation, useDeleteFaceCameraMutation,
  useGetFaceProfilesQuery, useCreateFaceProfileMutation, useWithdrawFaceConsentMutation, useDeleteFaceProfileMutation,
  useGetFaceVerificationLogsQuery, useCreateFaceVerificationLogMutation,
  useGetBiometricDevicesQuery, useCreateBiometricDeviceMutation, useUpdateBiometricDeviceMutation, useDeleteBiometricDeviceMutation,
  useGetBiometricMappingsQuery, useCreateBiometricMappingMutation, useUpdateBiometricMappingMutation, useDeleteBiometricMappingMutation,
  useGetBiometricSyncHistoriesQuery, useCreateBiometricSyncHistoryMutation,
  useGetBiometricDeviceLogsQuery, useCreateBiometricDeviceLogMutation,
} from '../../../api/hr';

const SUB_TABS = [
  { key: 'records', label: 'Attendance Records' },
  { key: 'calendar', label: 'Attendance Calendar' },
  { key: 'punches', label: 'Punch Logs' },
  { key: 'corrections', label: 'Corrections' },
  { key: 'face-cameras', label: 'Face Cameras' },
  { key: 'face-profiles', label: 'Face Profiles' },
  { key: 'face-logs', label: 'Face Verification Logs' },
  { key: 'bio-devices', label: 'Biometric Devices' },
  { key: 'bio-mappings', label: 'Biometric Mappings' },
  { key: 'bio-sync', label: 'Sync History' },
  { key: 'bio-logs', label: 'Device Logs' },
];

const TAB_CREATE_LABELS = {
  records: 'New Attendance Record',
  punches: 'New Punch Log',
  corrections: 'New Correction',
  'face-cameras': 'New Face Camera',
  'face-profiles': 'New Face Profile',
  'face-logs': 'New Verification Log',
  'bio-devices': 'New Biometric Device',
  'bio-mappings': 'New Biometric Mapping',
  'bio-sync': 'New Sync History',
  'bio-logs': 'New Device Log',
};

export default function AttendancePage({ initialTab = 'records' }) {
  const renderEmployeeCodeCell = (v, row) => {
    const code = v || row?.employeeCode;
    const fallback = row?.employeeId ? String(row.employeeId).slice(0, 8) : '-';
    return (
      <div className="flex flex-col" title={row?.employeeId || ''}>
        <span className="font-mono text-xs font-medium text-zinc-900 dark:text-[#E6E8EE]">
          {code || fallback}
        </span>
        {row?.employeeName && (
          <span className="text-[11px] text-zinc-500 dark:text-[#A0A6B5] truncate max-w-[180px]">
            {row.employeeName}
          </span>
        )}
      </div>
    );
  };
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const { attendance: perms } = useHrPermissions();
  const automationsByTabKey = useHrTabWorkflows(companyId);
  const [activeTab, setActiveTab] = useState(initialTab);
  const [isRollupOpen, setIsRollupOpen] = useState(false);
  const [createTrigger, setCreateTrigger] = useState(0);
  const [isCheckingIn, setIsCheckingIn] = useState(false);
  const [checkInStatus, setCheckInStatus] = useState(() => {
    try {
      const today = new Date().toISOString().slice(0, 10);
      const raw = window.sessionStorage.getItem(`erp_hr_auto_checkin_status_${companyId}_${today}`);
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  });

  const [rollupAttendance, { isLoading: isRollingUp }] = useRollupAttendanceMutation();
  const [submitCorrection] = useSubmitAttendanceCorrectionMutation();
  const [withdrawConsent] = useWithdrawFaceConsentMutation();

  const handleRollupSubmit = async (payload) => {
    await rollupAttendance({
      employeeId: payload.employeeId,
      workDate: payload.workDate,
      companyId,
    }).unwrap();
    dispatch(addAlert({ type: 'success', message: 'Daily attendance rolled up from punches.' }));
    setIsRollupOpen(false);
  };

  const handleSubmitCorrection = async (row, refetch) => {
    try {
      await submitCorrection({ id: row.id, data: {}, companyId }).unwrap();
      dispatch(addAlert({ type: 'success', message: 'Attendance correction submitted to workflow.' }));
      refetch?.();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, 'Failed to submit attendance correction.') }));
    }
  };

  const handleWithdrawConsent = async (row, refetch) => {
    try {
      await withdrawConsent({ id: row.id, reason: 'Consent withdrawn by user/admin', companyId }).unwrap();
      dispatch(addAlert({ type: 'success', message: 'Biometric face consent withdrawn.' }));
      refetch?.();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, 'Failed to withdraw biometric consent.') }));
    }
  };

  const handleWebCheckIn = async () => {
    setIsCheckingIn(true);
    try {
      const coords = await getBrowserGeoCoordinates();
      const res = await triggerAutoCheckIn(companyId, coords);
      setCheckInStatus(res);
      try {
        const today = new Date().toISOString().slice(0, 10);
        window.sessionStorage.setItem(`erp_hr_auto_checkin_status_${companyId}_${today}`, JSON.stringify(res));
      } catch {
        // ignore storage errors
      }
      if (res?.checkedIn) {
        dispatch(addAlert({ type: 'success', message: `Checked in (${res.status || 'PRESENT'}).` }));
      } else if (res?.alreadyCheckedIn) {
        dispatch(addAlert({ type: 'info', message: 'You are already checked in for today.' }));
      } else if (res?.reason === 'OUTSIDE_GEOFENCE') {
        dispatch(addAlert({
          type: 'warning',
          message: `Outside factory geofence (${Math.round(res.distanceMeters || 0)}m away; allowed ${res.allowedRadiusMeters || 150}m).`,
        }));
      } else if (res?.reason === 'LOCATION_REQUIRED') {
        dispatch(addAlert({ type: 'warning', message: 'Location permission is required for geofenced check-in.' }));
      }
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, 'Web check-in failed.') }));
    } finally {
      setIsCheckingIn(false);
    }
  };

  const activeCreateLabel = TAB_CREATE_LABELS[activeTab];

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <PageHeader
        title="Attendance, Face & Biometrics"
        description="Track daily attendance, punch logs, workflow corrections, face recognition consent, and biometric device sync."
        icon={Clock}
      >
        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <Button size="sm" variant="secondary" icon={MapPin} onClick={handleWebCheckIn} disabled={isCheckingIn} className="whitespace-nowrap">
            {isCheckingIn ? 'Locating...' : 'Web Check-In (GPS)'}
          </Button>
          {perms.canUpdate && (
            <Button size="sm" variant="secondary" icon={RefreshCw} onClick={() => setIsRollupOpen(true)} className="whitespace-nowrap">
              Rollup Punches
            </Button>
          )}
          {activeCreateLabel && perms.canCreate && (
            <button
              type="button"
              onClick={() => setCreateTrigger((c) => c + 1)}
              className="btn-primary flex items-center gap-1.5 whitespace-nowrap"
            >
              <Plus size={15} /> <span>{activeCreateLabel}</span>
            </button>
          )}
        </div>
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
        {(checkInStatus?.reason === 'OUTSIDE_GEOFENCE' || checkInStatus?.reason === 'LOCATION_REQUIRED') && (
          <div className="mb-4 p-3 rounded-xl border border-amber-200 dark:border-amber-900/50 bg-amber-50 dark:bg-amber-950/30 text-amber-800 dark:text-amber-300 text-xs flex items-center justify-between gap-3 shrink-0">
            <div className="flex items-center gap-2">
              <AlertTriangle size={15} className="shrink-0" />
              <span>
                {checkInStatus.reason === 'OUTSIDE_GEOFENCE'
                  ? `Auto check-in skipped: you are ${Math.round(checkInStatus.distanceMeters || 0)}m from your branch geofence (allowed: ${checkInStatus.allowedRadiusMeters || 150}m). Move inside the factory radius and click "Web Check-In (GPS)".`
                  : 'Auto check-in skipped: browser GPS location is required by your company geofence policy. Allow location access and click "Web Check-In (GPS)".'}
              </span>
            </div>
          </div>
        )}
        {activeTab === 'records' && (
          <HrResourceTab
            title="Attendance Records"
            entityName="Attendance Record"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetAttendanceRecordsQuery}
            useCreateMutation={useCreateAttendanceRecordMutation}
            useUpdateMutation={useUpdateAttendanceRecordMutation}
            useDeleteMutation={useDeleteAttendanceRecordMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'attendanceDate', label: 'Date', sortable: true },
              { id: 'employeeCode', label: 'Employee Code', render: renderEmployeeCodeCell },
              { id: 'branchName', label: 'Branch', render: (v) => v || '-' },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v} /> },
              { id: 'workingHours', label: 'Work Hrs' },
              { id: 'overtimeHours', label: 'OT Hrs' },
              { id: 'checkInSource', label: 'Check-In Source' },
              { id: 'workflowStatus', label: 'Workflow', render: (v) => <HrWorkflowCell workflowStatus={v} tabAutomation={automationsByTabKey.records} /> },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'attendanceDate', label: 'Attendance Date', type: 'date', required: true },
              { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches' },
              { name: 'shiftId', label: 'Shift', type: 'entity-select', endpoint: '/api/hr/shifts' },
              {
                name: 'status',
                label: 'Status',
                type: 'select',
                required: true,
                defaultValue: 'PRESENT',
                options: [
                  { label: 'Present', value: 'PRESENT' },
                  { label: 'Absent', value: 'ABSENT' },
                  { label: 'Half Day', value: 'HALF_DAY' },
                  { label: 'Late', value: 'LATE' },
                  { label: 'On Leave', value: 'LEAVE' },
                  { label: 'Work From Home', value: 'WORK_FROM_HOME' },
                  { label: 'Weekly Off', value: 'WEEKLY_OFF' },
                  { label: 'Holiday', value: 'HOLIDAY' },
                ],
              },
              { name: 'workingHours', label: 'Working Hours', type: 'number', step: '0.25' },
              { name: 'overtimeHours', label: 'Overtime Hours', type: 'number', step: '0.25' },
              { name: 'remarks', label: 'Remarks', type: 'textarea' },
            ]}
          />
        )}

        {activeTab === 'calendar' && (
          <AttendanceCalendarView companyId={companyId} />
        )}

        {activeTab === 'punches' && (
          <HrResourceTab
            title="Attendance Punch Logs"
            entityName="Attendance Punch"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetAttendancePunchesQuery}
            useCreateMutation={useCreateAttendancePunchMutation}
            canCreate={perms.canCreate}
            columns={[
              { id: 'punchTime', label: 'Punch Time', sortable: true },
              { id: 'employeeCode', label: 'Employee Code', render: renderEmployeeCodeCell },
              { id: 'branchName', label: 'Branch', render: (v) => v || '-' },
              { id: 'punchType', label: 'Type' },
              { id: 'source', label: 'Source' },
              { id: 'idempotencyKey', label: 'Idempotency Key', render: (v) => <span className="font-mono text-[11px]">{v || '-'}</span> },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches' },
              { name: 'punchTime', label: 'Punch Time (ISO-8601)', required: true, placeholder: '2026-12-08T09:00:00+05:30' },
              {
                name: 'punchType',
                label: 'Punch Type',
                type: 'select',
                defaultValue: 'IN',
                options: [
                  { label: 'Check In', value: 'IN' },
                  { label: 'Check Out', value: 'OUT' },
                ],
              },
              {
                name: 'source',
                label: 'Source',
                type: 'select',
                required: true,
                defaultValue: 'WEB',
                options: [
                  { label: 'Web', value: 'WEB' },
                  { label: 'Mobile', value: 'MOBILE' },
                  { label: 'Biometric', value: 'BIOMETRIC' },
                  { label: 'Face Camera', value: 'FACE_CAMERA' },
                ],
              },
              { name: 'idempotencyKey', label: 'Idempotency Key', required: true },
            ]}
          />
        )}

        {activeTab === 'corrections' && (
          <HrResourceTab
            title="Attendance Corrections"
            entityName="Correction"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetAttendanceCorrectionsQuery}
            useCreateMutation={useCreateAttendanceCorrectionMutation}
            useUpdateMutation={useUpdateAttendanceCorrectionMutation}
            useDeleteMutation={useDeleteAttendanceCorrectionMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            extraRowActions={[
              {
                key: 'submit',
                label: 'Submit to Workflow',
                icon: Send,
                when: (r) => perms.canSubmit && !r?.workflowTransactionId && (r?.status === 'DRAFT' || r?.status === 'PENDING' || !r?.status),
                onClick: handleSubmitCorrection,
                tooltip: 'Submit Correction for Workflow Approval',
                className: 'hover:text-emerald-600 hover:bg-emerald-50 dark:hover:bg-emerald-950/40',
              },
            ]}
            columns={[
              { id: 'attendanceDate', label: 'Date', sortable: true },
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'requestedStatus', label: 'Requested Status' },
              { id: 'reason', label: 'Reason' },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v || 'DRAFT'} /> },
              { id: 'workflowStatus', label: 'Workflow', render: (v) => (v ? <HrStatusBadge status={v} /> : '-') },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'attendanceRecordId', label: 'Attendance Record', type: 'entity-select', endpoint: '/api/hr/attendance-records' },
              { name: 'attendanceDate', label: 'Attendance Date', type: 'date', required: true },
              { name: 'requestedStatus', label: 'Requested Status', defaultValue: 'PRESENT' },
              { name: 'reason', label: 'Reason', type: 'textarea', required: true },
            ]}
          />
        )}

        {activeTab === 'face-cameras' && (
          <HrResourceTab
            title="Face Recognition Cameras"
            entityName="Face Camera"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetFaceCamerasQuery}
            useCreateMutation={useCreateFaceCameraMutation}
            useUpdateMutation={useUpdateFaceCameraMutation}
            useDeleteMutation={useDeleteFaceCameraMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            getRowLabel={(r) => r?.cameraName || r?.cameraCode}
            columns={[
              { id: 'cameraCode', label: 'Code', sortable: true },
              { id: 'cameraName', label: 'Camera Name', sortable: true },
              { id: 'locationLabel', label: 'Location' },
              { id: 'cameraType', label: 'Type' },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v || 'ACTIVE'} /> },
            ]}
            fields={[
              { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches', required: true },
              { name: 'cameraCode', label: 'Camera Code', autoCodeEntity: 'FACE_CAMERA' },
              { name: 'cameraName', label: 'Camera Name', required: true },
              { name: 'locationLabel', label: 'Location Label' },
              { name: 'cameraType', label: 'Camera Type', defaultValue: 'RTSP_KIOSK' },
              { name: 'deviceSecret', label: 'Device Secret (Encrypted on save)', helperText: 'Stored encrypted; never displayed in UI.' },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'face-profiles' && (
          <HrResourceTab
            title="Employee Face Profiles (Consent Managed)"
            entityName="Face Profile"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetFaceProfilesQuery}
            useCreateMutation={useCreateFaceProfileMutation}
            useDeleteMutation={useDeleteFaceProfileMutation}
            canCreate={perms.canCreate}
            canDelete={perms.canDelete}
            extraRowActions={[
              {
                key: 'withdraw-consent',
                label: 'Withdraw Consent',
                icon: ShieldOff,
                when: (r) => perms.canUpdate && r?.consentGiven !== false,
                onClick: handleWithdrawConsent,
                tooltip: 'Withdraw Biometric Consent & Deactivate Profile',
                className: 'hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/40',
              },
            ]}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'embeddingVersion', label: 'Version' },
              { id: 'consentGiven', label: 'Consent', render: (v) => <HrStatusBadge status={v ? 'ACTIVE' : 'INACTIVE'} label={v ? 'GIVEN' : 'WITHDRAWN'} /> },
              { id: 'livenessVerified', label: 'Liveness', render: (v) => (v ? 'Verified' : 'No') },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'embedding', label: 'Embedding Vector (comma-separated floats)', type: 'csv-numbers', required: true, placeholder: '0.12, -0.45, 0.88' },
              { name: 'embeddingVersion', label: 'Embedding Version', required: true, defaultValue: 'v1' },
              { name: 'qualityScore', label: 'Quality Score', type: 'number', step: '0.01', defaultValue: 0.95 },
              { name: 'livenessVerified', label: 'Liveness Verified', type: 'checkbox', defaultValue: true },
              { name: 'consentGiven', label: 'Explicit Biometric Consent Given', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'face-logs' && (
          <HrResourceTab
            title="Face Verification Logs"
            entityName="Verification Log"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetFaceVerificationLogsQuery}
            useCreateMutation={useCreateFaceVerificationLogMutation}
            canCreate={perms.canCreate}
            columns={[
              { id: 'attemptedAt', label: 'Attempted At', sortable: true },
              { id: 'employeeId', label: 'Employee ID', render: (v) => v ? <span className="font-mono text-xs">{String(v).slice(0, 8)}</span> : '-' },
              { id: 'confidenceScore', label: 'Confidence' },
              { id: 'livenessPassed', label: 'Liveness', render: (v) => (v ? 'Pass' : 'Fail') },
              { id: 'verificationStatus', label: 'Status', render: (v) => <HrStatusBadge status={v} /> },
            ]}
            fields={[
              { name: 'cameraId', label: 'Camera', type: 'entity-select', endpoint: '/api/hr/face-cameras', required: true },
              { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches' },
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees' },
              { name: 'attemptedAt', label: 'Attempted At (ISO-8601)', required: true },
              { name: 'confidenceScore', label: 'Confidence Score', type: 'number', step: '0.01' },
              { name: 'livenessPassed', label: 'Liveness Passed', type: 'checkbox', defaultValue: true },
              { name: 'verificationStatus', label: 'Verification Status', required: true, defaultValue: 'VERIFIED' },
              { name: 'failureReason', label: 'Failure Reason' },
            ]}
          />
        )}

        {activeTab === 'bio-devices' && (
          <HrResourceTab
            title="Biometric Devices"
            entityName="Biometric Device"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetBiometricDevicesQuery}
            useCreateMutation={useCreateBiometricDeviceMutation}
            useUpdateMutation={useUpdateBiometricDeviceMutation}
            useDeleteMutation={useDeleteBiometricDeviceMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            getRowLabel={(r) => r?.deviceName || r?.deviceCode}
            columns={[
              { id: 'deviceCode', label: 'Code', sortable: true },
              { id: 'deviceName', label: 'Device Name', sortable: true },
              { id: 'manufacturer', label: 'Manufacturer' },
              { id: 'connectionMode', label: 'Mode' },
              { id: 'ipAddress', label: 'IP Address' },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches', required: true },
              { name: 'deviceCode', label: 'Device Code', autoCodeEntity: 'BIOMETRIC_DEVICE' },
              { name: 'deviceName', label: 'Device Name', required: true },
              { name: 'manufacturer', label: 'Manufacturer' },
              { name: 'model', label: 'Model' },
              { name: 'serialNumber', label: 'Serial Number' },
              { name: 'connectionMode', label: 'Connection Mode', defaultValue: 'PUSH_API' },
              { name: 'ipAddress', label: 'IP Address' },
              { name: 'port', label: 'Port', type: 'number' },
              { name: 'apiEndpoint', label: 'API Endpoint' },
              { name: 'apiKey', label: 'API Key (Encrypted on save)', helperText: 'Stored encrypted; never displayed in UI.' },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'bio-mappings' && (
          <HrResourceTab
            title="Employee Biometric Mappings"
            entityName="Biometric Mapping"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetBiometricMappingsQuery}
            useCreateMutation={useCreateBiometricMappingMutation}
            useUpdateMutation={useUpdateBiometricMappingMutation}
            useDeleteMutation={useDeleteBiometricMappingMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'deviceId', label: 'Device ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'biometricUserId', label: 'Biometric User ID' },
              { id: 'cardNumber', label: 'Card Number' },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'deviceId', label: 'Biometric Device', type: 'entity-select', endpoint: '/api/hr/biometric-devices', required: true },
              { name: 'biometricUserId', label: 'Biometric User ID', required: true },
              { name: 'cardNumber', label: 'Card Number' },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'bio-sync' && (
          <HrResourceTab
            title="Biometric Sync History"
            entityName="Sync Record"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetBiometricSyncHistoriesQuery}
            useCreateMutation={useCreateBiometricSyncHistoryMutation}
            canCreate={perms.canCreate}
            columns={[
              { id: 'deviceId', label: 'Device ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'syncMode', label: 'Mode' },
              { id: 'recordsReceived', label: 'Received' },
              { id: 'recordsProcessed', label: 'Processed' },
              { id: 'duplicatesIgnored', label: 'Duplicates' },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v} /> },
            ]}
            fields={[
              { name: 'deviceId', label: 'Biometric Device', type: 'entity-select', endpoint: '/api/hr/biometric-devices', required: true },
              { name: 'syncMode', label: 'Sync Mode', required: true, defaultValue: 'PULL' },
              { name: 'recordsReceived', label: 'Records Received', type: 'number', defaultValue: 0 },
              { name: 'recordsProcessed', label: 'Records Processed', type: 'number', defaultValue: 0 },
              { name: 'duplicatesIgnored', label: 'Duplicates Ignored', type: 'number', defaultValue: 0 },
              { name: 'recordsFailed', label: 'Records Failed', type: 'number', defaultValue: 0 },
              { name: 'status', label: 'Status', required: true, defaultValue: 'COMPLETED' },
            ]}
          />
        )}

        {activeTab === 'bio-logs' && (
          <HrResourceTab
            title="Biometric Device Logs"
            entityName="Device Log"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetBiometricDeviceLogsQuery}
            useCreateMutation={useCreateBiometricDeviceLogMutation}
            canCreate={perms.canCreate}
            columns={[
              { id: 'punchTime', label: 'Punch Time', sortable: true },
              { id: 'biometricUserId', label: 'Bio User ID' },
              { id: 'punchType', label: 'Type' },
              { id: 'processingStatus', label: 'Processing', render: (v) => <HrStatusBadge status={v} /> },
              { id: 'idempotencyKey', label: 'Idempotency Key', render: (v) => <span className="font-mono text-[11px]">{v || '-'}</span> },
            ]}
            fields={[
              { name: 'deviceId', label: 'Biometric Device', type: 'entity-select', endpoint: '/api/hr/biometric-devices', required: true },
              { name: 'biometricUserId', label: 'Biometric User ID', required: true },
              { name: 'punchTime', label: 'Punch Time (ISO-8601)', required: true },
              { name: 'punchType', label: 'Punch Type', defaultValue: 'IN' },
              { name: 'idempotencyKey', label: 'Idempotency Key', required: true },
              { name: 'processingStatus', label: 'Processing Status', defaultValue: 'PROCESSED' },
            ]}
          />
        )}
      </div>

      <HrCrudModal
        isOpen={isRollupOpen}
        onClose={() => setIsRollupOpen(false)}
        title="Rollup Daily Attendance from Punches"
        onSubmit={handleRollupSubmit}
        isSubmitting={isRollingUp}
        fields={[
          { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
          { name: 'workDate', label: 'Work Date', type: 'date', required: true, defaultValue: new Date().toISOString().slice(0, 10) },
        ]}
      />
    </div>
  );
}
