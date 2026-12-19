import React, { useState, useMemo } from 'react';
import { useParams } from 'react-router-dom';
import { BarChart3, Clock, Calendar, Wallet, ShieldCheck } from 'lucide-react';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs from '../../../components/module-tabs';
import DataTable from '../../../components/data-table';
import { FormField, Input, Select, EntitySearchSelect } from '../../../components/common';
import HrStatusBadge from '../components/HrStatusBadge';
import { useKeyboardShortcuts } from '../../../context/ShortcutContext';
import {
  useGetHrAttendanceSummaryReportQuery,
  useGetHrLeaveRegisterReportQuery,
  useGetHrPayrollRegisterReportQuery,
  useGetHrStatutorySummaryReportQuery,
} from '../../../api/hr';

const REPORT_TABS = [
  { key: 'attendance', label: 'Attendance Summary', icon: Clock },
  { key: 'leave', label: 'Leave Register', icon: Calendar },
  { key: 'payroll', label: 'Payroll Register', icon: Wallet },
  { key: 'statutory', label: 'Statutory Summary', icon: ShieldCheck },
];

export default function HrReportsPage() {
  const { companyId } = useParams();
  const [activeTab, setActiveTab] = useState('attendance');

  const hrReportShortcuts = useMemo(() => ({
    PRINT_CURRENT: () => window.print(),
  }), []);
  useKeyboardShortcuts(hrReportShortcuts);

  const today = new Date();
  const [fromDate, setFromDate] = useState(new Date(today.getFullYear(), today.getMonth(), 1).toISOString().slice(0, 10));
  const [toDate, setToDate] = useState(today.toISOString().slice(0, 10));
  const [year, setYear] = useState(String(today.getFullYear()));
  const [month, setMonth] = useState(String(today.getMonth() + 1));
  const [employeeId, setEmployeeId] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [payrollRunId, setPayrollRunId] = useState('');
  const [statutoryType, setStatutoryType] = useState('statutory');

  const { data: attRes, isLoading: attLoading, isFetching: attFetching, refetch: refetchAtt } =
    useGetHrAttendanceSummaryReportQuery(
      { fromDate, toDate, employeeId: employeeId || undefined, departmentId: departmentId || undefined, companyId },
      { skip: activeTab !== 'attendance' }
    );

  const { data: leaveRes, isLoading: leaveLoading, isFetching: leaveFetching, refetch: refetchLeave } =
    useGetHrLeaveRegisterReportQuery(
      { year: Number(year) || undefined, employeeId: employeeId || undefined, companyId },
      { skip: activeTab !== 'leave' }
    );

  const { data: payrollRes, isLoading: payrollLoading, isFetching: payrollFetching, refetch: refetchPayroll } =
    useGetHrPayrollRegisterReportQuery(
      { month: Number(month) || undefined, year: Number(year) || undefined, payrollRunId: payrollRunId || undefined, employeeId: employeeId || undefined, companyId },
      { skip: activeTab !== 'payroll' }
    );

  const { data: statRes, isFetching: statFetching, refetch: refetchStat } =
    useGetHrStatutorySummaryReportQuery(
      { type: statutoryType, month: Number(month) || undefined, year: Number(year) || undefined, payrollRunId: payrollRunId || undefined, companyId },
      { skip: activeTab !== 'statutory' }
    );

  const attReport = attRes?.data || attRes || {};
  const leaveReport = leaveRes?.data || leaveRes || {};
  const payrollReport = payrollRes?.data || payrollRes || {};
  const statReport = statRes?.data || statRes || {};

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in min-w-0 min-h-0">
      <PageHeader
        title="HR & Payroll Reports"
        description="View attendance summaries, leave registers, payroll registers, and statutory compliance summaries (PF, ESI, PT, TDS, LWF, Gratuity)."
        icon={BarChart3}
      />

      <ModuleTabs tabs={REPORT_TABS} module="HR" activeTab={activeTab} onTabChange={setActiveTab} />

      <div className="flex-1 p-0 overflow-hidden flex flex-col gap-0 min-h-0 min-w-0">

        {/* Filter Bar */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 p-4 rounded-none border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922]">
          {activeTab === 'attendance' && (
            <>
              <FormField label="From Date"><Input type="date" value={fromDate} onChange={(e) => setFromDate(e.target.value)} /></FormField>
              <FormField label="To Date"><Input type="date" value={toDate} onChange={(e) => setToDate(e.target.value)} /></FormField>
              <EntitySearchSelect label="Department" optionalLabel="Optional" value={departmentId || null} onChange={(val) => setDepartmentId(val || '')} endpoint="/api/hr/departments" companyId={companyId} placeholder="All departments" />
            </>
          )}
          {(activeTab === 'leave' || activeTab === 'payroll' || activeTab === 'statutory') && (
            <FormField label="Year"><Input type="number" value={year} onChange={(e) => setYear(e.target.value)} /></FormField>
          )}
          {(activeTab === 'payroll' || activeTab === 'statutory') && (
            <>
              <FormField label="Month (1-12)"><Input type="number" value={month} onChange={(e) => setMonth(e.target.value)} /></FormField>
              <EntitySearchSelect label="Payroll Run" optionalLabel="Optional" value={payrollRunId || null} onChange={(val) => setPayrollRunId(val || '')} endpoint="/api/hr/payroll-runs" companyId={companyId} placeholder="All payroll runs" />
            </>
          )}
          {activeTab === 'statutory' && (
            <FormField label="Statutory Summary">
              <Select value={statutoryType} onChange={(e) => setStatutoryType(e.target.value)}>
                <option value="statutory">All Statutory (PF, ESI, PT, TDS, LWF, Gratuity)</option>
                <option value="pf">PF Summary</option>
                <option value="esi">ESI Summary</option>
                <option value="pt">Professional Tax (PT) Summary</option>
                <option value="tds">TDS Summary</option>
              </Select>
            </FormField>
          )}
          {activeTab !== 'statutory' && (
            <EntitySearchSelect label="Employee" optionalLabel="Optional" value={employeeId || null} onChange={(val) => setEmployeeId(val || '')} endpoint="/api/hr/employees" companyId={companyId} placeholder="All employees" />
          )}
        </div>

        {activeTab === 'attendance' && (
          <div className="space-y-4">
            <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
              {[
                ['Present', attReport.presentCount ?? 0],
                ['Absent', attReport.absentCount ?? 0],
                ['Half Day', attReport.halfDayCount ?? 0],
                ['Late', attReport.lateCount ?? 0],
                ['OT Hours', attReport.totalOvertimeHours ?? 0],
              ].map(([lbl, val]) => (
                <div key={lbl} className="p-3 rounded-none border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922]">
                  <div className="text-[11px] text-zinc-500">{lbl}</div>
                  <div className="text-lg font-bold text-zinc-900 dark:text-[#E6E8EE]">{val}</div>
                </div>
              ))}
            </div>
            <DataTable
              title="Employee Attendance Breakdown"
              loading={attLoading}
              isRefreshing={attFetching}
              onRefresh={refetchAtt}
              data={attReport.employees || []}
              columns={[
                { id: 'employeeCode', label: 'Code' },
                { id: 'employeeName', label: 'Employee' },
                { id: 'presentDays', label: 'Present' },
                { id: 'absentDays', label: 'Absent' },
                { id: 'halfDays', label: 'Half Days' },
                { id: 'lateDays', label: 'Late' },
                { id: 'workingHours', label: 'Working Hrs' },
                { id: 'overtimeHours', label: 'OT Hrs' },
              ]}
            />
          </div>
        )}

        {activeTab === 'leave' && (
          <div className="space-y-4">
            <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
              {[
                ['Applications', leaveReport.totalApplications ?? 0],
                ['Approved', leaveReport.approvedCount ?? 0],
                ['Pending', leaveReport.pendingCount ?? 0],
                ['Approved Days', leaveReport.totalApprovedDays ?? 0],
                ['LWP Days', leaveReport.totalLwpDays ?? 0],
              ].map(([lbl, val]) => (
                <div key={lbl} className="p-3 rounded-none border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922]">
                  <div className="text-[11px] text-zinc-500">{lbl}</div>
                  <div className="text-lg font-bold text-zinc-900 dark:text-[#E6E8EE]">{val}</div>
                </div>
              ))}
            </div>
            <DataTable
              title="Employee Leave Balances"
              loading={leaveLoading}
              isRefreshing={leaveFetching}
              onRefresh={refetchLeave}
              data={leaveReport.balances || []}
              columns={[
                { id: 'employeeCode', label: 'Code' },
                { id: 'employeeName', label: 'Employee' },
                { id: 'leaveTypeCode', label: 'Leave Type' },
                { id: 'isPaid', label: 'Paid', render: (v) => (v !== false ? 'Yes' : 'LWP') },
                { id: 'allocatedDays', label: 'Allocated' },
                { id: 'usedDays', label: 'Used' },
                { id: 'pendingDays', label: 'Pending' },
              ]}
            />
          </div>
        )}

        {activeTab === 'payroll' && (
          <div className="space-y-4">
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              {[
                ['Employees', payrollReport.employeeCount ?? 0],
                ['Total Gross', payrollReport.totalGrossEarnings ?? 0],
                ['Total Deductions', payrollReport.totalDeductions ?? 0],
                ['Total Net Pay', payrollReport.totalNetPay ?? 0],
              ].map(([lbl, val]) => (
                <div key={lbl} className="p-3 rounded-none border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922]">
                  <div className="text-[11px] text-zinc-500">{lbl}</div>
                  <div className="text-lg font-bold text-zinc-900 dark:text-[#E6E8EE]">{val}</div>
                </div>
              ))}
            </div>
            <DataTable
              title="Payroll Register"
              loading={payrollLoading}
              isRefreshing={payrollFetching}
              onRefresh={refetchPayroll}
              data={payrollReport.items || []}
              columns={[
                { id: 'employeeCode', label: 'Code' },
                { id: 'employeeName', label: 'Employee' },
                { id: 'grossEarnings', label: 'Gross' },
                { id: 'lwpDeduction', label: 'LWP Ded.' },
                { id: 'advanceDeduction', label: 'Advance' },
                { id: 'loanDeduction', label: 'Loan EMI' },
                { id: 'totalDeductions', label: 'Total Ded.' },
                { id: 'netPay', label: 'Net Pay' },
                { id: 'paymentStatus', label: 'Status', render: (v) => <HrStatusBadge status={v || 'PENDING'} /> },
              ]}
            />
          </div>
        )}

        {activeTab === 'statutory' && (
          <div className="rounded-none border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] p-3 space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">
                Statutory Summary ({statReport.ruleType || statutoryType.toUpperCase()})
              </h2>
              <button type="button" onClick={refetchStat} className="text-xs font-semibold text-primary hover:underline">
                {statFetching ? 'Refreshing...' : 'Refresh'}
              </button>
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
              {[
                ['Employees', statReport.employeeCount ?? 0],
                ['PF (Employee)', statReport.pfEmployeeTotal ?? 0],
                ['PF (Employer)', statReport.pfEmployerTotal ?? 0],
                ['ESI (Employee)', statReport.esiEmployeeTotal ?? 0],
                ['ESI (Employer)', statReport.esiEmployerTotal ?? 0],
                ['Professional Tax', statReport.ptTotal ?? 0],
                ['TDS', statReport.tdsTotal ?? 0],
                ['LWF (Employee)', statReport.lwfEmployeeTotal ?? 0],
                ['LWF (Employer)', statReport.lwfEmployerTotal ?? 0],
                ['Gratuity Accrual', statReport.gratuityAccrualTotal ?? 0],
              ].map(([lbl, val]) => (
                <div key={lbl} className="p-3 rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-zinc-50 dark:bg-[#1D212C]">
                  <div className="text-[11px] text-zinc-500">{lbl}</div>
                  <div className="text-base font-bold text-zinc-900 dark:text-[#E6E8EE]">{val}</div>
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
