import React from 'react';
import { Link } from 'react-router-dom';
import { useAppDispatch, useAppSelector } from '../../../app/hooks';
import { selectCurrentUser } from '../../auth/authSlice';
import { setThemeMode } from '../../theme/themeSlice';
import {
  Settings,
  ShieldCheck,
  CreditCard,
  GitBranch,
  Layers,
  Globe,
  Activity,
  BookOpen,
  UserCheck,
  Sun,
  Moon,
  Monitor,
  ArrowUpRight,
  User,
} from 'lucide-react';

const PLATFORM_CONFIG_LINKS = [
  {
    title: 'Subscription Plans',
    description: 'Manage SaaS tiers, trial limits, pricing, and feature entitlements.',
    path: '/super-admin/plans',
    icon: CreditCard,
  },
  {
    title: 'Workflow Templates',
    description: 'Configure global approval DAG templates available to organizations.',
    path: '/super-admin/workflow-templates',
    icon: GitBranch,
  },
  {
    title: 'Role Templates',
    description: 'Define baseline platform role blueprints and permission sets.',
    path: '/super-admin/role-templates',
    icon: UserCheck,
  },
  {
    title: 'CRM Integrations',
    description: 'Manage global Meta, IndiaMART, and TradeIndia integration providers.',
    path: '/super-admin/crm-integrations',
    icon: Globe,
  },
  {
    title: 'Modules & Routes',
    description: 'Inspect registered ERP modules and platform route mappings.',
    path: '/super-admin/modules',
    icon: Layers,
  },
  {
    title: 'System & Audit Logs',
    description: 'Review platform-wide activity trails and system diagnostics.',
    path: '/super-admin/system-logs',
    icon: Activity,
  },
];

const THEME_MODES = [
  { id: 'light', label: 'Light', icon: Sun },
  { id: 'dark', label: 'Dark', icon: Moon },
  { id: 'system', label: 'System', icon: Monitor },
];

