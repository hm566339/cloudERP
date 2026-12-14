import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { Calendar, Send, Plus, FileText, Scale, BookOpen, Tag, ShieldCheck } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs from '../../../components/module-tabs';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import HrWorkflowCell from '../components/HrWorkflowCell';
import { extractHrApiError } from '../components/HrCrudModal';
import useHrPermissions from '../hooks/useHrPermissions';
import useHrTabWorkflows from '../hooks/useHrTabWorkflows';
import {
  useGetLeaveApplicationsQuery, useCreateLeaveApplicationMutation, useUpdateLeaveApplicationMutation, useDeleteLeaveApplicationMutation, useSubmitLeaveApplicationMutation,
  useGetLeaveBalancesQuery, useCreateLeaveBalanceMutation, useUpdateLeaveBalanceMutation, useDeleteLeaveBalanceMutation,
  useGetLeaveLedgerEntriesQuery, useCreateLeaveLedgerEntryMutation,
  useGetLeaveTypesQuery, useCreateLeaveTypeMutation, useUpdateLeaveTypeMutation, useDeleteLeaveTypeMutation,
  useGetLeavePoliciesQuery, useCreateLeavePolicyMutation, useUpdateLeavePolicyMutation, useDeleteLeavePolicyMutation,
  useGetHolidaysQuery, useCreateHolidayMutation, useUpdateHolidayMutation, useDeleteHolidayMutation,
} from '../../../api/hr';

const SUB_TABS = [
  { key: 'applications', label: 'Leave Applications', icon: FileText },
  { key: 'balances', label: 'Leave Balances', icon: Scale },
  { key: 'ledger', label: 'Leave Ledger', icon: BookOpen },
  { key: 'types', label: 'Leave Types', icon: Tag },
  { key: 'policies', label: 'Leave Policies', icon: ShieldCheck },
  { key: 'holidays', label: 'Holidays', icon: Calendar },
];

const TAB_CREATE_LABELS = {
  applications: 'New Leave Application',
  balances: 'New Leave Balance',
  ledger: 'New Ledger Entry',
  types: 'New Leave Type',
  policies: 'New Leave Policy',
  holidays: 'New Holiday',
};

