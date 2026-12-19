import React, { useMemo, useCallback, useState, useEffect } from 'react';
import { useNavigate, Link, Navigate } from 'react-router-dom';
import {
  Building2,
  Globe,
  Users,
  ShieldCheck,
  CreditCard,
  Layers,
  ArrowRight,
  Clock,
  CheckCircle2,
  AlertTriangle,
  Calculator,
  Boxes,
  ShoppingCart,
  Briefcase,
  Workflow,
  Factory,
  RefreshCw,
  ChevronRight,
  Lock,
  ArrowUpRight,
  ExternalLink,
  Check,
} from 'lucide-react';
import { useAppDispatch, useAppSelector } from '../../../app/hooks';
import { selectAuthContext } from '../../auth/authSlice';
import { setSelectedCompany, selectSelectedCompany } from '../../company-management/companySlice';
import { useAccessMode } from '../../../hooks/useAccessMode';
import { getEntitledModules, normalizeModuleName } from '../../../utils/moduleNormalization';
import OwnerLayout, { useIsOwnerLayout } from '../../../layouts/OwnerLayout';
import { useRBAC } from '../../../utils/rbac';
import {
  getOrganizationCompanies,
  getOrganizationSubscription,
} from '../../../api/sso/organizationSettings.api.js';

/**
 * Master catalog metadata for canonical ERP business modules.
 */
const MODULE_CATALOG_DETAILED = {
  ACCOUNT: {
    id: 'ACCOUNT',
    name: 'Finance & Accounts',
    code: 'accounts',
    shortName: 'Finance',
    description: 'General ledger, charts of accounts, journal vouchers, invoices, receivables & payables, and taxation reports.',
    icon: Calculator,
    color: 'text-emerald-600 dark:text-emerald-400',
    bgColor: 'bg-emerald-50 dark:bg-emerald-950/40',
    borderColor: 'hover:border-emerald-300 dark:hover:border-emerald-600/60',
    path: (companyId) => (companyId ? `/company/${companyId}/accounts/dashboard` : '/accounts/dashboard'),
  },
  INVENTORY: {
    id: 'INVENTORY',
    name: 'Inventory Management',
    code: 'inventory',
    shortName: 'Inventory',
    description: 'Real-time stock tracking, warehouses, product batches, inventory adjustments, and valuation analytics.',
    icon: Boxes,
    color: 'text-amber-600 dark:text-amber-400',
    bgColor: 'bg-amber-50 dark:bg-amber-950/40',
    borderColor: 'hover:border-amber-300 dark:hover:border-amber-600/60',
    path: (companyId) => (companyId ? `/company/${companyId}/inventory/dashboard` : '/inventory/dashboard'),
  },
  CRM: {
    id: 'CRM',
    name: 'Sales & CRM',
    code: 'crm',
    shortName: 'Sales CRM',
    description: 'Customer lifecycle, sales quotations, customer orders, lead pipelines, and commercial revenue performance.',
    icon: ShoppingCart,
    color: 'text-blue-600 dark:text-blue-400',
    bgColor: 'bg-blue-50 dark:bg-blue-950/40',
    borderColor: 'hover:border-blue-300 dark:hover:border-blue-600/60',
    path: (companyId) => (companyId ? `/company/${companyId}/crm/dashboard` : '/crm/dashboard'),
  },
  PURCHASES: {
    id: 'PURCHASES',
    name: 'Purchasing & Procurement',
    code: 'purchase',
    shortName: 'Purchasing',
    description: 'Purchase requisitions, supplier requests for quotation (RFQs), purchase orders, and vendor invoice settlements.',
    icon: Briefcase,
    color: 'text-rose-600 dark:text-rose-400',
    bgColor: 'bg-rose-50 dark:bg-rose-950/40',
    borderColor: 'hover:border-rose-300 dark:hover:border-rose-600/60',
    path: (companyId) => (companyId ? `/company/${companyId}/purchases` : '/purchase-requisitions'),
  },
  WORKFLOW: {
    id: 'WORKFLOW',
    name: 'Workflow Automation',
    code: 'workflow',
    shortName: 'Workflows',
    description: 'Multi-stage business process approvals, SLA monitoring, routing rules, and document lifecycle triggers.',
    icon: Workflow,
    color: 'text-[var(--color-primary)]',
    bgColor: 'bg-[var(--color-primary-light)]/70',
    borderColor: 'hover:border-[var(--color-primary)]/40',
    path: (companyId) => (companyId ? `/company/${companyId}/workflows` : '/workflows'),
  },
  SSO: {
    id: 'SSO',
    name: 'SSO & Administration',
    code: 'sso',
    shortName: 'SSO & Admin',
    description: 'Single sign-on, identity management, user provisioning, role-based access control, and organization audit logs.',
    icon: ShieldCheck,
    color: 'text-[var(--color-primary)] dark:text-[var(--color-primary)]',
    bgColor: 'bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)]',
    borderColor: 'hover:border-[var(--color-primary)]/40 dark:hover:border-[var(--color-primary)]/40',
    path: (companyId) => (companyId ? `/company/${companyId}/admin` : '/admin'),
  },
  HR: {
    id: 'HR',
    name: 'HR & Employees',
    code: 'hr',
    shortName: 'HR & Staff',
    description: 'Employee records, attendance, payroll processing, department assignments, and leave management.',
    icon: Users,
    color: 'text-teal-600 dark:text-teal-400',
    bgColor: 'bg-teal-50 dark:bg-teal-950/40',
    borderColor: 'hover:border-teal-300 dark:hover:border-teal-600/60',
    path: (companyId) => (companyId ? `/company/${companyId}/hr` : '/hr'),
  },
  MANUFACTURING: {
    id: 'MANUFACTURING',
    name: 'Manufacturing',
    code: 'manufacturing',
    shortName: 'Manufacturing',
    description: 'Bill of materials (BOM), production work orders, shop floor tracking, and job costing operations.',
    icon: Factory,
    color: 'text-cyan-600 dark:text-cyan-400',
    bgColor: 'bg-cyan-50 dark:bg-cyan-950/40',
    borderColor: 'hover:border-cyan-300 dark:hover:border-cyan-600/60',
    path: (companyId) => (companyId ? `/company/${companyId}/manufacturing` : '/manufacturing'),
  },
};

