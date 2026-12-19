import React, { useMemo } from 'react';
import { useAppSelector } from '../../../app/hooks';
import { useGetMeQuery, useSsoGetMeQuery } from '../../../features/auth/services/authApi';
import { selectCurrentUser } from '../../../features/auth/authSlice';
import { User, Mail, Briefcase, Building2, Shield, Globe, Monitor, CheckCircle, XCircle, Clock } from 'lucide-react';
import { formatDate } from '../../../utils/dateFormatter';
import DetailsSection from '../../../components/common/DetailsSection';
import KeyValueGrid from '../../../components/common/KeyValueGrid';
import PageContainer from '../../../components/layout/PageContainer';
import SettingsNavbar from '../../../components/settings/SettingsNavbar';

export default function ProfilePage() {
  const user = useAppSelector(selectCurrentUser);
  const isSuperAdmin = user?.role === 'super_admin';
  const { data: getMeData, isLoading: accountLoading } = useGetMeQuery(undefined, { skip: isSuperAdmin });
  const { data: ssoData, isLoading: ssoLoading } = useSsoGetMeQuery(undefined, { skip: !isSuperAdmin });
  const data = isSuperAdmin ? ssoData : getMeData;
  const loading = accountLoading || ssoLoading;
  const roles = data?.roles || [];
  const portalAccess = data?.portalAccess || [];
  const sessions = data?.sessions || [];

  const getStatusBadge = (status, type) => {
    let colorClass = 'bg-zinc-100 dark:bg-[#1D212C] text-zinc-800 dark:text-[#E6E8EE]';
    if (type === 'email') {
      colorClass = status === 'VERIFIED' ? 'bg-emerald-50 dark:bg-emerald-950/40 text-emerald-700 dark:text-emerald-400 border border-emerald-200 dark:border-emerald-800' : 'bg-red-50 dark:bg-red-950/40 text-red-700 dark:text-red-400 border border-red-200 dark:border-red-800';
    } else if (type === 'account') {
      colorClass = status === 'ACTIVE' ? 'bg-emerald-50 dark:bg-emerald-950/40 text-emerald-700 dark:text-emerald-400 border border-emerald-200 dark:border-emerald-800' : 'bg-red-50 dark:bg-red-950/40 text-red-700 dark:text-red-400 border border-red-200 dark:border-red-800';
    } else if (type === 'boolean') {
      colorClass = status ? 'bg-emerald-50 dark:bg-emerald-950/40 text-emerald-700 dark:text-emerald-400 border border-emerald-200 dark:border-emerald-800' : 'bg-zinc-100 dark:bg-[#1D212C] text-zinc-700 dark:text-[#A0A6B5] border border-zinc-200 dark:border-[#2A2F3D]';
    }
    const label = type === 'boolean' ? (status ? 'Active' : 'Inactive') : status;
    return <span className={`inline-flex items-center px-2 py-0.5 rounded-md text-[11px] font-bold uppercase tracking-wider ${colorClass}`}>{label}</span>;
  };

  const getSessionRowClass = (tokenValidTill) => {
    if (!tokenValidTill) return 'bg-[var(--color-surface)]';
    const expiry = new Date(tokenValidTill).getTime();
    const now = Date.now();
    const timeDiff = expiry - now;

    if (timeDiff <= 0) return 'bg-red-50/50 dark:bg-red-950/20'; // Expired
    if (timeDiff <= 15 * 60 * 1000) return 'bg-amber-50/50 dark:bg-amber-950/20'; // Soon expiring (<= 15 mins)
    return 'bg-[var(--color-surface)]'; // Active
  };

  const getSessionStatusLabel = (tokenValidTill) => {
    if (!tokenValidTill) return { label: 'Unknown', icon: <Monitor size={14} className="text-zinc-400 dark:text-zinc-500" /> };
    const expiry = new Date(tokenValidTill).getTime();
    const now = Date.now();
    const timeDiff = expiry - now;

    if (timeDiff <= 0) return { label: 'Expired', icon: <XCircle size={14} className="text-red-500 dark:text-red-400" /> };
    if (timeDiff <= 15 * 60 * 1000) return { label: 'Expiring Soon', icon: <Clock size={14} className="text-amber-500 dark:text-amber-400" /> };
    return { label: 'Active', icon: <CheckCircle size={14} className="text-emerald-500 dark:text-emerald-400" /> };
  };

  if (loading || !user) {
    return (
      <div className="flex h-64 items-center justify-center">
        <div className="w-8 h-8 border-4 border-zinc-900 dark:border-primary border-t-transparent rounded-full animate-spin"></div>
      </div>
    );
  }

  // Generate avatar initials
  const initials = (user.fullName || user.username || 'U').substring(0, 2).toUpperCase();

  return (
    <div className="bg-[var(--color-bg)] min-h-full">
      <SettingsNavbar activeTab="my_account" />
      <PageContainer maxWidth="w-full" className="gap-0">
        {/* Compact Identity Header */}
        <div className="flex items-center gap-3.5 bg-[var(--color-surface)] px-4 py-3 rounded-none border border-[var(--color-border)]">
          <div className="h-11 w-11 rounded-full bg-[var(--color-primary)] flex items-center justify-center text-white text-base font-semibold shrink-0">
            {initials}
          </div>
          <div className="min-w-0">
            <h1 className="text-lg font-semibold text-[var(--color-text-primary)] truncate">
              {user.fullName || user.username}
            </h1>
            <p className="text-xs text-[var(--color-text-muted)] flex items-center gap-1.5 mt-0.5">
              <Building2 size={13} className="shrink-0" />
              <span>Company Code:</span>
              <span className="font-mono px-1.5 py-0.5 bg-[var(--color-surface-2)] rounded text-[var(--color-text-primary)] border border-[var(--color-border)] text-[11px]">
                {user.companyCode || '-'}
              </span>
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-3">
          {/* Personal Information & Account */}
          <div className="space-y-3 lg:col-span-1">
            <DetailsSection title="Personal Information" icon={User}>
              <KeyValueGrid
                className="lg:grid-cols-1 xl:grid-cols-1 sm:grid-cols-2"
                items={[
                  { label: 'Full Name', value: user.fullName || user.name || user.displayName || (user.firstName || user.lastName ? `${user.firstName || ''} ${user.lastName || ''}`.trim() : null) || user.username },
                  { label: 'Username', value: user.username, mono: true },
                  { label: 'Employee ID', value: user.empId, mono: true },
                  { label: 'Email', value: user.email },
                ]}
              />
            </DetailsSection>

            <DetailsSection title="Account Status" icon={Shield}>
              <div className="space-y-2">
                <div className="flex justify-between items-center bg-[var(--color-surface-2)]/60 px-3 py-2 rounded-none border border-[var(--color-border)]">
                  <span className="text-xs font-medium text-[var(--color-text-secondary)]">Email Verification</span>
                  {getStatusBadge(user.emailStatus, 'email')}
                </div>
                <div className="flex justify-between items-center bg-[var(--color-surface-2)]/60 px-3 py-2 rounded-none border border-[var(--color-border)]">
                  <span className="text-xs font-medium text-[var(--color-text-secondary)]">Account Standing</span>
                  {getStatusBadge(user.accountStatus, 'account')}
                </div>
              </div>
            </DetailsSection>

            <DetailsSection title="Assigned Roles" icon={Briefcase}>
              <div className="space-y-2">
                {roles.length === 0 ? (
                  <p className="text-xs text-[var(--color-text-muted)]">No roles assigned.</p>
                ) : (
                  roles.map((role, idx) => (
                    <div key={idx} className="flex justify-between items-center bg-[var(--color-surface-2)]/60 px-3 py-2 rounded-none border border-[var(--color-border)]">
                      <span className="text-sm font-medium text-[var(--color-text-primary)]">{role.name}</span>
                      {getStatusBadge(role.status, 'boolean')}
                    </div>
                  ))
                )}
              </div>
            </DetailsSection>
          </div>

          {/* Portal Access & Sessions */}
          <div className="space-y-3 lg:col-span-2">
            <DetailsSection title="Portal Access" icon={Globe}>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                {portalAccess.length === 0 ? (
                  <p className="text-xs text-[var(--color-text-muted)] col-span-2">No portal access granted.</p>
                ) : (
                  portalAccess.map((portal, idx) => (
                    <div
                      key={idx}
                      className={`p-3 rounded-lg border ${portal.status ? 'border-[var(--color-border)] bg-[var(--color-surface-2)]/40' : 'border-[var(--color-border)] bg-[var(--color-surface-2)]/20 opacity-75'}`}
                    >
                      <div className="flex justify-between items-start mb-2">
                        <h4 className="text-sm font-semibold text-[var(--color-text-primary)]">{portal.moduleName}</h4>
                        {getStatusBadge(portal.status, 'boolean')}
                      </div>
                      <div className="text-xs text-[var(--color-text-secondary)] space-y-1">
                        <p><span className="font-medium text-[var(--color-text-muted)]">Host:</span> {portal.host}</p>
                        <p><span className="font-medium text-[var(--color-text-muted)]">Username:</span> {portal.username}</p>
                      </div>
                      {portal.status && (
                        <a
                          href={portal.host}
                          target="_blank"
                          rel="noreferrer"
                          className="mt-2.5 inline-flex items-center text-xs font-semibold text-[var(--color-primary)] hover:underline"
                        >
                          Open Portal &rarr;
                        </a>
                      )}
                    </div>
                  ))
                )}
              </div>
            </DetailsSection>

            <DetailsSection title="Active Sessions" icon={Monitor} noPadding>
              <div className="erp-table-container">
                <table className="min-w-full divide-y divide-[var(--color-border)]">
                  <thead className="bg-[var(--color-surface-2)]/60">
                    <tr>
                      <th className="px-4 py-2 text-left text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider">Status</th>
                      <th className="px-4 py-2 text-left text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider">Module / Username</th>
                      <th className="px-4 py-2 text-left text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider">IP / Browser</th>
                      <th className="px-4 py-2 text-left text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider">Login Time</th>
                      <th className="px-4 py-2 text-left text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider">Expires</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--color-border)]">
                    {sessions.length === 0 ? (
                      <tr>
                        <td colSpan="5" className="px-4 py-6 text-center text-xs text-[var(--color-text-muted)]">No active sessions</td>
                      </tr>
                    ) : (
                      sessions.map((session, idx) => {
                        const status = getSessionStatusLabel(session.accessTokenValidTill);
                        return (
                          <tr key={idx} className={`${getSessionRowClass(session.accessTokenValidTill)} hover:bg-[var(--color-surface-2)]/40 transition-colors`}>
                            <td className="px-4 py-2 whitespace-nowrap">
                              <div className="flex items-center gap-1.5">
                                {status.icon}
                                <span className="text-xs font-medium text-[var(--color-text-primary)]">{status.label}</span>
                              </div>
                            </td>
                            <td className="px-4 py-2 whitespace-nowrap">
                              <div className="text-sm font-medium text-[var(--color-text-primary)]">{session.moduleName || '-'}</div>
                              <div className="text-[11px] text-[var(--color-text-muted)]">{session.username}</div>
                            </td>
                            <td className="px-4 py-2 whitespace-nowrap">
                              <div className="text-sm text-[var(--color-text-primary)]">{session.ipAddress || '-'}</div>
                              <div className="text-[11px] text-[var(--color-text-muted)] truncate max-w-[150px]" title={session.userAgent}>{session.userAgent || '-'}</div>
                            </td>
                            <td className="px-4 py-2 whitespace-nowrap text-xs text-[var(--color-text-secondary)]">
                              {session.createdAt ? formatDate(session.createdAt) : '-'}
                            </td>
                            <td className="px-4 py-2 whitespace-nowrap text-xs text-[var(--color-text-secondary)]">
                              {session.accessTokenValidTill ? formatDate(session.accessTokenValidTill) : '-'}
                            </td>
                          </tr>
                        );
                      })
                    )}
                  </tbody>
                </table>
              </div>
            </DetailsSection>
          </div>
        </div>
      </PageContainer>
    </div>
  );
}
