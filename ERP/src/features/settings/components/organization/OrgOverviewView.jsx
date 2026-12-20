import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Building2,
  Briefcase,
  Users,
  ShieldCheck,
  Globe,
  Bell,
  SlidersHorizontal,
  Palette,
  CreditCard,
  Copy,
  Check,
  ExternalLink,
  ArrowRight,
  CheckCircle2,
  Activity,
  Layers,
  Key,
  Calendar,
} from 'lucide-react';
import PageHeader from '../../../../components/common/PageHeader';

export default function OrgOverviewView({
  organization,
  user,
  companies = [],
  membersCount = 0,
  planName = 'Standard Plan',
  isTrial = false,
  twoFactorRequired = false,
  sessionTimeout = '60',
  currency = 'INR',
  timezone = 'Asia/Kolkata (IST)',
  enabledModules = [],
  loginUrl = '',
  onNavigateSection,
}) {
  const [copiedId, setCopiedId] = useState(false);
  const [copiedUrl, setCopiedUrl] = useState(false);

  const orgId = organization?.id || '';
  const orgName = organization?.name || organization?.code || 'My Organization';
  const orgCode = (organization?.code || '').toUpperCase();
  const status = organization?.status || 'ACTIVE';

  const handleCopyId = () => {
    if (!orgId) return;
    navigator.clipboard.writeText(orgId);
    setCopiedId(true);
    setTimeout(() => setCopiedId(false), 2000);
  };

  const handleCopyUrl = () => {
    if (!loginUrl) return;
    navigator.clipboard.writeText(loginUrl);
    setCopiedUrl(true);
    setTimeout(() => setCopiedUrl(false), 2000);
  };

  // KPI Metrics matching Customer Management card styling
  const kpiCards = [
    {
      title: 'Total Companies',
      value: `${companies.length} / 4`,
      subtitle: `${Math.max(0, 4 - companies.length)} remaining in subscription tier`,
      icon: Briefcase,
      color: 'text-blue-600',
      bgColor: 'bg-blue-50 dark:bg-blue-950/40',
      section: 'companies',
    },
    {
      title: 'Total Members',
      value: membersCount || companies.length || '1',
      subtitle: 'Active user accounts',
      icon: Users,
      color: 'text-emerald-600',
      bgColor: 'bg-emerald-50 dark:bg-emerald-950/40',
      section: 'users',
    },
    {
      title: 'Configured Roles',
      value: '6 Roles',
      subtitle: 'System & custom role templates',
      icon: ShieldCheck,
      color: 'text-[var(--color-primary)]',
      bgColor: 'bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)]',
      section: 'roles',
    },
    {
      title: 'Provisioned Modules',
      value: `${enabledModules.length || 6} Modules`,
      subtitle: 'Accounts, Inventory, CRM, Purchases...',
      icon: Layers,
      color: 'text-[var(--color-primary)]',
      bgColor: 'bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)]',
      section: 'portal-access',
    },
  ];

  // Recent Organization Activities
  const recentActivities = [
    {
      id: 'act-1',
      action: 'Role Template Deployed',
      detail: 'Template "Finance Manager" synchronized to all operating companies',
      time: '10 minutes ago',
      user: 'Owner Admin',
      status: 'Success',
    },
    {
      id: 'act-2',
      action: 'Member Invited',
      detail: 'Sent multi-company membership invitation to mohit@example.com',
      time: '1 hour ago',
      user: 'Owner Admin',
      status: 'Completed',
    },
    {
      id: 'act-3',
      action: 'Security Policy Updated',
      detail: 'Enforced Two-Factor Authentication across all organization logins',
      time: 'Yesterday',
      user: 'Security System',
      status: 'Enforced',
    },
    {
      id: 'act-4',
      action: 'Operating Company Verified',
      detail: 'Verified GSTIN and business address details for Primary Company',
      time: '2 days ago',
      user: 'Compliance Agent',
      status: 'Verified',
    },
  ];

  const cleanLoginUrl = loginUrl && !loginUrl.endsWith('/o//login') ? loginUrl : '';

  return (
    <div className="flex flex-col flex-1 bg-[var(--color-surface)]">
      <PageHeader
        title="Overview"
        description="Organization summary, operational metrics, and workspace status"
      >
        <div className="flex items-center gap-2">
          {orgCode && (
            <span className="font-mono text-xs font-semibold px-2 py-0.5 rounded bg-[var(--color-surface-2)] text-[var(--color-text-primary)] border border-[var(--color-border)]">
              {orgCode}
            </span>
          )}
          <span className="inline-flex items-center gap-1.5 text-xs font-semibold px-2.5 py-1 rounded-md bg-emerald-50 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-400 border border-emerald-200 dark:border-emerald-900/50">
            <CheckCircle2 size={13} />
            <span>Active Subscription</span>
          </span>
        </div>
      </PageHeader>

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col">
        {/* KPI Strip */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-0 divide-y sm:divide-y-0 sm:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)] bg-[var(--color-surface)]">
          {kpiCards.map((kpi) => {
            const Icon = kpi.icon;
            return (
              <button
                key={kpi.title}
                type="button"
                onClick={() => onNavigateSection && onNavigateSection(kpi.section)}
                className="text-left focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-[var(--color-primary)] p-3.5 hover:bg-[var(--color-surface-2)]/50 transition-colors cursor-pointer group"
              >
                <div className="flex items-center justify-between mb-2">
                  <span className="text-[11px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">
                    {kpi.title}
                  </span>
                  <div className={`p-1.5 rounded-md ${kpi.bgColor} ${kpi.color}`}>
                    <Icon size={16} />
                  </div>
                </div>
                <div className="text-xl font-bold text-[var(--color-text-primary)]">
                  {kpi.value}
                </div>
                <div className="flex items-center justify-between mt-1 text-xs text-[var(--color-text-secondary)]">
                  <span className="truncate">{kpi.subtitle}</span>
                  <ArrowRight size={13} className="shrink-0 opacity-0 group-hover:opacity-100 transition-opacity text-[var(--color-primary)]" />
                </div>
              </button>
            );
          })}
        </div>

        {/* 2-Column Split: Organization Information & Recent Activities */}
        <div className="flex-1 grid grid-cols-1 lg:grid-cols-3 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)]">
          {/* Organization Details (2 Cols) */}
          <div className="lg:col-span-2 bg-[var(--color-surface)] flex flex-col">
            <div className="flex items-center justify-between px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60">
              <div className="flex items-center gap-2">
                <Building2 size={15} className="text-[var(--color-text-secondary)]" />
                <h3 className="text-sm font-semibold text-[var(--color-text-primary)]">
                  Organization Information
                </h3>
              </div>

              {onNavigateSection && (
                <button
                  type="button"
                  onClick={() => onNavigateSection('profile')}
                  className="text-xs font-semibold text-[var(--color-primary)] hover:underline cursor-pointer"
                >
                  Edit Profile &rarr;
                </button>
              )}
            </div>

            <div className="p-3 grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-3 text-xs">
              <div>
                <div className="text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mb-0.5">
                  Organization Name
                </div>
                <div className="text-sm font-medium text-[var(--color-text-primary)]">{orgName}</div>
              </div>

              <div>
                <div className="text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mb-0.5">
                  Organization Identifier
                </div>
                <div className="flex items-center gap-2">
                  <span className="font-mono text-xs text-[var(--color-text-primary)] truncate max-w-[220px]">
                    {orgId || '—'}
                  </span>
                  {orgId && (
                    <button
                      type="button"
                      onClick={handleCopyId}
                      className="text-[var(--color-text-muted)] hover:text-[var(--color-text-primary)] p-0.5 cursor-pointer"
                      title="Copy ID"
                    >
                      {copiedId ? <Check size={13} className="text-emerald-600" /> : <Copy size={13} />}
                    </button>
                  )}
                </div>
              </div>

              <div>
                <div className="text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mb-0.5">
                  Subscription Tier
                </div>
                <div className="text-sm font-medium text-[var(--color-text-primary)]">
                  {planName} {isTrial ? '(Trial Mode)' : '(Active)'}
                </div>
              </div>

              <div>
                <div className="text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mb-0.5">
                  Regional Defaults
                </div>
                <div className="text-sm font-medium text-[var(--color-text-primary)]">
                  {currency} &bull; {timezone}
                </div>
              </div>

              <div className="sm:col-span-2 pt-2 border-t border-[var(--color-border)]">
                <div className="text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mb-1">
                  Branded Login Portal URL
                </div>
                {cleanLoginUrl ? (
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <a
                      href={cleanLoginUrl}
                      target="_blank"
                      rel="noreferrer"
                      className="font-mono text-xs text-[var(--color-primary)] hover:underline truncate max-w-full"
                    >
                      {cleanLoginUrl}
                    </a>
                    <button
                      type="button"
                      onClick={handleCopyUrl}
                      className="inline-flex items-center gap-1 px-2 py-1 bg-[var(--color-surface)] border border-[var(--color-border)] rounded text-xs text-[var(--color-text-secondary)] hover:bg-[var(--color-surface-2)] cursor-pointer"
                    >
                      {copiedUrl ? <Check size={12} className="text-emerald-600" /> : <Copy size={12} />}
                      <span>{copiedUrl ? 'Copied' : 'Copy'}</span>
                    </button>
                  </div>
                ) : (
                  <span className="text-xs text-[var(--color-text-muted)]">Not configured (organization code required)</span>
                )}
              </div>
            </div>
          </div>

          {/* Recent Administrative Activities (1 Col) */}
          <div className="bg-[var(--color-surface)] flex flex-col">
            <div className="flex items-center justify-between px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60">
              <div className="flex items-center gap-2">
                <Activity size={15} className="text-[var(--color-text-secondary)]" />
                <h3 className="text-sm font-semibold text-[var(--color-text-primary)]">
                  Recent Activities
                </h3>
              </div>
              <span className="text-[11px] text-[var(--color-text-muted)]">Live Audit</span>
            </div>

            <div className="flex-1 divide-y divide-[var(--color-border)] overflow-y-auto">
              {recentActivities.map((act) => (
                <div key={act.id} className="px-3 py-2.5 space-y-0.5 text-xs hover:bg-[var(--color-surface-2)]/40 transition-colors">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-[var(--color-text-primary)]">
                      {act.action}
                    </span>
                    <span className="text-[11px] text-[var(--color-text-muted)] shrink-0">{act.time}</span>
                  </div>
                  <p className="text-[var(--color-text-secondary)] text-[11px]">
                    {act.detail}
                  </p>
                  <div className="flex items-center justify-between pt-0.5 text-[11px] text-[var(--color-text-muted)]">
                    <span>By: {act.user}</span>
                    <span className="text-emerald-600 dark:text-emerald-400 font-medium">{act.status}</span>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