export default function SuperAdminSettingsPage() {
  const dispatch = useAppDispatch();
  const currentUser = useAppSelector(selectCurrentUser);
  const themeMode = useAppSelector((s) => s.theme?.mode || 'system');

  return (
    <div className="w-full min-h-full flex flex-col bg-[var(--color-surface)] space-y-0 animate-fade-in">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 px-3 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface)]">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-md bg-[var(--color-surface-2)] border border-[var(--color-border)] flex items-center justify-center text-[var(--color-primary)] shrink-0">
            <Settings size={18} />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-base sm:text-lg font-semibold text-[var(--color-text-primary)] tracking-tight">
                Platform Settings
              </h1>
              <span className="px-1.5 py-0.5 rounded text-[10px] font-semibold uppercase tracking-wider bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
                Super Admin
              </span>
            </div>
            <p className="text-xs text-[var(--color-text-secondary)] mt-0.5">
              Manage your administrator console preferences and access global platform configurations.
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <Link
            to="/super-admin/user-manual"
            className="inline-flex items-center gap-1.5 px-3 h-8 rounded-md border border-[var(--color-border)] bg-[var(--color-surface)] text-xs font-semibold text-[var(--color-text-primary)] hover:bg-[var(--color-surface-2)] transition-colors"
          >
            <BookOpen size={14} />
            <span>User Manual</span>
          </Link>
          <Link
            to="/super-admin/profile"
            className="inline-flex items-center gap-1.5 px-3 h-8 rounded-md bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] text-white text-xs font-semibold transition-colors"
          >
            <User size={14} />
            <span>Admin Profile</span>
          </Link>
        </div>
      </div>

      {/* Top Grid: Console Appearance & Admin Session */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)]">
        {/* Console Appearance */}
        <div className="lg:col-span-7 bg-[var(--color-surface)] p-3.5 space-y-3">
          <div>
            <h2 className="text-sm font-semibold text-[var(--color-text-primary)]">
              Console Appearance
            </h2>
            <p className="text-xs text-[var(--color-text-secondary)] mt-0.5">
              Choose how the Super Admin console renders across sessions and pages.
            </p>
          </div>

          <div className="grid grid-cols-3 gap-2">
            {THEME_MODES.map(({ id, label, icon: Icon }) => {
              const isActive = themeMode === id;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => dispatch(setThemeMode(id))}
                  className={`flex items-center justify-center gap-1.5 py-2 px-3 rounded-md border text-xs font-semibold transition-colors cursor-pointer ${
                    isActive
                      ? 'bg-[var(--color-primary)] text-white border-[var(--color-primary)]'
                      : 'bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] border-[var(--color-border)] hover:text-[var(--color-text-primary)]'
                  }`}
                >
                  <Icon size={14} />
                  <span>{label}</span>
                </button>
              );
            })}
          </div>
        </div>

        {/* Active Super Admin Session */}
        <div className="lg:col-span-5 bg-[var(--color-surface)] p-3.5 flex flex-col justify-between space-y-3">
          <div className="flex items-start justify-between gap-3">
            <div>
              <h2 className="text-sm font-semibold text-[var(--color-text-primary)]">
                Administrator Session
              </h2>
              <p className="text-xs text-[var(--color-text-secondary)] mt-0.5">
                Signed in with global platform privileges.
              </p>
            </div>
            <ShieldCheck size={16} className="text-emerald-500 shrink-0" />
          </div>

          <div className="divide-y divide-[var(--color-border)] text-xs border-t border-[var(--color-border)]">
            <div className="flex items-center justify-between gap-2 py-1.5">
              <span className="text-[var(--color-text-secondary)]">Account</span>
              <span className="font-semibold text-[var(--color-text-primary)] truncate">
                {currentUser?.fullName || currentUser?.username || 'Super Admin'}
              </span>
            </div>
            <div className="flex items-center justify-between gap-2 py-1.5">
              <span className="text-[var(--color-text-secondary)]">Email</span>
              <span className="font-mono text-[11px] text-[var(--color-text-primary)] truncate">
                {currentUser?.email || '—'}
              </span>
            </div>
            <div className="flex items-center justify-between gap-2 pt-1.5">
              <span className="text-[var(--color-text-secondary)]">Scope</span>
              <span className="font-mono text-[11px] text-emerald-600 dark:text-emerald-400 font-semibold">
                GLOBAL_PLATFORM
              </span>
            </div>
          </div>
        </div>
      </div>

      {/* Global Platform Configuration Shortcuts */}
      <div className="flex-1 flex flex-col bg-[var(--color-surface)]">
        <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60">
          <h2 className="text-sm font-semibold text-[var(--color-text-primary)]">
            Global Platform Configuration
          </h2>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-0">
          {PLATFORM_CONFIG_LINKS.map((item) => {
            const Icon = item.icon;
            return (
              <Link
                key={item.path}
                to={item.path}
                className="group rounded-none bg-[var(--color-surface)] border-r border-b border-[var(--color-border)] hover:bg-[var(--color-surface-2)]/50 p-4 transition-colors flex flex-col justify-between gap-3"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="w-8 h-8 rounded-md bg-[var(--color-surface-2)] border border-[var(--color-border)] flex items-center justify-center text-[var(--color-primary)]">
                    <Icon size={16} />
                  </div>
                  <ArrowUpRight
                    size={14}
                    className="text-[var(--color-text-muted)] group-hover:text-[var(--color-primary)] transition-colors"
                  />
                </div>
                <div>
                  <h3 className="text-sm font-semibold text-[var(--color-text-primary)]">
                    {item.title}
                  </h3>
                  <p className="text-xs text-[var(--color-text-secondary)] mt-1 leading-relaxed">
                    {item.description}
                  </p>
                </div>
              </Link>
            );
          })}
        </div>
      </div>
    </div>
  );
}
