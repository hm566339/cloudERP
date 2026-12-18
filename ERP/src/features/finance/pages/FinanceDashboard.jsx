import React, { useState, useEffect, useMemo, useCallback } from 'react';
import { 
  RefreshCw, TrendingUp, TrendingDown, Wallet, AlertTriangle, 
  Calendar, Clock, DollarSign, User, Shield, Key, LayoutGrid,
  PieChart, Activity, Bell, FileText, CheckCircle2, Navigation,
  BookOpen
} from 'lucide-react';
import { dashboardFinanceApi } from '../../../api/account/dashboard';
import { FinanceDashboardSkeleton } from '../../../components/common/SkeletonLoader';
import StatCard from '../../../components/common/StatCard';
import ErrorState from '../../../components/common/ErrorState';
import PageHeader from '../../../components/common/PageHeader';
import ChartCard from '../../../components/reports/ChartCard';
import DashboardSection from '../../../components/common/DashboardSection';
import ActivityList from '../../../components/common/ActivityList';
import ApprovalList from '../../../components/common/ApprovalList';
import AlertList from '../../../components/common/AlertList';
import NavigationCard from '../../../components/common/NavigationCard';

import { formatCurrency } from '../../../utils/formatters';
import { useAppSelector } from '../../../app/hooks';
import { selectCurrentUser } from '../../../features/auth/authSlice';
import { resolveRolePermissions } from '../../../config/rbacConfig';
import { useRoutePath } from '../../../hooks/useRoutePath';

const CHART_DATA_KEYS = ['value'];
const FINANCIAL_POSITION_COLORS = ['#059669', '#E11D48', '#0284C7'];
const EMPTY_ARRAY = [];