/**
 * Standard default core enterprise modules displayed in owner workspace.
 */
const DEFAULT_CORE_MODULE_KEYS = ['ACCOUNT', 'INVENTORY', 'CRM', 'PURCHASES', 'SSO'];

/**
 * OwnerDashboardContent.
 * Responsive, aligned, dynamic enterprise SaaS dashboard for Organization Owners.
 */
function OwnerDashboardContent() {
  const navigate = useNavigate();
  const dispatch = useAppDispatch();
  const authContext = useAppSelector(selectAuthContext);
  const selectedCompany = useAppSelector(selectSelectedCompany);

  const {
    organization,
    currentCompany,
    companies = [],
    subscription,
    user,
  } = authContext;

  const [liveCompanies, setLiveCompanies] = useState(companies);
  const [liveSubscription, setLiveSubscription] = useState(subscription);
  const [isLoading, setIsLoading] = useState(false);
  const [fetchError, setFetchError] = useState(null);

  const fetchDashboardData = useCallback(async () => {
    setIsLoading(true);
    setFetchError(null);
    try {
      const [compsRes, subRes] = await Promise.allSettled([
        getOrganizationCompanies(),
        getOrganizationSubscription(),
      ]);

      if (compsRes.status === 'fulfilled' && compsRes.value) {
        let list = [];
        if (Array.isArray(compsRes.value)) {
          list = compsRes.value;
        } else if (Array.isArray(compsRes.value.companies)) {
          list = compsRes.value.companies;
        } else if (Array.isArray(compsRes.value.data)) {
          list = compsRes.value.data;
        }
        if (list.length > 0) {
          setLiveCompanies(list);
        }
      }

      if (subRes.status === 'fulfilled' && subRes.value) {
        setLiveSubscription((prev) => ({ ...prev, ...subRes.value }));
      }
    } catch (err) {
      console.warn('Live owner dashboard data fetch warning:', err);
      setFetchError(err?.message || 'Failed to refresh dashboard metrics.');
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchDashboardData();
  }, [fetchDashboardData]);

  const effectiveCompanies = liveCompanies.length > 0 ? liveCompanies : companies;
  const effectiveSubscription = liveSubscription || subscription;

  const activeCompanyId =
    selectedCompany?.id || currentCompany?.id || (effectiveCompanies.length > 0 ? effectiveCompanies[0].id : null);
  const activeCompanyCode =
    selectedCompany?.code || currentCompany?.code || (effectiveCompanies.length > 0 ? effectiveCompanies[0].code : '');
  const activeCompanyName =
    selectedCompany?.name ||
    currentCompany?.name ||
    (effectiveCompanies.length > 0 ? effectiveCompanies[0].name : 'Primary Company');

  const {
    isTrial,
    isActive,
    isReadOnly,
    daysRemaining,
  } = useAccessMode();

  const entitledModules = useMemo(() => getEntitledModules(authContext), [authContext]);

  const handleSelectCompany = useCallback((comp) => {
    dispatch(
      setSelectedCompany({
        id: comp.id,
        code: comp.code,
        name: comp.name || comp.legalName,
      })
    );
  }, [dispatch]);

  const orgName = organization?.name || organization?.code || 'Organization';
  const orgCode = (organization?.code || '').toUpperCase();
  const ownerName = user?.fullName || user?.username || 'Organization Owner';
  const ownerEmail = user?.email || user?.username || '';
  const orgCurrency = organization?.currency || 'INR';
  const orgStatus = organization?.status || 'ACTIVE';

  // Subscription plan label formatting
  const planDisplay = effectiveSubscription?.planName || (effectiveSubscription?.planCode ? effectiveSubscription.planCode.replace(/_/g, ' ') : (isTrial ? 'Free Trial' : 'Enterprise Plan'));

  // ── DYNAMIC MODULE LAUNCHERS GENERATION ────────────────────────────────────
  // Does not hardcode to 5 cards: generates dynamically from existing organization API data.
  const availableModuleLaunchers = useMemo(() => {
    const rawModules = Array.isArray(authContext?.modules) ? authContext.modules : [];
    const moduleMap = new Map();

    // 1. Process any modules explicitly registered under the organization
    rawModules.forEach((m) => {
      const canonical = m?.canonical || normalizeModuleName(m);
      if (canonical) {
        moduleMap.set(canonical, m);
      }
    });

    // 2. Ensure all entitled active modules are represented
    (entitledModules || []).forEach((canonical) => {
      if (canonical && !moduleMap.has(canonical)) {
        moduleMap.set(canonical, { canonical, active: true });
      }
    });

    // 3. Ensure standard core modules are present so inactive/unprovisioned modules can be upgraded
    if (moduleMap.size === 0) {
      DEFAULT_CORE_MODULE_KEYS.forEach((key) => {
        moduleMap.set(key, { canonical: key });
      });
    } else {
      DEFAULT_CORE_MODULE_KEYS.forEach((key) => {
        if (!moduleMap.has(key)) {
          moduleMap.set(key, { canonical: key, active: false });
        }
      });
    }

    // 4. Preserve standard core order first, followed by any custom/dynamic extension modules
    const allDiscoveredKeys = Array.from(moduleMap.keys());
    const sortedKeys = [
      ...DEFAULT_CORE_MODULE_KEYS.filter((k) => allDiscoveredKeys.includes(k)),
      ...allDiscoveredKeys.filter((k) => !DEFAULT_CORE_MODULE_KEYS.includes(k)),
    ];

    return sortedKeys.map((canonical) => {
      const catalogInfo = MODULE_CATALOG_DETAILED[canonical];
      const rawInfo = moduleMap.get(canonical);

      const isEntitled =
        entitledModules.includes(canonical) ||
        (canonical === 'PURCHASES' && (entitledModules.includes('PURCHASES') || entitledModules.includes('ACCOUNT'))) ||
        (rawInfo?.active === true && (!entitledModules.length || entitledModules.includes(canonical)));

      if (catalogInfo) {
        return {
          ...catalogInfo,
          isEntitled,
          path: catalogInfo.path(activeCompanyId),
          name: rawInfo?.name && rawInfo.name !== canonical ? rawInfo.name : catalogInfo.name,
          description: rawInfo?.description || catalogInfo.description,
        };
      }

      // Dynamic fallback for any extension module returned by backend
      const rawName = rawInfo?.name || canonical;
      const rawCode = (rawInfo?.code || canonical).toLowerCase();
      return {
        id: canonical,
        name: rawName,
        code: rawCode,
        shortName: rawName,
        description: rawInfo?.description || `Enterprise ${rawName} application and operations management.`,
        icon: Boxes,
        color: 'text-zinc-700',
        bgColor: 'bg-zinc-100',
        borderColor: 'hover:border-zinc-300',
        path: activeCompanyId ? `/company/${activeCompanyId}/${rawCode}` : `/${rawCode}`,
        isEntitled,
      };
    });
  }, [authContext, entitledModules, activeCompanyId]);

  // Compute active count from dynamic launchers
  const entitledCount = useMemo(() => {
    return availableModuleLaunchers.filter((m) => m.isEntitled).length;
  }, [availableModuleLaunchers]);

  // Determine balanced responsive grid column classes based on module count
  const moduleGridColsClass = useMemo(() => {
    const count = availableModuleLaunchers.length;
    switch (count) {
      case 1:
        return 'grid-cols-1 max-w-md';
      case 2:
        return 'grid-cols-1 sm:grid-cols-2 max-w-3xl';
      case 3:
        return 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-3';
      case 4:
        return 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-4';
      case 5:
        // When 5 modules: 1 on mobile, 2 on small tablet, 3 on large tablet, ALL 5 IN A SINGLE ROW ON DESKTOP!
        return 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5';
      case 6:
        return 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6';
      default:
        return 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 2xl:grid-cols-5';
    }
  }, [availableModuleLaunchers.length]);

  return (
    <div className="w-full flex-1 flex flex-col min-w-0 bg-[var(--color-surface)]">
      <div className="w-full min-w-0">

        {/* ── 1. Compact Page Header ── */}
        <section className="bg-[var(--color-surface)] px-4 py-3 border-b border-[var(--color-border)] flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="min-w-0">
            <div className="flex items-center gap-1.5 text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider mb-0.5">
              <ShieldCheck size={13} className="text-[var(--color-primary)] shrink-0" />
              <span>Owner Workspace</span>
              {orgCode && (
                <>
                  <span className="text-[var(--color-border)]">•</span>
                  <span className="font-mono text-[var(--color-text-primary)] font-semibold">{orgCode}</span>
                </>
              )}
            </div>
            <h1 className="text-lg font-semibold text-[var(--color-text-primary)] tracking-tight">
              Owner Dashboard
            </h1>
            <p className="text-xs text-[var(--color-text-muted)] mt-0.5">
              Organization overview, company access and business module management.
            </p>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <Link
              to="/subscription"
              className="inline-flex items-center gap-1.5 h-8 px-3 rounded-md border border-[var(--color-border)] bg-[var(--color-surface)] hover:bg-[var(--color-surface-2)] text-[var(--color-text-primary)] text-xs font-medium transition-colors"
            >
              <CreditCard size={13} className="text-[var(--color-text-muted)]" />
              <span>Manage Plan</span>
            </Link>
            <button
              type="button"
              onClick={fetchDashboardData}
              disabled={isLoading}
              title="Refresh metrics"
              className="inline-flex items-center gap-1.5 h-8 px-3 rounded-md border border-[var(--color-border)] bg-[var(--color-surface)] hover:bg-[var(--color-surface-2)] text-[var(--color-text-primary)] text-xs font-medium transition-colors disabled:opacity-60"
            >
              <RefreshCw size={13} className={`text-[var(--color-text-muted)] ${isLoading ? 'animate-spin' : ''}`} />
              <span>Refresh</span>
            </button>
          </div>
        </section>

        {fetchError && (
          <div className="flex items-center justify-between px-4 py-2.5 bg-amber-500/10 border-b border-amber-500/25 text-xs text-amber-700 dark:text-amber-300">
            <span>Failed to refresh live organization data: {fetchError}</span>
            <button
              type="button"
              onClick={fetchDashboardData}
              className="font-semibold underline ml-2 hover:opacity-80"
            >
              Retry
            </button>
          </div>
        )}

        {/* ── 2. Summary KPI Strip ── */}
        <section className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 divide-y sm:divide-y-0 sm:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)] bg-[var(--color-surface)]">

          {/* KPI 1: Total Companies */}
          <Link
            to="/owner/companies"
            className="px-4 py-3 hover:bg-[var(--color-surface-2)]/50 transition-colors flex flex-col justify-between group"
          >
            <div className="flex items-center justify-between gap-2 mb-1.5">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider group-hover:text-[var(--color-text-primary)] transition-colors">
                Total Companies
              </span>
              <div className="w-6 h-6 rounded bg-[var(--color-primary-light)]/70 text-[var(--color-primary)] flex items-center justify-center shrink-0">
                <Building2 size={13} />
              </div>
            </div>
            <p className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight leading-none tabular-nums">
              {effectiveCompanies.length}
            </p>
            <div className="mt-2.5 flex items-center justify-between gap-1.5 text-[11px]">
              <span className="inline-flex items-center gap-1 px-1.5 py-0.5 rounded bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 font-medium">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                <span>{effectiveCompanies.length > 0 ? `${effectiveCompanies.length} Active` : '0 Active'}</span>
              </span>
              <span className="inline-flex items-center gap-1 text-[11px] text-[var(--color-text-muted)] font-medium group-hover:text-[var(--color-primary)] group-hover:underline">
                <span>View all</span>
                <ArrowRight size={11} />
              </span>
            </div>
          </Link>

          {/* KPI 2: Active Modules */}
          <Link
            to="/subscription"
            className="px-4 py-3 hover:bg-[var(--color-surface-2)]/50 transition-colors flex flex-col justify-between group"
          >
            <div className="flex items-center justify-between gap-2 mb-1.5">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider group-hover:text-[var(--color-text-primary)] transition-colors">
                Active Modules
              </span>
              <div className="w-6 h-6 rounded bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 flex items-center justify-center shrink-0">
                <Layers size={13} />
              </div>
            </div>
            <div className="flex items-baseline gap-1">
              <span className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight leading-none tabular-nums">
                {entitledCount}
              </span>
              <span className="text-xs font-normal text-[var(--color-text-muted)] tabular-nums">
                / {availableModuleLaunchers.length}
              </span>
            </div>
            <div className="mt-2.5 flex items-center justify-between gap-1.5 text-[11px]">
              <span className="inline-flex items-center gap-1 px-1.5 py-0.5 rounded bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 font-medium">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                <span>{entitledCount} Provisioned</span>
              </span>
              <span className="inline-flex items-center gap-1 text-[11px] text-[var(--color-text-muted)] font-medium group-hover:text-[var(--color-primary)] group-hover:underline">
                <span>Manage</span>
                <ArrowRight size={11} />
              </span>
            </div>
          </Link>

          {/* KPI 3: Subscription Status */}
          <Link
            to="/subscription"
            className="px-4 py-3 hover:bg-[var(--color-surface-2)]/50 transition-colors flex flex-col justify-between group"
          >
            <div className="flex items-center justify-between gap-2 mb-1.5">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider group-hover:text-[var(--color-text-primary)] transition-colors">
                Subscription
              </span>
              <div className="w-6 h-6 rounded bg-sky-500/10 text-sky-600 dark:text-sky-400 flex items-center justify-center shrink-0">
                <CreditCard size={13} />
              </div>
            </div>
            <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight leading-none truncate capitalize" title={planDisplay}>
              {planDisplay}
            </p>
            <div className="mt-2.5 flex items-center justify-between gap-1.5 text-[11px]">
              <span className={`inline-flex items-center gap-1 px-1.5 py-0.5 rounded font-medium ${isTrial
                ? 'bg-amber-500/10 text-amber-700 dark:text-amber-400'
                : 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-400'
                }`}>
                <Clock size={11} />
                <span>{daysRemaining !== null ? `${daysRemaining} days left` : 'Active'}</span>
              </span>
              <span className="inline-flex items-center gap-1 text-[11px] text-[var(--color-text-muted)] font-medium group-hover:text-[var(--color-primary)] group-hover:underline">
                <span>Details</span>
                <ArrowRight size={11} />
              </span>
            </div>
          </Link>

          {/* KPI 4: Organization Owner Profile */}
          <Link
            to="/profile"
            className="px-4 py-3 hover:bg-[var(--color-surface-2)]/50 transition-colors flex flex-col justify-between group"
          >
            <div className="flex items-center justify-between gap-2 mb-1.5">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider group-hover:text-[var(--color-text-primary)] transition-colors">
                Owner Profile
              </span>
              <div className="w-6 h-6 rounded bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] flex items-center justify-center shrink-0">
                <ShieldCheck size={13} />
              </div>
            </div>
            <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight leading-none truncate" title={ownerName}>
              {ownerName}
            </p>
            <div className="mt-2.5 flex items-center justify-between gap-1.5 text-[11px]">
              <span className="inline-flex items-center gap-1 px-1.5 py-0.5 rounded bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] font-medium">
                <span className="w-1.5 h-1.5 rounded-full bg-[var(--color-primary)]"></span>
                <span>Verified</span>
              </span>
              <span className="inline-flex items-center gap-1 text-[11px] text-[var(--color-text-muted)] font-medium group-hover:text-[var(--color-primary)] group-hover:underline">
                <span>View Profile</span>
                <ArrowRight size={11} />
              </span>
            </div>
          </Link>
        </section>

        {/* ── 3. Organization Overview Section ── */}
        <section className="bg-[var(--color-surface)] border-b border-[var(--color-border)] overflow-hidden">
          <div className="px-4 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/50 flex items-center justify-between">
            <div>
              <h2 className="text-sm font-semibold text-[var(--color-text-primary)] tracking-tight">Organization Overview</h2>
              <p className="text-xs text-[var(--color-text-muted)] mt-0.5">Core organization identity, tenant parameters and billing currency</p>
            </div>
            <span className="text-[11px] font-semibold text-[var(--color-text-secondary)] bg-[var(--color-surface)] px-2 py-0.5 rounded border border-[var(--color-border)] uppercase tracking-wider">
              Organization
            </span>
          </div>

          <div className="px-4 py-3 grid grid-cols-2 sm:grid-cols-3 xl:grid-cols-6 gap-4">
            <div className="space-y-0.5 min-w-0">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Organization Name</span>
              <p className="text-xs font-semibold text-[var(--color-text-primary)] truncate" title={orgName}>{orgName}</p>
            </div>
            <div className="space-y-0.5 min-w-0">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Organization Code</span>
              <p className="text-xs font-mono font-semibold text-[var(--color-text-primary)] truncate">{orgCode || 'ORG'}</p>
            </div>
            <div className="space-y-0.5 min-w-0">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Base Currency</span>
              <p className="text-xs font-mono font-semibold text-[var(--color-text-primary)]">{orgCurrency}</p>
            </div>
            <div className="space-y-0.5 min-w-0">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Organization Status</span>
              <div>
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-medium bg-emerald-500/10 text-emerald-700 dark:text-emerald-400">
                  <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                  <span className="capitalize">{orgStatus.toLowerCase()}</span>
                </span>
              </div>
            </div>
            <div className="space-y-0.5 min-w-0">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Primary Company</span>
              <p className="text-xs font-semibold text-[var(--color-text-primary)] truncate" title={activeCompanyName}>{activeCompanyName}</p>
            </div>
            <div className="space-y-0.5 min-w-0">
              <span className="text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider block">Registered Workspaces</span>
              <p className="text-xs font-semibold text-[var(--color-text-primary)] tabular-nums">{effectiveCompanies.length} {effectiveCompanies.length === 1 ? 'Workspace' : 'Workspaces'}</p>
            </div>
          </div>
        </section>

        {/* ── 4. Business Modules ── */}
        <section className="bg-[var(--color-surface)] border-b border-[var(--color-border)]">
          <div className="px-4 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/50 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold text-[var(--color-text-primary)] tracking-tight">
                Business Modules
              </h2>
              <p className="text-xs text-[var(--color-text-muted)] mt-0.5">
                Manage and access business applications provisioned for your organization.
              </p>
            </div>
            <span className="self-start sm:self-auto text-[11px] font-semibold text-[var(--color-text-secondary)] bg-[var(--color-surface)] px-2.5 py-1 rounded border border-[var(--color-border)] tabular-nums">
              {entitledCount} of {availableModuleLaunchers.length} Active
            </span>
          </div>

          <div className={`grid ${moduleGridColsClass} gap-px bg-[var(--color-border)]`}>
            {availableModuleLaunchers.map((mod) => {
              const Icon = mod.icon;
              return (
                <div
                  key={mod.id}
                  className={`bg-[var(--color-surface)] p-4 flex flex-col justify-between transition-colors ${mod.isEntitled
                    ? 'hover:bg-[var(--color-surface-2)]/30'
                    : 'opacity-80 hover:opacity-100 bg-[var(--color-surface-2)]/30'
                    }`}
                >
                  <div className="flex-1 flex flex-col">
                    {/* Top Row: Icon + Status badge */}
                    <div className="flex items-center justify-between mb-3">
                      <div className={`w-9 h-9 rounded-lg ${mod.bgColor} ${mod.color} flex items-center justify-center shrink-0`}>
                        <Icon size={18} />
                      </div>

                      {mod.isEntitled ? (
                        <span className="inline-flex items-center gap-1 text-[11px] font-semibold px-2 py-0.5 rounded bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 shrink-0">
                          <CheckCircle2 size={11} />
                          <span>Active</span>
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1 text-[11px] font-medium text-[var(--color-text-muted)] bg-[var(--color-surface-2)] px-2 py-0.5 rounded border border-[var(--color-border)] shrink-0">
                          <Lock size={11} />
                          <span>Not Provisioned</span>
                        </span>
                      )}
                    </div>

                    {/* Title & Description */}
                    <div className="flex-1 flex flex-col justify-start">
                      <h3 className="text-sm font-semibold text-[var(--color-text-primary)] tracking-tight leading-snug">
                        {mod.name}
                      </h3>
                      <p className="text-xs text-[var(--color-text-muted)] leading-relaxed mt-1 line-clamp-2" title={mod.description}>
                        {mod.description}
                      </p>
                    </div>
                  </div>

                  {/* Bottom Action Button */}
                  <div className="pt-3 mt-3 border-t border-[var(--color-border)] shrink-0">
                    {mod.isEntitled ? (
                      <Link
                        to={mod.path}
                        className="w-full h-8 inline-flex items-center justify-center gap-1.5 rounded-md text-xs font-semibold transition-colors bg-[var(--color-primary)] hover:opacity-90 text-white"
                      >
                        <span>Open {mod.shortName || mod.name}</span>
                        <ArrowRight size={13} />
                      </Link>
                    ) : (
                      <Link
                        to="/subscription"
                        className="w-full h-8 inline-flex items-center justify-center gap-1.5 rounded-md text-xs font-medium bg-[var(--color-surface)] text-[var(--color-text-secondary)] hover:bg-[var(--color-surface-2)] border border-[var(--color-border)] transition-colors"
                      >
                        <Lock size={12} />
                        <span>Upgrade to Enable</span>
                      </Link>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </section>

        {/* ── 5. Company Management Section ("Your Companies") ── */}
        <section className="bg-[var(--color-surface)] border-b border-[var(--color-border)] overflow-hidden">
          <div className="px-4 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/50 flex flex-col sm:flex-row sm:items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold text-[var(--color-text-primary)] tracking-tight">
                Your Companies
              </h2>
              <p className="text-xs text-[var(--color-text-muted)] mt-0.5">
                Overview of all registered companies and workspaces under {orgName}.
              </p>
            </div>

            <div className="flex items-center gap-2 shrink-0">
              <Link
                to="/owner/companies"
                className="inline-flex items-center gap-1 h-8 px-3 rounded-md border border-[var(--color-border)] bg-[var(--color-surface)] hover:bg-[var(--color-surface-2)] text-xs font-medium text-[var(--color-text-primary)] transition-colors"
              >
                <span>Company Directory</span>
                <ChevronRight size={13} />
              </Link>
            </div>
          </div>

          {/* Mobile Card List (below md: 768px) */}
          <div className="md:hidden divide-y divide-[var(--color-border)]">
            {effectiveCompanies.length === 0 ? (
              <div className="py-8 text-center text-xs text-[var(--color-text-muted)]">
                No companies found. Create a company to get started.
              </div>
            ) : (
              effectiveCompanies.map((comp) => {
                const isCurrent =
                  comp.id === activeCompanyId || comp.code === activeCompanyCode;
                return (
                  <div key={comp.id || comp.code} className="p-4 space-y-2.5">
                    <div className="flex items-start justify-between gap-2.5">
                      <div className="flex items-center gap-2.5 min-w-0">
                        <div className="w-8 h-8 rounded bg-[var(--color-surface-2)] flex items-center justify-center text-[var(--color-text-secondary)] border border-[var(--color-border)] shrink-0">
                          <Building2 size={15} />
                        </div>
                        <div className="min-w-0">
                          <Link
                            to={`/company/${comp.id}/dashboard`}
                            onClick={() => handleSelectCompany(comp)}
                            className="font-semibold text-sm text-[var(--color-text-primary)] hover:text-[var(--color-primary)] transition-colors truncate block"
                          >
                            {comp.name || comp.legalName}
                          </Link>
                          {comp.legalName && comp.legalName !== comp.name && (
                            <div className="text-[11px] text-[var(--color-text-muted)] truncate">{comp.legalName}</div>
                          )}
                        </div>
                      </div>

                      <div className="flex flex-col items-end gap-1 shrink-0">
                        <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-medium bg-emerald-500/10 text-emerald-700 dark:text-emerald-400">
                          <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                          <span>Active</span>
                        </span>
                        {isCurrent && (
                          <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-700 dark:text-emerald-400 bg-emerald-500/10 px-1.5 py-0.5 rounded">
                            <Check size={10} />
                            <span>Current</span>
                          </span>
                        )}
                      </div>
                    </div>

                    <div className="flex items-center gap-4 text-xs text-[var(--color-text-secondary)] bg-[var(--color-surface-2)]/50 px-3 py-2 border border-[var(--color-border)]">
                      <div className="flex items-center gap-1.5">
                        <span className="text-[11px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">Code:</span>
                        <span className="font-mono font-semibold text-[var(--color-text-primary)] text-[11px]">
                          {comp.code || '—'}
                        </span>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <span className="text-[11px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">Currency:</span>
                        <span className="font-mono font-medium text-[var(--color-text-primary)]">
                          {comp.currency || orgCurrency}
                        </span>
                      </div>
                    </div>

                    <div className="flex items-center gap-2 pt-0.5">
                      <Link
                        to={`/company/${comp.id}/dashboard`}
                        onClick={() => handleSelectCompany(comp)}
                        className="flex-1 h-8 inline-flex items-center justify-center gap-1.5 rounded-md bg-[var(--color-primary)] hover:opacity-90 text-white text-xs font-semibold transition-colors"
                      >
                        <span>Open Workspace</span>
                        <ArrowRight size={12} />
                      </Link>
                      <Link
                        to={`/company/${comp.id}/settings`}
                        className="h-8 px-3 inline-flex items-center justify-center gap-1 rounded-md border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] text-xs font-medium hover:bg-[var(--color-surface-2)] transition-colors"
                      >
                        <span>Manage</span>
                      </Link>
                    </div>
                  </div>
                );
              })
            )}
          </div>

          {/* Desktop Table View (md and up: 768px+) */}
          <div className="hidden md:block erp-table-container overflow-x-auto">
            <table className="w-full text-left text-xs min-w-full">
              <thead className="bg-[var(--color-surface-2)] border-b border-[var(--color-border)] text-[var(--color-text-muted)] font-semibold uppercase tracking-wider text-[11px]">
                <tr>
                  <th className="py-2 px-4">Company</th>
                  <th className="py-2 px-4">Code</th>
                  <th className="py-2 px-4">Currency</th>
                  <th className="py-2 px-4">Status</th>
                  <th className="py-2 px-4">Workspace Context</th>
                  <th className="py-2 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--color-border)]">
                {effectiveCompanies.length === 0 ? (
                  <tr>
                    <td colSpan={6} className="py-8 text-center text-[var(--color-text-muted)]">
                      No companies found. Create a company to get started.
                    </td>
                  </tr>
                ) : (
                  effectiveCompanies.map((comp) => {
                    const isCurrent =
                      comp.id === activeCompanyId || comp.code === activeCompanyCode;
                    return (
                      <tr key={comp.id || comp.code} className="hover:bg-[var(--color-surface-2)]/60 transition-colors">
                        <td className="py-2.5 px-4 font-semibold text-[var(--color-text-primary)]">
                          <div className="flex items-center gap-2.5">
                            <div className="w-7 h-7 rounded bg-[var(--color-surface-2)] flex items-center justify-center text-[var(--color-text-secondary)] border border-[var(--color-border)] shrink-0">
                              <Building2 size={14} />
                            </div>
                            <div>
                              <Link
                                to={`/company/${comp.id}/dashboard`}
                                onClick={() => handleSelectCompany(comp)}
                                className="font-semibold text-[var(--color-text-primary)] hover:text-[var(--color-primary)] transition-colors"
                              >
                                {comp.name || comp.legalName}
                              </Link>
                              {comp.legalName && comp.legalName !== comp.name && (
                                <div className="text-[11px] text-[var(--color-text-muted)] font-normal">{comp.legalName}</div>
                              )}
                            </div>
                          </div>
                        </td>

                        <td className="py-2.5 px-4">
                          <Link
                            to={`/company/${comp.id}/dashboard`}
                            onClick={() => handleSelectCompany(comp)}
                            className="font-mono text-[var(--color-text-primary)] font-semibold uppercase text-[11px] bg-[var(--color-surface-2)] hover:bg-[var(--color-border)]/40 border border-[var(--color-border)] px-2 py-0.5 rounded transition-colors inline-block"
                          >
                            {comp.code || '—'}
                          </Link>
                        </td>

                        <td className="py-2.5 px-4 font-mono text-[var(--color-text-secondary)] font-medium">
                          {comp.currency || orgCurrency}
                        </td>

                        <td className="py-2.5 px-4">
                          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-medium bg-emerald-500/10 text-emerald-700 dark:text-emerald-400">
                            <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                            <span>Active</span>
                          </span>
                        </td>

                        <td className="py-2.5 px-4 font-medium">
                          {isCurrent ? (
                            <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-700 dark:text-emerald-400 bg-emerald-500/10 px-2 py-0.5 rounded">
                              <Check size={11} />
                              <span>Current Active</span>
                            </span>
                          ) : (
                            <span className="text-[var(--color-text-muted)] text-[11px]">Secondary</span>
                          )}
                        </td>

                        <td className="py-2.5 px-4 text-right">
                          <div className="inline-flex items-center gap-1.5 justify-end">
                            <Link
                              to={`/company/${comp.id}/dashboard`}
                              onClick={() => handleSelectCompany(comp)}
                              className="inline-flex items-center gap-1 h-7 px-2.5 rounded-md bg-[var(--color-primary)] hover:opacity-90 text-white text-[11px] font-semibold transition-colors"
                            >
                              <span>Open Workspace</span>
                              <ArrowRight size={11} />
                            </Link>
                            <Link
                              to={`/company/${comp.id}/settings`}
                              className="inline-flex items-center gap-1 h-7 px-2.5 rounded-md border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] text-[11px] font-medium hover:bg-[var(--color-surface-2)] transition-colors"
                            >
                              <span>Manage</span>
                            </Link>
                          </div>
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
        </section>

        {/* ── 6. Subscription Section ── */}
        <section className="bg-[var(--color-surface)] border-b border-[var(--color-border)] px-4 py-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="flex items-start sm:items-center gap-3">
            <div className="w-9 h-9 rounded-lg bg-sky-500/10 text-sky-600 dark:text-sky-400 flex items-center justify-center shrink-0">
              <CreditCard size={18} />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-semibold text-[var(--color-text-primary)]">
                  {planDisplay}
                </h3>
                <span className={`inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-medium ${isTrial ? 'bg-amber-500/10 text-amber-700 dark:text-amber-400' : 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-400'}`}>
                  <span className={`w-1.5 h-1.5 rounded-full ${isTrial ? 'bg-amber-500' : 'bg-emerald-500'}`}></span>
                  <span>{isTrial ? 'Trial Active' : 'Subscribed'}</span>
                </span>
              </div>
              <p className="text-xs text-[var(--color-text-muted)] mt-0.5">
                {daysRemaining !== null
                  ? `${daysRemaining} days remaining in trial period. Access all enterprise modules with complete administrative control.`
                  : 'Active subscription tier with full organization privileges and workspace management.'}
              </p>
            </div>
          </div>

          <div className="shrink-0">
            <Link
              to="/subscription"
              className="inline-flex items-center gap-1.5 h-8 px-3.5 rounded-md bg-[var(--color-primary)] hover:opacity-90 text-white text-xs font-semibold transition-colors"
            >
              <span>Manage Plan</span>
              <ArrowRight size={13} />
            </Link>
          </div>
        </section>

      </div>
    </div>
  );
}

/**
 * Main OwnerDashboard export with layout context detection & auth guard.
 */
export default function OwnerDashboard() {
  const isInsideLayout = useIsOwnerLayout();
  const authContext = useAppSelector(selectAuthContext);
  const { isOwner: rbacIsOwner, isSuperAdmin } = useRBAC();

  const rawRole = (authContext?.user?.role || authContext?.role || '').toLowerCase();
  const memberType = (authContext?.membership?.memberType || authContext?.user?.membership?.memberType || '').toUpperCase();
  const allRoles = [
    ...(Array.isArray(authContext?.user?.roles) ? authContext.user.roles : []),
    ...(Array.isArray(authContext?.roles) ? authContext.roles : [])
  ].map(r => (typeof r === 'string' ? r : r?.name || '').toUpperCase());

  const isOwner =
    rbacIsOwner ||
    isSuperAdmin ||
    memberType === 'OWNER' ||
    memberType === 'ADMIN' ||
    rawRole.includes('owner') ||
    rawRole.includes('admin') ||
    allRoles.some(r => r.includes('OWNER') || r.includes('ADMIN'));

  if (!isOwner) {
    return <Navigate to="/403" replace />;
  }

  if (isInsideLayout) {
    return <OwnerDashboardContent />;
  }

  return (
    <OwnerLayout>
      <OwnerDashboardContent />
    </OwnerLayout>
  );
}
