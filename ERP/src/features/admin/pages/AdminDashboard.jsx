import React, { useEffect, useState } from 'react';
import { useAppSelector } from '../../../app/hooks';
import { Activity, Users, Server, Clock, User, Info, CheckCircle2, XCircle, AlertTriangle } from 'lucide-react';
import { checkBackendHealth } from '../../../services/apiService';
import { getDashboard } from '../../../api/sso/dashboard';
import { createLogger } from '../../../utils/logger';

const logger = createLogger('ADMIN_DASHBOARD');

/**
 * Admin Dashboard
 * Provides system overview, health checks, and administrative controls
 */
export default function AdminDashboard() {
  const auth = useAppSelector((state) => state.auth ?? {});
  const selectedCompany = useAppSelector((state) => state.company?.selectedCompany ?? null);
  const [systemHealth, setSystemHealth] = useState(null);
  const [loading, setLoading] = useState(true);
  const [dashboardData, setDashboardData] = useState(null);
  const [metricsLoading, setMetricsLoading] = useState(false);

  const effectiveCompanyId = (selectedCompany?.id && selectedCompany.id !== 'all')
    ? selectedCompany.id
    : auth?.user?.companyId;

  useEffect(() => {
    const checkHealth = async () => {
      try {
        logger.debug('Checking system health for admin dashboard');
        const isHealthy = await checkBackendHealth();
        setSystemHealth(isHealthy);
      } catch (error) {
        logger.error('Health check failed', { message: error.message });
        setSystemHealth(false);
      } finally {
        setLoading(false);
      }
    };

    checkHealth();
  }, []);

  useEffect(() => {
    if (!effectiveCompanyId) {
      setDashboardData(null);
      return;
    }

    let isMounted = true;
    setMetricsLoading(true);
    getDashboard(effectiveCompanyId)
      .then((data) => {
        if (isMounted) {
          setDashboardData(data);
        }
      })
      .catch((err) => {
        logger.warn('Failed to fetch dashboard metrics for company', { companyId: effectiveCompanyId, err });
        if (isMounted) {
          setDashboardData(null);
        }
      })
      .finally(() => {
        if (isMounted) {
          setMetricsLoading(false);
        }
      });

    return () => {
      isMounted = false;
    };
  }, [effectiveCompanyId]);

  return (
    <div className="w-full min-h-full flex flex-col bg-[var(--color-surface)] space-y-0 animate-fade-in">
      {/* ── Page Header ── */}
      <div className="px-3 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface)]">
        <h1 className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">Admin Dashboard</h1>
        <p className="text-xs text-[var(--color-text-muted)] mt-0.5">System overview and configuration</p>
      </div>

      {/* ── Top Status Cards (4-Column Responsive Grid) ── */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-0 divide-y sm:divide-y-0 sm:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)]">
        {/* Backend Health */}
        <div className="p-3.5 bg-[var(--color-surface)] flex flex-col justify-between">
          <div className="flex items-center justify-between">
            <div className="w-8 h-8 rounded-lg bg-[var(--color-primary-light)] border border-[var(--color-primary)]/40 flex items-center justify-center text-[var(--color-primary)] shrink-0">
              <Server size={16} strokeWidth={1.75} />
            </div>
            {!loading && (
              <span className={`inline-flex items-center gap-1 text-[11px] font-semibold px-2 py-0.5 rounded-full ${systemHealth === true
                  ? 'text-emerald-700 dark:text-emerald-300 bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200/60 dark:border-emerald-800/50'
                  : systemHealth === false
                    ? 'text-rose-700 dark:text-rose-300 bg-rose-50 dark:bg-rose-950/40 border border-rose-200/60 dark:border-rose-800/50'
                    : 'text-amber-700 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/40 border border-amber-200/60 dark:border-amber-800/50'
                }`}>
                {systemHealth === true ? (
                  <><CheckCircle2 size={12} /> Healthy</>
                ) : systemHealth === false ? (
                  <><XCircle size={12} /> Offline</>
                ) : (
                  <><AlertTriangle size={12} /> Degraded</>
                )}
              </span>
            )}
          </div>
          <div className="mt-2.5">
            <span className="text-xs font-medium text-[var(--color-text-muted)] block mb-0.5">Backend Health</span>
            <p className={`text-xl font-bold tracking-tight ${loading
                ? 'text-[var(--color-text-muted)] text-base font-semibold'
                : systemHealth === true
                  ? 'text-emerald-600 dark:text-emerald-400'
                  : systemHealth === false
                    ? 'text-rose-600 dark:text-rose-400'
                    : 'text-amber-600 dark:text-amber-400'
              }`}>
              {loading ? 'Checking...' : systemHealth ? 'Online' : 'Offline'}
            </p>
          </div>
        </div>

        {/* Active Users */}
        <div className="p-3.5 bg-[var(--color-surface)] flex flex-col justify-between">
          <div className="flex items-center justify-between">
            <div className="w-8 h-8 rounded-lg bg-blue-50 dark:bg-blue-950/40 border border-blue-200/60 dark:border-blue-800/40 flex items-center justify-center text-blue-600 dark:text-blue-400 shrink-0">
              <Users size={16} strokeWidth={1.75} />
            </div>
            {dashboardData?.companyName && (
              <span className="inline-flex items-center text-[10px] font-semibold px-2 py-0.5 rounded-full text-blue-700 dark:text-blue-300 bg-blue-50 dark:bg-blue-950/40 border border-blue-200/60 dark:border-blue-800/50 truncate max-w-[120px]" title={dashboardData.companyName}>
                {dashboardData.companyName}
              </span>
            )}
          </div>
          <div className="mt-2.5">
            <span className="text-xs font-medium text-[var(--color-text-muted)] block mb-0.5">Active Users</span>
            <p className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight tabular-nums">
              {metricsLoading ? '...' : (dashboardData?.users?.active ?? 0)}
            </p>
            <p className="text-[11px] text-[var(--color-text-muted)] mt-0.5">
              {dashboardData?.users
                ? `${dashboardData.users.total ?? 0} total registered users`
                : (effectiveCompanyId ? 'Loading metrics...' : 'Select a company')}
            </p>
          </div>
        </div>

        {/* System Uptime */}
        <div className="p-3.5 bg-[var(--color-surface)] flex flex-col justify-between">
          <div className="flex items-center justify-between">
            <div className="w-8 h-8 rounded-lg bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200/60 dark:border-emerald-800/40 flex items-center justify-center text-emerald-600 dark:text-emerald-400 shrink-0">
              <Clock size={16} strokeWidth={1.75} />
            </div>
            <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2 py-0.5 rounded-full text-emerald-700 dark:text-emerald-300 bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200/60 dark:border-emerald-800/50">
              <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
              Operational
            </span>
          </div>
          <div className="mt-2.5">
            <span className="text-xs font-medium text-[var(--color-text-muted)] block mb-0.5">System Uptime</span>
            <p className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight tabular-nums">99.9%</p>
          </div>
        </div>

        {/* Active Sessions */}
        <div className="p-3.5 bg-[var(--color-surface)] flex flex-col justify-between">
          <div className="flex items-center justify-between">
            <div className="w-8 h-8 rounded-lg bg-amber-50 dark:bg-amber-950/40 border border-amber-200/60 dark:border-amber-800/40 flex items-center justify-center text-amber-600 dark:text-amber-400 shrink-0">
              <Activity size={16} strokeWidth={1.75} />
            </div>
            <span className="inline-flex items-center text-[11px] font-semibold px-2 py-0.5 rounded-full text-[var(--color-text-secondary)] bg-[var(--color-surface-2)] border border-[var(--color-border)]">
              {dashboardData?.sessions ? `${dashboardData.sessions.active ?? 0} Live` : 'Optimal'}
            </span>
          </div>
          <div className="mt-2.5">
            <span className="text-xs font-medium text-[var(--color-text-muted)] block mb-0.5">Active Sessions</span>
            <p className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight tabular-nums">
              {metricsLoading ? '...' : (dashboardData?.sessions?.active ?? 0)}
            </p>
            <p className="text-[11px] text-[var(--color-text-muted)] mt-0.5">
              {dashboardData?.sessions ? `${dashboardData.sessions.total ?? 0} total sessions` : 'Live company sessions'}
            </p>
          </div>
        </div>
      </div>

      {/* ── Current User Info & System Information (2-Column Split) ── */}
      <div className="flex-1 grid grid-cols-1 lg:grid-cols-2 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)]">
        {/* Current User Info */}
        <div className="bg-[var(--color-surface)] flex flex-col">
          <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
            <h2 className="text-xs font-bold uppercase tracking-wider text-[var(--color-text-secondary)] flex items-center gap-2">
              <User size={14} className="text-[var(--color-primary)]" />
              Current User Info
            </h2>
            <span className="text-[11px] font-medium text-[var(--color-text-muted)]">Authenticated Session</span>
          </div>

          <div className="p-3.5 grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-4">
            <div className="space-y-1">
              <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">User ID</label>
              <p className="inline-block text-xs font-mono font-medium text-[var(--color-text-primary)] break-all select-all bg-[var(--color-surface-2)] border border-[var(--color-border)] px-2 py-0.5 rounded">
                {auth?.user?.id || 'N/A'}
              </p>
            </div>

            <div className="space-y-1">
              <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Email</label>
              <p className="text-sm font-medium text-[var(--color-text-primary)] break-all">
                {auth?.user?.email || 'N/A'}
              </p>
            </div>

            <div className="space-y-1">
              <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Role</label>
              <div>
                <span className="inline-flex items-center text-xs font-mono font-semibold px-2 py-0.5 rounded bg-[var(--color-surface-2)] text-[var(--color-text-primary)] border border-[var(--color-border)]">
                  {auth?.user?.role || 'N/A'}
                </span>
              </div>
            </div>

            <div className="space-y-1">
              <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Company</label>
              <p className="text-sm font-medium text-[var(--color-text-primary)]">
                {dashboardData?.companyName || selectedCompany?.companyName || auth?.user?.companyName || 'N/A'}
              </p>
            </div>

            {dashboardData && (
              <div className="space-y-1.5 sm:col-span-2 pt-3 border-t border-[var(--color-border)]">
                <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Company Resources</label>
                <div className="flex gap-2.5 flex-wrap text-xs font-medium text-[var(--color-text-secondary)]">
                  <span className="bg-[var(--color-surface-2)] px-2.5 py-1 rounded border border-[var(--color-border)]">
                    Active Modules: <strong className="text-[var(--color-primary)] tabular-nums">{dashboardData?.modules?.active ?? 0}</strong>
                  </span>
                  <span className="bg-[var(--color-surface-2)] px-2.5 py-1 rounded border border-[var(--color-border)]">
                    Configured Roles: <strong className="text-[var(--color-primary)] tabular-nums">{dashboardData?.roles?.total ?? 0}</strong>
                  </span>
                  <span className="bg-[var(--color-surface-2)] px-2.5 py-1 rounded border border-[var(--color-border)]">
                    Active Sessions: <strong className="text-[var(--color-primary)] tabular-nums">{dashboardData?.sessions?.active ?? 0}</strong>
                  </span>
                </div>
              </div>
            )}
          </div>
        </div>

        {/* System Information */}
        <div className="bg-[var(--color-surface)] flex flex-col">
          <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
            <h2 className="text-xs font-bold uppercase tracking-wider text-[var(--color-text-secondary)] flex items-center gap-2">
              <Info size={14} className="text-[var(--color-primary)]" />
              System Information
            </h2>
            <span className="text-[11px] font-medium text-[var(--color-text-muted)]">Environment Diagnostics</span>
          </div>

          <div className="p-3.5 grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-4">
            <div className="space-y-1">
              <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Application Version</label>
              <p className="text-sm font-mono font-medium text-[var(--color-text-primary)]">v1.0.0</p>
            </div>

            <div className="space-y-1">
              <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Environment</label>
              <div>
                <span className="inline-flex items-center text-xs font-semibold px-2 py-0.5 rounded bg-[var(--color-primary-light)] text-[var(--color-primary)] border border-[var(--color-primary)]/40">
                  {import.meta.env.MODE === 'development' ? 'Development' : 'Production'}
                </span>
              </div>
            </div>

            <div className="space-y-1">
              <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">API Base URL</label>
              <p className="inline-block text-xs font-mono text-[var(--color-text-primary)] break-all select-all bg-[var(--color-surface-2)] border border-[var(--color-border)] px-2 py-0.5 rounded">
                {import.meta.env.VITE_API_URL || 'Default'}
              </p>
            </div>

            <div className="space-y-1">
              <label className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Browser</label>
              <p className="text-sm font-medium text-[var(--color-text-primary)] break-words">
                {typeof navigator !== 'undefined' ? navigator.userAgent.split(' ').slice(-2).join(' ') : 'Unknown'}
              </p>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
