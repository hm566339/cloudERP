import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { CreditCard, Send, Plus, Clock, Banknote, Landmark, RotateCcw, TrendingUp, FileCheck } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs from '../../../components/module-tabs';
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
  { key: 'overtime', label: 'Overtime', icon: Clock },
  { key: 'advances', label: 'Salary Advances', icon: Banknote },
  { key: 'loans', label: 'Employee Loans', icon: Landmark },
  { key: 'repayments', label: 'Loan Repayments', icon: RotateCcw },
  { key: 'arrears', label: 'Payroll Arrears', icon: TrendingUp },
  { key: 'fnf', label: 'F&F Settlements', icon: FileCheck },
];

const TAB_CREATE_LABELS = {
  overtime: 'New Overtime Record',
  advances: 'New Salary Advance',
  loans: 'New Employee Loan',
  repayments: 'New Loan Repayment',
  arrears: 'New Payroll Arrear',
  fnf: 'New F&F Settlement',
};

export default function HrLoansFnfPage() {
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const { payroll: perms } = useHrPermissions();
  const [activeTab, setActiveTab] = useState('overtime');
  const [createTrigger, setCreateTrigger] = useState(0);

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

  const activeCreateLabel = TAB_CREATE_LABELS[activeTab];

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <PageHeader
        title="Loans, Advances, Overtime & F&F"
        description="Manage overtime records, salary advances (with workflow approvals), employee loans & repayments, payroll arrears, and F&F settlements."
        icon={CreditCard}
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
        {activeTab === 'overtime' && (
          <HrResourceTab
            title="Overtime Records"
            entityName="Overtime Record"
            companyId={companyId}
            createSignal={createTrigger}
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
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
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
            createSignal={createTrigger}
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
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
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
            createSignal={createTrigger}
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
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'loanCode', label: 'Loan Code', autoCodeEntity: 'EMPLOYEE_LOAN' },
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
            createSignal={createTrigger}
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
              { name: 'loanId', label: 'Loan', type: 'entity-select', endpoint: '/api/hr/employee-loans', required: true },
              { name: 'payrollItemId', label: 'Payroll Item', type: 'entity-select', endpoint: '/api/hr/payroll-items' },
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
            createSignal={createTrigger}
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
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'employeeSalaryId', label: 'Employee Salary', type: 'entity-select', endpoint: '/api/hr/employee-salaries', required: true },
              { name: 'payrollItemId', label: 'Payroll Item', type: 'entity-select', endpoint: '/api/hr/payroll-items' },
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
            createSignal={createTrigger}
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
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'payrollRunId', label: 'Payroll Run', type: 'entity-select', endpoint: '/api/hr/payroll-runs' },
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
