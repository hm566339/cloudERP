import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { CreditCard, Send } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs, { hrTabs } from '../../../components/module-tabs';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import { extractHrApiError } from '../components/HrCrudModal';
import useHrPermissions from '../hooks/useHrPermissions';
import {
  useGetOvertimeRecordsQuery, useCreateOvertimeRecordMutation, useUpdateOvertimeRecordMutation, useDeleteOvertimeRecordMutation,
  useGetSalaryAdvancesQuery, useCreateSalaryAdvanceMutation, useUpdateSalaryAdvanceMutation, useDeleteSalaryAdvanceMutation, useSubmitSalaryAdvanceMutation,
  useGetEmployeeLoansQuery, useCreateEmployeeLoanMutation, useUpdateEmployeeLoanMutation, useDeleteEmployeeLoanMutation,
  useGetLoanRepaymentsQuery, useCreateLoanRepaymentMutation, useUpdateLoanRepaymentMutation, useDeleteLoanRepaymentMutation,
  useGetPayrollArrearsQuery, useCreatePayrollArrearMutation, useUpdatePayrollArrearMutation, useDeletePayrollArrearMutation,
  useGetFnfSettlementsQuery, useCreateFnfSettlementMutation, useUpdateFnfSettlementMutation, useDeleteFnfSettlementMutation,
} from '../../../api/hr';

const SUB_TABS = [
  { key: 'overtime', label: 'Overtime' },
  { key: 'advances', label: 'Salary Advances' },
  { key: 'loans', label: 'Employee Loans' },
  { key: 'repayments', label: 'Loan Repayments' },
  { key: 'arrears', label: 'Payroll Arrears' },
  { key: 'fnf', label: 'F&F Settlements' },
];