export default function LeaveManagement() {
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const { leave: perms } = useHrPermissions();
  const automationsByTabKey = useHrTabWorkflows(companyId);
  const [activeTab, setActiveTab] = useState('applications');
  const [createTrigger, setCreateTrigger] = useState(0);

  const [submitLeave] = useSubmitLeaveApplicationMutation();

  const handleSubmitLeave = async (row, refetch) => {
    try {
      await submitLeave({ id: row.id, data: {}, companyId }).unwrap();
      dispatch(addAlert({ type: 'success', message: 'Leave application submitted to approval workflow.' }));
      refetch?.();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, 'Failed to submit leave application.') }));
    }
  };

  const activeCreateLabel = TAB_CREATE_LABELS[activeTab];

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <PageHeader
        title="Leave & Holidays"
        description="Apply for leave, submit to approval workflow, inspect balances and immutable ledger entries, and manage holiday calendars."
        icon={Calendar}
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

      <div className="flex-1 p-6 overflow-hidden flex flex-col min-h-0">
        {activeTab === 'applications' && (
          <HrResourceTab
            title="Leave Applications"
            entityName="Leave Application"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetLeaveApplicationsQuery}
            useCreateMutation={useCreateLeaveApplicationMutation}
            useUpdateMutation={useUpdateLeaveApplicationMutation}
            useDeleteMutation={useDeleteLeaveApplicationMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            isRowLocked={(r) => r?.status === 'APPROVED' || r?.status === 'CANCELLED'}
            extraRowActions={[
              {
                key: 'submit',
                label: 'Submit to Workflow',
                icon: Send,
                when: (r) => perms.canSubmit && !r?.workflowTransactionId && (r?.status === 'DRAFT' || r?.status === 'PENDING' || !r?.status),
                onClick: handleSubmitLeave,
                tooltip: 'Submit Leave Application for Workflow Approval',
                className: 'hover:text-emerald-600 hover:bg-emerald-50 dark:hover:bg-emerald-950/40',
              },
            ]}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'fromDate', label: 'From', sortable: true },
              { id: 'toDate', label: 'To', sortable: true },
              { id: 'totalDays', label: 'Days' },
              { id: 'reason', label: 'Reason' },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v || 'DRAFT'} /> },
              { id: 'workflowStatus', label: 'Workflow', render: (v) => <HrWorkflowCell workflowStatus={v} tabAutomation={automationsByTabKey.applications} /> },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'leaveTypeId', label: 'Leave Type', type: 'entity-select', endpoint: '/api/hr/leave-types', required: true },
              { name: 'fromDate', label: 'From Date', type: 'date', required: true },
              { name: 'toDate', label: 'To Date', type: 'date', required: true },
              { name: 'totalDays', label: 'Total Days', type: 'number', step: '0.5', required: true },
              { name: 'isHalfDay', label: 'Half Day', type: 'checkbox', defaultValue: false },
              { name: 'halfDaySession', label: 'Half Day Session (FIRST_HALF / SECOND_HALF)' },
              { name: 'reason', label: 'Reason', type: 'textarea', required: true },
            ]}
          />
        )}

        {activeTab === 'balances' && (
          <HrResourceTab
            title="Leave Balances"
            entityName="Leave Balance"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetLeaveBalancesQuery}
            useCreateMutation={useCreateLeaveBalanceMutation}
            useUpdateMutation={useUpdateLeaveBalanceMutation}
            useDeleteMutation={useDeleteLeaveBalanceMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'year', label: 'Year', sortable: true },
              { id: 'allocatedDays', label: 'Allocated' },
              { id: 'accruedDays', label: 'Accrued' },
              { id: 'pendingDays', label: 'Pending' },
              { id: 'usedDays', label: 'Used' },
              { id: 'carriedForwardDays', label: 'Carried Forward' },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'leaveTypeId', label: 'Leave Type', type: 'entity-select', endpoint: '/api/hr/leave-types', required: true },
              { name: 'year', label: 'Year', type: 'number', required: true, defaultValue: new Date().getFullYear() },
              { name: 'allocatedDays', label: 'Allocated Days', type: 'number', step: '0.5', defaultValue: 0 },
              { name: 'accruedDays', label: 'Accrued Days', type: 'number', step: '0.5', defaultValue: 0 },
              { name: 'usedDays', label: 'Used Days', type: 'number', step: '0.5', defaultValue: 0 },
              { name: 'pendingDays', label: 'Pending Days', type: 'number', step: '0.5', defaultValue: 0 },
              { name: 'carriedForwardDays', label: 'Carried Forward Days', type: 'number', step: '0.5', defaultValue: 0 },
            ]}
          />
        )}

        {activeTab === 'ledger' && (
          <HrResourceTab
            title="Leave Ledger Entries"
            entityName="Ledger Entry"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetLeaveLedgerEntriesQuery}
            useCreateMutation={useCreateLeaveLedgerEntryMutation}
            canCreate={perms.canCreate}
            columns={[
              { id: 'txDate', label: 'Date', sortable: true },
              { id: 'txType', label: 'Type', render: (v) => <HrStatusBadge status={v} /> },
              { id: 'daysDelta', label: 'Delta' },
              { id: 'balanceAfter', label: 'Balance After' },
              { id: 'reason', label: 'Reason' },
              { id: 'idempotencyKey', label: 'Idempotency Key', render: (v) => <span className="font-mono text-[11px]">{v || '-'}</span> },
            ]}
            fields={[
              { name: 'leaveBalanceId', label: 'Leave Balance', type: 'entity-select', endpoint: '/api/hr/leave-balances', required: true },
              { name: 'leaveApplicationId', label: 'Leave Application', type: 'entity-select', endpoint: '/api/hr/leave-applications' },
              { name: 'txType', label: 'Transaction Type (ACCRUAL / USAGE / REVERSAL)', required: true, defaultValue: 'USAGE' },
              { name: 'txDate', label: 'Date', type: 'date', required: true },
              { name: 'daysDelta', label: 'Days Delta', type: 'number', step: '0.5', required: true },
              { name: 'balanceAfter', label: 'Balance After', type: 'number', step: '0.5', required: true },
              { name: 'reason', label: 'Reason' },
              { name: 'idempotencyKey', label: 'Idempotency Key', required: true },
            ]}
          />
        )}

        {activeTab === 'types' && (
          <HrResourceTab
            title="Leave Types"
            entityName="Leave Type"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetLeaveTypesQuery}
            useCreateMutation={useCreateLeaveTypeMutation}
            useUpdateMutation={useUpdateLeaveTypeMutation}
            useDeleteMutation={useDeleteLeaveTypeMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'code', label: 'Code', sortable: true },
              { id: 'name', label: 'Leave Type', sortable: true },
              { id: 'annualQuota', label: 'Annual Quota' },
              { id: 'isPaid', label: 'Paid', render: (v) => (v !== false ? 'Yes' : 'No') },
              { id: 'requiresApproval', label: 'Approval', render: (v) => (v !== false ? 'Required' : 'Auto') },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'leavePolicyId', label: 'Leave Policy', type: 'entity-select', endpoint: '/api/hr/leave-policies' },
              { name: 'code', label: 'Code', autoCodeEntity: 'LEAVE_TYPE' },
              { name: 'name', label: 'Name', required: true },
              { name: 'annualQuota', label: 'Annual Quota (days)', type: 'number', step: '0.5', required: true, defaultValue: 12 },
              { name: 'carryForwardLimit', label: 'Carry Forward Limit', type: 'number', step: '0.5', defaultValue: 0 },
              { name: 'maxConsecutiveDays', label: 'Max Consecutive Days', type: 'number' },
              { name: 'isPaid', label: 'Paid Leave', type: 'checkbox', defaultValue: true },
              { name: 'requiresApproval', label: 'Requires Approval', type: 'checkbox', defaultValue: true },
              { name: 'encashmentAllowed', label: 'Encashment Allowed', type: 'checkbox', defaultValue: false },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'policies' && (
          <HrResourceTab
            title="Leave Policies"
            entityName="Leave Policy"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetLeavePoliciesQuery}
            useCreateMutation={useCreateLeavePolicyMutation}
            useUpdateMutation={useUpdateLeavePolicyMutation}
            useDeleteMutation={useDeleteLeavePolicyMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'code', label: 'Code', sortable: true },
              { id: 'name', label: 'Policy Name', sortable: true },
              { id: 'accrualFrequency', label: 'Accrual' },
              { id: 'sandwichRuleEnabled', label: 'Sandwich Rule', render: (v) => (v ? 'Yes' : 'No') },
              { id: 'isDefault', label: 'Default', render: (v) => (v ? 'Yes' : 'No') },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'code', label: 'Code', autoCodeEntity: 'LEAVE_POLICY' },
              { name: 'name', label: 'Policy Name', required: true },
              { name: 'accrualFrequency', label: 'Accrual Frequency', required: true, defaultValue: 'MONTHLY' },
              { name: 'allowNegativeBalance', label: 'Allow Negative Balance', type: 'checkbox', defaultValue: false },
              { name: 'sandwichRuleEnabled', label: 'Sandwich Rule Enabled', type: 'checkbox', defaultValue: false },
              { name: 'isDefault', label: 'Default Policy', type: 'checkbox', defaultValue: false },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'holidays' && (
          <HrResourceTab
            title="Holidays"
            entityName="Holiday"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetHolidaysQuery}
            useCreateMutation={useCreateHolidayMutation}
            useUpdateMutation={useUpdateHolidayMutation}
            useDeleteMutation={useDeleteHolidayMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'holidayDate', label: 'Date', sortable: true },
              { id: 'name', label: 'Holiday Name', sortable: true },
              { id: 'holidayType', label: 'Type' },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches' },
              { name: 'holidayDate', label: 'Holiday Date', type: 'date', required: true },
              { name: 'name', label: 'Holiday Name', required: true },
              { name: 'holidayType', label: 'Holiday Type', defaultValue: 'PUBLIC' },
              { name: 'description', label: 'Description', type: 'textarea' },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}
      </div>
    </div>
  );
}
