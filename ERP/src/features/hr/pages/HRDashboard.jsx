import React from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Users, Calendar, Clock, Wallet, Building2, Factory, Megaphone, ArrowRight } from 'lucide-react';
import PageHeader from '../../../components/common/PageHeader';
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
    { label: 'Payroll Runs', value: runTotal, icon: Wallet, path: `${hrBase}/payroll`, accent: 'text-[var(--color-primary)] bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] dark:text-[var(--color-primary)]' },
  ];

  const quickLinks = [
    { label: 'Organization & Shifts', desc: 'Branches, departments, designations & shifts', icon: Building2, path: `${hrBase}/organization` },
    { label: 'Loans, Advances & F&F', desc: 'Overtime, advances, loans, arrears & settlements', icon: Wallet, path: `${hrBase}/loans-fnf` },
    { label: 'Workforce Allocations', desc: 'Assign staff to manufacturing orders & operations', icon: Factory, path: `${hrBase}/workforce` },
    { label: 'ESS & Announcements', desc: 'Company notices & employee HR requests', icon: Megaphone, path: `${hrBase}/ess` },
  ];

  return (
    <div className="flex flex-col min-h-full bg-[var(--color-surface)]">
      <PageHeader
        title="HR & Payroll"
        description="Manage organization masters, employees, attendance, leave, payroll runs, statutory compliance, and workforce allocations."
        icon={Users}
      />

      <div className="p-0 flex-1 flex flex-col">
        <div className="w-full space-y-0 flex-1 flex flex-col">
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)]">
            {cards.map((c) => {
              const Icon = c.icon;
              return (
                <button
                  key={c.label}
                  type="button"
                  onClick={() => navigate(c.path)}
                  className="text-left p-3.5 rounded-none bg-[var(--color-surface)] hover:bg-[var(--color-surface-2)]/50 transition-colors cursor-pointer"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-medium text-[var(--color-text-secondary)] truncate">{c.label}</span>
                    <span className={`w-7 h-7 rounded-lg flex items-center justify-center shrink-0 ${c.accent}`}>
                      <Icon size={15} />
                    </span>
                  </div>
                  <div className="mt-1.5 text-xl font-bold text-[var(--color-text-primary)] tabular-nums">{c.value}</div>
                </button>
              );
            })}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-0 divide-y sm:divide-y-0 sm:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)]">
            {quickLinks.map((q) => {
              const Icon = q.icon;
              return (
                <button
                  key={q.label}
                  type="button"
                  onClick={() => navigate(q.path)}
                  className="flex items-center justify-between px-3.5 py-3 rounded-none bg-[var(--color-surface)] hover:bg-[var(--color-surface-2)]/60 transition-colors text-left group cursor-pointer"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-8 h-8 rounded-lg bg-[var(--color-surface-2)] border border-[var(--color-border)] flex items-center justify-center text-[var(--color-primary)] shrink-0">
                      <Icon size={15} />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs font-semibold text-[var(--color-text-primary)] truncate">{q.label}</div>
                      <div className="text-[11px] text-[var(--color-text-muted)] truncate">{q.desc}</div>
                    </div>
                  </div>
                  <ArrowRight size={14} className="text-[var(--color-text-muted)] opacity-60 group-hover:opacity-100 shrink-0 ml-2 transition-opacity" />
                </button>
              );
            })}
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)] flex-1">
            <div className="rounded-none bg-[var(--color-surface)] flex flex-col">
              <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
                <h2 className="text-xs font-bold uppercase tracking-wider text-[var(--color-text-secondary)]">Recent Leave Applications</h2>
                <button type="button" onClick={() => navigate(`${hrBase}/leave`)} className="text-xs font-semibold text-[var(--color-primary)] hover:underline cursor-pointer">
                  View all
                </button>
              </div>
              {leaves.length === 0 ? (
                <div className="flex-1 flex items-center justify-center p-6 text-center">
                  <p className="text-xs text-[var(--color-text-muted)]">No leave applications yet.</p>
                </div>
              ) : (
                <div className="divide-y divide-[var(--color-border)] px-3">
                  {leaves.map((l) => (
                    <div key={l.id} className="py-2.5 flex items-center justify-between gap-2 text-xs">
                      <div className="min-w-0">
                        <div className="font-semibold text-[var(--color-text-primary)] truncate">
                          {l.fromDate} → {l.toDate} ({l.totalDays}d)
                        </div>
                        <div className="text-[11px] text-[var(--color-text-muted)] truncate">{l.reason || 'Leave request'}</div>
                      </div>
                      <HrStatusBadge status={l.status} />
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="rounded-none bg-[var(--color-surface)] flex flex-col">
              <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
                <h2 className="text-xs font-bold uppercase tracking-wider text-[var(--color-text-secondary)]">Recent Payroll Runs &amp; Announcements</h2>
                <button type="button" onClick={() => navigate(`${hrBase}/payroll`)} className="text-xs font-semibold text-[var(--color-primary)] hover:underline cursor-pointer">
                  Open Payroll
                </button>
              </div>
              {runs.length === 0 && announcements.length === 0 ? (
                <div className="flex-1 flex items-center justify-center p-6 text-center">
                  <p className="text-xs text-[var(--color-text-muted)]">No recent payroll runs or announcements.</p>
                </div>
              ) : (
                <div className="divide-y divide-[var(--color-border)] px-3">
                {runs.slice(0, 3).map((r) => (
                  <div key={r.id} className="py-2 flex items-center justify-between gap-2 text-xs">
                    <div>
                      <div className="font-semibold text-[var(--color-text-primary)]">
                        Payroll {r.payrollMonth}/{r.payrollYear} ({r.runType || 'REGULAR'})
                      </div>
                      <div className="text-[11px] text-[var(--color-text-muted)]">{r.periodStart} to {r.periodEnd}</div>
                    </div>
                    <HrStatusBadge status={r.status} />
                  </div>
                ))}
                {announcements.slice(0, 2).map((a) => (
                  <div key={a.id} className="py-2 flex items-center justify-between gap-2 text-xs">
                    <div className="min-w-0">
                      <div className="font-semibold text-[var(--color-text-primary)] truncate">{a.title}</div>
                      <div className="text-[11px] text-[var(--color-text-muted)] truncate">{a.content}</div>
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
    </div>
  );
}
