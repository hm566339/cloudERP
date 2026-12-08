import React from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Users, Calendar, Clock, Wallet, Building2, Factory, Megaphone, ArrowRight } from 'lucide-react';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs, { hrTabs } from '../../../components/module-tabs';
import HrStatusBadge from '../components/HrStatusBadge';
import {
  useGetEmployeesQuery,
  useGetLeaveApplicationsQuery,
  useGetAttendanceRecordsQuery,
  useGetPayrollRunsQuery,
  useGetHrAnnouncementsQuery,
} from '../../../api/hr';

function toList(res) {
  if (Array.isArray(res)) return res;
  if (Array.isArray(res?.data)) return res.data;
  if (Array.isArray(res?.content)) return res.content;
  return [];
}

export default function HRDashboard() {
  const { companyId } = useParams();
  const navigate = useNavigate();
  const hrBase = companyId ? `/company/${companyId}/hr` : '/hr';

  const { data: empRes } = useGetEmployeesQuery({ companyId, page: 1, size: 5 });
  const { data: leaveRes } = useGetLeaveApplicationsQuery({ companyId, page: 1, size: 5 });
  const { data: attRes } = useGetAttendanceRecordsQuery({ companyId, page: 1, size: 5 });
  const { data: runRes } = useGetPayrollRunsQuery({ companyId, page: 1, size: 5 });
  const { data: annRes } = useGetHrAnnouncementsQuery({ companyId, page: 1, size: 5 });

  const employees = toList(empRes);
  const leaves = toList(leaveRes);
  const runs = toList(runRes);
  const announcements = toList(annRes);

  const empTotal = empRes?._pageInfo?.totalElements ?? empRes?.pagination?.totalElements ?? employees.length;
  const leaveTotal = leaveRes?._pageInfo?.totalElements ?? leaveRes?.pagination?.totalElements ?? leaves.length;
  const attTotal = attRes?._pageInfo?.totalElements ?? attRes?.pagination?.totalElements ?? toList(attRes).length;
  const runTotal = runRes?._pageInfo?.totalElements ?? runRes?.pagination?.totalElements ?? runs.length;

  const cards = [
    { label: 'Total Employees', value: empTotal, icon: Users, path: `${hrBase}/employees`, accent: 'text-blue-600 bg-blue-50 dark:bg-blue-950/30 dark:text-blue-400' },
    { label: 'Attendance Records', value: attTotal, icon: Clock, path: `${hrBase}/attendance`, accent: 'text-emerald-600 bg-emerald-50 dark:bg-emerald-950/30 dark:text-emerald-400' },
    { label: 'Leave Applications', value: leaveTotal, icon: Calendar, path: `${hrBase}/leave`, accent: 'text-amber-600 bg-amber-50 dark:bg-amber-950/30 dark:text-amber-400' },
    { label: 'Payroll Runs', value: runTotal, icon: Wallet, path: `${hrBase}/payroll`, accent: 'text-purple-600 bg-purple-50 dark:bg-purple-950/30 dark:text-purple-400' },
  ];

  const quickLinks = [
    { label: 'Organization & Shifts', desc: 'Branches, departments, designations & shifts', icon: Building2, path: `${hrBase}/organization` },
    { label: 'Loans, Advances & F&F', desc: 'Overtime, advances, loans, arrears & settlements', icon: Wallet, path: `${hrBase}/loans-fnf` },
    { label: 'Workforce Allocations', desc: 'Assign staff to manufacturing orders & operations', icon: Factory, path: `${hrBase}/workforce` },
    { label: 'ESS & Announcements', desc: 'Company notices & employee HR requests', icon: Megaphone, path: `${hrBase}/ess` },
  ];

  return (
    <div className="space-y-4">
      <PageHeader
        title="HR & Payroll"
        description="Manage organization masters, employees, attendance, leave, payroll runs, statutory compliance, and workforce allocations."
        icon={Users}
      />

      <ModuleTabs tabs={hrTabs} module="HR" />

      <div className="px-3 sm:px-5 space-y-5 pb-6">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {cards.map((c) => {
            const Icon = c.icon;
            return (
              <button
                key={c.label}
                type="button"
                onClick={() => navigate(c.path)}
                className="text-left p-4 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] hover:border-primary/50 transition-colors shadow-sm"
              >
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold text-zinc-500 dark:text-[#A0A6B5]">{c.label}</span>
                  <span className={`p-2 rounded-lg ${c.accent}`}>
                    <Icon size={16} />
                  </span>
                </div>
                <div className="mt-2 text-2xl font-bold text-zinc-900 dark:text-[#E6E8EE]">{c.value}</div>
              </button>
            );
          })}
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
          {quickLinks.map((q) => {
            const Icon = q.icon;
            return (
              <button
                key={q.label}
                type="button"
                onClick={() => navigate(q.path)}
                className="flex items-center justify-between p-3.5 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] hover:bg-zinc-50 dark:hover:bg-[#1D212C] transition-colors text-left"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <Icon size={18} className="text-primary shrink-0" />
                  <div className="min-w-0">
                    <div className="text-xs font-bold text-zinc-900 dark:text-[#E6E8EE] truncate">{q.label}</div>
                    <div className="text-[11px] text-zinc-500 dark:text-[#A0A6B5] truncate">{q.desc}</div>
                  </div>
                </div>
                <ArrowRight size={14} className="text-zinc-400 shrink-0 ml-2" />
              </button>
            );
          })}
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <div className="rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] p-4 space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">Recent Leave Applications</h2>
              <button type="button" onClick={() => navigate(`${hrBase}/leave`)} className="text-xs font-semibold text-primary hover:underline">
                View all
              </button>
            </div>
            {leaves.length === 0 ? (
              <p className="text-xs text-zinc-500 dark:text-[#A0A6B5]">No leave applications yet.</p>
            ) : (
              <div className="divide-y divide-zinc-100 dark:divide-[#2A2F3D]">
                {leaves.map((l) => (
                  <div key={l.id} className="py-2 flex items-center justify-between gap-2 text-xs">
                    <div className="min-w-0">
                      <div className="font-semibold text-zinc-800 dark:text-[#E6E8EE] truncate">
                        {l.fromDate} → {l.toDate} ({l.totalDays}d)
                      </div>
                      <div className="text-[11px] text-zinc-500 truncate">{l.reason || 'Leave request'}</div>
                    </div>
                    <HrStatusBadge status={l.status} />
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] p-4 space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">Recent Payroll Runs & Announcements</h2>
              <button type="button" onClick={() => navigate(`${hrBase}/payroll`)} className="text-xs font-semibold text-primary hover:underline">
                Open Payroll
              </button>
            </div>
            {runs.length === 0 && announcements.length === 0 ? (
              <p className="text-xs text-zinc-500 dark:text-[#A0A6B5]">No recent payroll runs or announcements.</p>
            ) : (
              <div className="divide-y divide-zinc-100 dark:divide-[#2A2F3D]">
                {runs.slice(0, 3).map((r) => (
                  <div key={r.id} className="py-2 flex items-center justify-between gap-2 text-xs">
                    <div>
                      <div className="font-semibold text-zinc-800 dark:text-[#E6E8EE]">
                        Payroll {r.payrollMonth}/{r.payrollYear} ({r.runType || 'REGULAR'})
                      </div>
                      <div className="text-[11px] text-zinc-500">{r.periodStart} to {r.periodEnd}</div>
                    </div>
                    <HrStatusBadge status={r.status} />
                  </div>
                ))}
                {announcements.slice(0, 2).map((a) => (
                  <div key={a.id} className="py-2 flex items-center justify-between gap-2 text-xs">
                    <div className="min-w-0">
                      <div className="font-semibold text-zinc-800 dark:text-[#E6E8EE] truncate">{a.title}</div>
                      <div className="text-[11px] text-zinc-500 truncate">{a.content}</div>
                    </div>
                    <HrStatusBadge status={a.priority || 'INFO'} />
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