function FinanceDashboard() {
  const { buildPath } = useRoutePath();
  const currentUser = useAppSelector(selectCurrentUser);
  const selectedCompany = useAppSelector((state) => state.company.selectedCompany);
  
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const fetchDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await dashboardFinanceApi.getFinanceDashboard();
      if (res.success) {
        setData(res.data);
      } else {
        setError(res.message || 'Failed to fetch dashboard data');
      }
    } catch (err) {
      setError(err.message || 'An error occurred fetching dashboard data');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchDashboard();
  }, [fetchDashboard]);

  const rbac = resolveRolePermissions(currentUser?.role || 'viewer');
  const roleLabel = (currentUser?.role || 'viewer').replace(/_/g, ' ');

  // Transform existing API data for the new Generic Chart component
  const chartData = useMemo(() => {
    if (!data) return EMPTY_ARRAY;
    return [
      { name: 'Receivables', value: data.totalReceivables || 0 },
      { name: 'Payables', value: data.totalPayables || 0 },
      { name: 'Cash', value: data.cashBalance || 0 },
    ];
  }, [data?.totalReceivables, data?.totalPayables, data?.cashBalance]);

  // Map top counterparties to activity-like list to reuse ActivityList (since we don't have real activities)
  const counterpartiesActivities = useMemo(() => {
    if (!data?.topCounterparties) return EMPTY_ARRAY;
    return data.topCounterparties.map((item, idx) => ({
      id: `cp-${idx}`,
      title: `Transaction with ${item.name}`,
      description: `Type: ${item.type} | Amount: ${formatCurrency(item.amount)}`,
      icon: DollarSign
    }));
  }, [data?.topCounterparties]);

  const alerts = useMemo(() => {
    if (!data) return EMPTY_ARRAY;
    const list = [];
    if (data.overdueReceivables > 0) {
      list.push({ id: 1, title: 'Overdue Receivables', message: `${formatCurrency(data.overdueReceivables)} overdue`, severity: 'HIGH' });
    }
    if (data.overduePayables > 0) {
      list.push({ id: 2, title: 'Overdue Payables', message: `${formatCurrency(data.overduePayables)} overdue`, severity: 'MEDIUM' });
    }
    return list;
  }, [data?.overdueReceivables, data?.overduePayables]);

  const navItems = useMemo(() => [
    { title: 'Revenue Management', path: buildPath('accounts/sales/invoices'), icon: TrendingUp },
    { title: 'Expense Management', path: buildPath('accounts/purchases/invoices'), icon: TrendingDown },
    { title: 'Journal Entries', path: buildPath('accounts/transactions/journal'), icon: FileText },
    { title: 'General Ledger', path: buildPath('accounts/reports/ledger'), icon: BookOpen },
    { title: 'Bank Accounts', path: buildPath('accounts/banking/bank-accounts'), icon: Wallet },
    { title: 'Chart of Accounts', path: buildPath('accounts/masters/coa'), icon: LayoutGrid },
  ], [buildPath]);

  if (loading && !data) return <div className="p-6"><FinanceDashboardSkeleton /></div>;
  if (error && !data) return <ErrorState message={error} onRetry={fetchDashboard} />;
  if (!data) return null;

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg)]">
      <PageHeader
        title="Finance Dashboard"
        description={`${selectedCompany?.name || 'Company'} • ${roleLabel} overview`}
        icon={LayoutGrid}
      >
        <button
          onClick={fetchDashboard}
          disabled={loading}
          className="btn-secondary flex items-center gap-1.5 text-xs h-8 px-3"
        >
          <RefreshCw size={13} className={loading ? 'animate-spin' : ''} />
          Refresh
        </button>
      </PageHeader>

      <div className="flex-1 p-4 lg:p-5 overflow-auto">
        <div className="max-w-[1440px] mx-auto space-y-5">
        {/* Section 1: Key Metrics */}
        <DashboardSection 
          title="Key Metrics" 
          icon={Activity} 
          description="Financial performance and health summary."
        >
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
            <StatCard
              title="Cash Balance"
              value={<span className="tabular-nums">{formatCurrency(data.cashBalance)}</span>}
              icon={Wallet}
              variant="success"
            />
            <StatCard
              title="Total Receivables"
              value={<span className="tabular-nums">{formatCurrency(data.totalReceivables)}</span>}
              icon={TrendingUp}
              variant="info"
            />
            <StatCard
              title="Total Payables"
              value={<span className="tabular-nums">{formatCurrency(data.totalPayables)}</span>}
              icon={TrendingDown}
              variant="warning"
            />
            <StatCard
              title="Cash Runway"
              value={<span className="tabular-nums">{`${(data.monthsOfCash || 0).toFixed(1)} Months`}</span>}
              icon={Calendar}
              variant="default"
            />
            
            {/* Mocked/Empty Metrics as per instructions */}
            <StatCard title="Revenue" value="No Data" icon={DollarSign} variant="default" subtitle="Data unavailable" compact />
            <StatCard title="Expenses" value="No Data" icon={FileText} variant="default" subtitle="Data unavailable" compact />
            <StatCard title="Sales Invoices" value="No Data" icon={FileText} variant="default" subtitle="Data unavailable" compact />
            <StatCard title="Pending Approvals" value="No Data" icon={Clock} variant="default" subtitle="Data unavailable" compact />
          </div>
        </DashboardSection>

        {/* Section 2: Analytics & Trends */}
        <DashboardSection 
          title="Analytics & Trends" 
          icon={PieChart}
          description="Visualized financial insights."
        >
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <ChartCard 
              title="Financial Position" 
              type="bar"
              data={chartData} 
              dataKeys={CHART_DATA_KEYS} 
              colors={FINANCIAL_POSITION_COLORS} 
              height={180}
            />
            <ChartCard 
              title="Revenue Trend" 
              description="Data missing from API"
              type="area"
              data={EMPTY_ARRAY} 
              height={180}
            />
            <ChartCard 
              title="Cash Flow" 
              description="Data missing from API"
              type="line"
              data={EMPTY_ARRAY} 
              height={180}
            />
            <ChartCard 
              title="Receivable Aging" 
              description="Data missing from API"
              type="bar"
              data={EMPTY_ARRAY} 
              height={180}
            />
          </div>
        </DashboardSection>

        {/* Section 3: Approvals, Alerts, Activity */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
          <DashboardSection title="Pending Approvals" icon={CheckCircle2} className="mb-0">
            <ApprovalList approvals={EMPTY_ARRAY} />
          </DashboardSection>

          <DashboardSection title="Alerts" icon={Bell} className="mb-0">
            <AlertList alerts={alerts} />
          </DashboardSection>

          <DashboardSection title="Recent Activity" icon={Activity} className="mb-0">
            <ActivityList activities={counterpartiesActivities} emptyMessage="No recent activities recorded." />
          </DashboardSection>
        </div>

        {/* Section 4: Module Navigation */}
        <DashboardSection 
          title="Module Navigation" 
          icon={Navigation}
          description="Quick access to key financial areas."
        >
          <NavigationCard items={navItems} />
        </DashboardSection>

        {/* Compact Account & Security Strip */}
        <div className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] px-4 py-3 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-9 h-9 rounded-full bg-[var(--color-primary)]/10 border border-[var(--color-primary)]/20 flex items-center justify-center text-[var(--color-primary)] shrink-0">
              <User size={16} />
            </div>
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <span className="text-sm font-semibold text-[var(--color-text-primary)] truncate">
                  {currentUser?.fullName || currentUser?.name || 'Unknown'}
                </span>
                <span className="inline-flex items-center px-2 py-0.5 rounded-md text-[11px] font-medium capitalize bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] border border-[var(--color-border)]">
                  {roleLabel}
                </span>
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[11px] font-medium bg-emerald-50 dark:bg-emerald-950/40 text-emerald-700 dark:text-emerald-300 border border-emerald-200/70 dark:border-emerald-800/50">
                  <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
                  Secure
                </span>
              </div>
              <div className="flex flex-wrap items-center gap-x-3 gap-y-0.5 text-xs text-[var(--color-text-muted)] mt-0.5">
                <span className="truncate">{currentUser?.email || 'N/A'}</span>
                <span>•</span>
                <span>{rbac.modules.length} modules accessible</span>
              </div>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2 shrink-0">
            <div className="hidden sm:flex items-center gap-1.5">
              {rbac.permissions.slice(0, 3).map(p => (
                <span key={p} className="text-[10px] font-semibold uppercase tracking-wider px-2 py-1 rounded bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] border border-[var(--color-border)]">
                  {p}
                </span>
              ))}
              {rbac.permissions.length > 3 && (
                <span className="text-[10px] font-semibold uppercase tracking-wider px-2 py-1 rounded bg-[var(--color-surface-2)] text-[var(--color-text-muted)] border border-[var(--color-border)]">
                  +{rbac.permissions.length - 3}
                </span>
              )}
            </div>
            <button
              type="button"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 border border-[var(--color-border)] text-xs font-medium rounded-lg text-[var(--color-text-primary)] bg-[var(--color-surface)] hover:bg-[var(--color-surface-2)] transition-colors"
            >
              <Key size={13} className="text-[var(--color-primary)]" />
              Change Password
            </button>
          </div>
        </div>
        </div>
      </div>
    </div>
  );
}

export default React.memo(FinanceDashboard);