export default function HrLoansFnfPage() {
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const { payroll: perms } = useHrPermissions();
  const [activeTab, setActiveTab] = useState('overtime');

  const [submitAdvance] = useSubmitSalaryAdvanceMutation();

  const handleSubmitAdvance = async (row, refetch) => {
    try {
      await submitAdvance({ id: row.id, data: {}, companyId }).unwrap();
      dispatch(addAlert({ type: 'success', message: 'Salary advance submitted to approval workflow.' }));
      refetch?.();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, 'Failed to submit salary advance.') }));
    }
  };

  return (
    <div className="space-y-4">
      <PageHeader
        title="Loans, Advances, Overtime & F&F"
        description="Manage overtime records, salary advances (with workflow approvals), employee loans & repayments, payroll arrears, and F&F settlements."
        icon={CreditCard}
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

        {activeTab === 'overtime' && (
          <HrResourceTab
            title="Overtime Records"
            entityName="Overtime Record"
            companyId={companyId}
            useListQuery={useGetOvertimeRecordsQuery}
            useCreateMutation={useCreateOvertimeRecordMutation}
            useUpdateMutation={useUpdateOvertimeRecordMutation}
            useDeleteMutation={useDeleteOvertimeRecordMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'overtimeDate', label: 'Date', sortable: true },
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'hours', label: 'Hours' },
              { id: 'rateMultiplier', label: 'Multiplier' },
              { id: 'amount', label: 'Amount' },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true },
              { name: 'overtimeDate', label: 'Overtime Date', type: 'date', required: true },
              { name: 'hours', label: 'Hours', type: 'number', step: '0.25', required: true },
              { name: 'rateMultiplier', label: 'Rate Multiplier', type: 'number', step: '0.1', defaultValue: 1.5 },
              { name: 'amount', label: 'Amount', type: 'number', step: '0.01', required: true },
              { name: 'remarks', label: 'Remarks', type: 'textarea' },
            ]}
          />
        )}

        {activeTab === 'advances' && (
          <HrResourceTab
            title="Salary Advances"
            entityName="Salary Advance"
            companyId={companyId}
            useListQuery={useGetSalaryAdvancesQuery}
            useCreateMutation={useCreateSalaryAdvanceMutation}
            useUpdateMutation={useUpdateSalaryAdvanceMutation}
            useDeleteMutation={useDeleteSalaryAdvanceMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            isRowLocked={(r) => r?.status === 'APPROVED' || r?.status === 'PAID'}
            extraRowActions={[
              {
                key: 'submit',
                label: 'Submit to Workflow',
                icon: Send,
                when: (r) => perms.canSubmit && !r?.workflowTransactionId && (r?.status === 'DRAFT' || r?.status === 'PENDING' || !r?.status),
                onClick: handleSubmitAdvance,
                tooltip: 'Submit Salary Advance for Workflow Approval',
                className: 'hover:text-emerald-600 hover:bg-emerald-50 dark:hover:bg-emerald-950/40',
              },
            ]}
            columns={[
              { id: 'requestDate', label: 'Request Date', sortable: true },
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'amount', label: 'Amount' },
              { id: 'deductionMonth', label: 'Deduct Period', render: (v, r) => `${v}/${r.deductionYear}` },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v || 'DRAFT'} /> },
              { id: 'workflowStatus', label: 'Workflow', render: (v) => (v ? <HrStatusBadge status={v} /> : '-') },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true },
              { name: 'requestDate', label: 'Request Date', type: 'date', required: true },
              { name: 'amount', label: 'Amount', type: 'number', step: '0.01', required: true },
              { name: 'deductionMonth', label: 'Deduction Month (1-12)', type: 'number', required: true, defaultValue: new Date().getMonth() + 1 },
              { name: 'deductionYear', label: 'Deduction Year', type: 'number', required: true, defaultValue: new Date().getFullYear() },
              { name: 'reason', label: 'Reason', type: 'textarea' },
            ]}
          />
        )}

        {activeTab === 'loans' && (
          <HrResourceTab
            title="Employee Loans"
            entityName="Employee Loan"
            companyId={companyId}
            useListQuery={useGetEmployeeLoansQuery}
            useCreateMutation={useCreateEmployeeLoanMutation}
            useUpdateMutation={useUpdateEmployeeLoanMutation}
            useDeleteMutation={useDeleteEmployeeLoanMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'loanCode', label: 'Loan Code', sortable: true },
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'principalAmount', label: 'Principal' },
              { id: 'emiAmount', label: 'EMI' },
              { id: 'outstandingAmount', label: 'Outstanding' },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v || 'ACTIVE'} /> },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true },
              { name: 'loanCode', label: 'Loan Code', required: true },
              { name: 'principalAmount', label: 'Principal Amount', type: 'number', step: '0.01', required: true },
              { name: 'interestRate', label: 'Interest Rate (%)', type: 'number', step: '0.01', defaultValue: 0 },
              { name: 'tenureMonths', label: 'Tenure (Months)', type: 'number', required: true },
              { name: 'emiAmount', label: 'EMI Amount', type: 'number', step: '0.01', required: true },
              { name: 'outstandingAmount', label: 'Outstanding Amount', type: 'number', step: '0.01', required: true },
              { name: 'startMonth', label: 'Start Month (1-12)', type: 'number', required: true },
              { name: 'startYear', label: 'Start Year', type: 'number', required: true },
              { name: 'status', label: 'Status', defaultValue: 'ACTIVE' },
            ]}
          />
        )}

        {activeTab === 'repayments' && (
          <HrResourceTab
            title="Loan Repayments"
            entityName="Loan Repayment"
            companyId={companyId}
            useListQuery={useGetLoanRepaymentsQuery}
            useCreateMutation={useCreateLoanRepaymentMutation}
            useUpdateMutation={useUpdateLoanRepaymentMutation}
            useDeleteMutation={useDeleteLoanRepaymentMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'loanId', label: 'Loan ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'repaymentDate', label: 'Date', sortable: true },
              { id: 'amount', label: 'Amount' },
              { id: 'balanceAfter', label: 'Balance After' },
            ]}
            fields={[
              { name: 'loanId', label: 'Loan ID (UUID)', required: true },
              { name: 'payrollItemId', label: 'Payroll Item ID (UUID)' },
              { name: 'repaymentDate', label: 'Repayment Date', type: 'date', required: true },
              { name: 'amount', label: 'Amount', type: 'number', step: '0.01', required: true },
              { name: 'balanceAfter', label: 'Balance After', type: 'number', step: '0.01', required: true },
            ]}
          />
        )}

        {activeTab === 'arrears' && (
          <HrResourceTab
            title="Payroll Arrears"
            entityName="Payroll Arrear"
            companyId={companyId}
            useListQuery={useGetPayrollArrearsQuery}
            useCreateMutation={useCreatePayrollArrearMutation}
            useUpdateMutation={useUpdatePayrollArrearMutation}
            useDeleteMutation={useDeletePayrollArrearMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'arrearMonth', label: 'Period', render: (v, r) => `${v}/${r.arrearYear}` },
              { id: 'amount', label: 'Amount' },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v || 'PENDING'} /> },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true },
              { name: 'employeeSalaryId', label: 'Employee Salary ID (UUID)', required: true },
              { name: 'payrollItemId', label: 'Payroll Item ID (UUID)' },
              { name: 'arrearMonth', label: 'Arrear Month (1-12)', type: 'number', required: true },
              { name: 'arrearYear', label: 'Arrear Year', type: 'number', required: true },
              { name: 'amount', label: 'Amount', type: 'number', step: '0.01', required: true },
              { name: 'status', label: 'Status', defaultValue: 'PENDING' },
            ]}
          />
        )}

        {activeTab === 'fnf' && (
          <HrResourceTab
            title="Full & Final (F&F) Settlements"
            entityName="F&F Settlement"
            companyId={companyId}
            useListQuery={useGetFnfSettlementsQuery}
            useCreateMutation={useCreateFnfSettlementMutation}
            useUpdateMutation={useUpdateFnfSettlementMutation}
            useDeleteMutation={useDeleteFnfSettlementMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'exitDate', label: 'Exit Date', sortable: true },
              { id: 'leaveEncashmentAmount', label: 'Leave Encashment' },
              { id: 'gratuityAmount', label: 'Gratuity' },
              { id: 'netSettlementAmount', label: 'Net Settlement' },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true },
              { name: 'payrollRunId', label: 'Payroll Run ID (UUID)' },
              { name: 'exitDate', label: 'Exit Date', type: 'date', required: true },
              { name: 'leaveEncashmentDays', label: 'Leave Encashment Days', type: 'number', step: '0.5', defaultValue: 0 },
              { name: 'leaveEncashmentAmount', label: 'Leave Encashment Amount', type: 'number', step: '0.01', defaultValue: 0 },
              { name: 'gratuityAmount', label: 'Gratuity Amount', type: 'number', step: '0.01', defaultValue: 0 },
              { name: 'noticeRecoveryAmount', label: 'Notice Recovery Amount', type: 'number', step: '0.01', defaultValue: 0 },
              { name: 'loanRecoveryAmount', label: 'Loan Recovery Amount', type: 'number', step: '0.01', defaultValue: 0 },
              { name: 'netSettlementAmount', label: 'Net Settlement Amount', type: 'number', step: '0.01', required: true },
            ]}
          />
        )}
      </div>
    </div>
  );
}
