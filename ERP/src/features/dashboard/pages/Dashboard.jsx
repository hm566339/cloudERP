import React, { useState, useEffect } from 'react'
import { useParams, Link, useOutletContext } from 'react-router-dom'
import {
  TrendingUp,
  TrendingDown,
  AlertTriangle,
  Boxes,
  Users,
  IndianRupee,
  Briefcase,
  Layers,
  Activity,
  ArrowUpRight,
  ShieldCheck,
  Building2,
  FileText,
  UserCheck,
  PlusCircle,
  Package,
  ShoppingCart,
  MoreHorizontal,
  ArrowRight,
  Clock,
  CheckCircle2,
  Box,
  Factory,
  Banknote,
  Lock
} from 'lucide-react'

import { useAppSelector } from '../../../app/hooks'
import { useRBAC } from '../../../utils/rbac'
import {
  useGetDashboardMetricsQuery,
} from '../../../api/sso'

// Import Dashboards
import FinanceDashboard from "../../finance/pages/FinanceDashboard";
import HRDashboard from '../../hr/pages/HRDashboard'
import InventoryDashboard from '../../inventory/pages/InventoryDashboard'
import SalesDashboard from '../../sales/pages/SalesDashboard'
import PurchaseDashboard from '../../purchase/pages/PurchaseDashboard'
import ManufacturingDashboard from '../../manufacturing/pages/ManufacturingDashboard'
import { useRoutePath } from "../../../hooks/useRoutePath";
import { dashboardFinanceApi } from '../../../api/account/dashboard/finance';
import { useGetInventoryDashboardQuery } from '../../../api/inventory';
import { formatCurrency } from '../../../utils/formatters';

export default function Dashboard() {
  const { buildPath } = useRoutePath();

  const companyId = useParams().companyId || JSON.parse(localStorage.getItem("selected_company"))?.id || JSON.parse(localStorage.getItem("auth_user"))?.companyCode;
  const { accessibleModuleKeys = [] } = useOutletContext() || {}
  const currentUser = useAppSelector((state) => state.auth?.user ?? null)
  const selectedCompany = useAppSelector((state) => state.company.selectedCompany)

  const isSSOAdmin = currentUser?.role === 'super_admin' || currentUser?.role === 'company_admin'

  const { data: coData } = useGetDashboardMetricsQuery(
    companyId,
    { skip: !companyId || companyId === '000000' || !isSSOAdmin }
  )

  const isSuperAdmin = currentUser?.role === 'super_admin' || (typeof currentUser?.role === 'string' && currentUser.role.toLowerCase().includes('super'))

  const { canViewModule, isAdmin, isAccountant, isAuditor } = useRBAC()

  // --- New Finance Data ---
  const [financeData, setFinanceData] = useState(null)
  const [financeLoading, setFinanceLoading] = useState(false)
  useEffect(() => {
    if (isAdmin && companyId && companyId !== '000000') {
      const fetchFinance = async () => {
        setFinanceLoading(true)
        try {
          const res = await dashboardFinanceApi.getFinanceDashboard()
          if (res.success) {
            setFinanceData(res.data)
          }
        } catch (err) {
          console.error("Failed to fetch finance dashboard", err)
        } finally {
          setFinanceLoading(false)
        }
      }
      fetchFinance()
    }
  }, [isAdmin, companyId])

  // --- New Inventory Data ---
  const { data: inventoryData, isLoading: inventoryLoading } = useGetInventoryDashboardQuery(
    { companyId, role: typeof currentUser?.role === 'string' ? currentUser.role.toUpperCase() : 'EMPLOYEE' },
    { skip: !isAdmin || !companyId || companyId === '000000' }
  )
  
  const invMetrics = inventoryData?.metrics || []
  const totalItemsVal = invMetrics.find(m => m.label.toLowerCase().includes('total'))?.value || 0
  const lowStockVal = invMetrics.find(m => m.label.toLowerCase().includes('low'))?.value || 0
  const outOfStockVal = invMetrics.find(m => m.label.toLowerCase().includes('out'))?.value || 0

  const allModules = [
    { id: 'finance', name: 'Finance & Accounts', icon: Banknote, color: 'text-emerald-600 dark:text-emerald-400', bg: 'bg-emerald-50 dark:bg-emerald-950/40', path: buildPath('accounts/dashboard') },
    { id: 'hr', name: 'HR & Employees', icon: Building2, color: 'text-sky-600 dark:text-sky-400', bg: 'bg-sky-50 dark:bg-sky-950/40', path: buildPath('hr') },
    { id: 'inventory', name: 'Inventory Management', icon: Box, color: 'text-amber-600 dark:text-amber-400', bg: 'bg-amber-50 dark:bg-amber-950/40', path: buildPath('inventory') },
    { id: 'sales', name: 'Sales & CRM', icon: ShoppingCart, color: 'text-[var(--color-primary)]', bg: 'bg-[var(--color-primary-light)]', path: buildPath('sales-crm') },
    { id: 'crm', name: 'Sales & CRM', icon: ShoppingCart, color: 'text-[var(--color-primary)]', bg: 'bg-[var(--color-primary-light)]', path: buildPath('sales-crm') },
    { id: 'purchase', name: 'Purchase Management', icon: Briefcase, color: 'text-rose-600 dark:text-rose-400', bg: 'bg-rose-50 dark:bg-rose-950/40', path: buildPath('purchases') },
    { id: 'manufacturing', name: 'Manufacturing', icon: Factory, color: 'text-orange-600 dark:text-orange-400', bg: 'bg-orange-50 dark:bg-orange-950/40', path: buildPath('manufacturing') },
  ]

  // Filter out duplicates (e.g. sales and crm map to same path)
  const allowedModules = allModules.filter(m => canViewModule(m.id)).filter((v, i, a) => a.findIndex(t => (t.path === v.path)) === i)

  const [activeModule, setActiveModule] = useState(null)

  useEffect(() => {
    if (allowedModules.length > 0 && !activeModule) {
      setActiveModule(allowedModules[0].id)
    }
  }, [allowedModules, activeModule])

  return (
    <div className="w-full min-h-full flex flex-col bg-[var(--color-surface)] space-y-0 animate-fade-in">
      {/* ── Page Header ── */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2.5 px-3 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface)]">
        <div>
          <h1 className="text-base sm:text-lg font-semibold text-[var(--color-text-primary)] tracking-tight flex items-center gap-2">
            <Building2 size={18} className="text-[var(--color-primary)] shrink-0" />
            <span>{!isAdmin ? `Welcome back, ${currentUser?.fullName || currentUser?.name || currentUser?.username || 'User'}` : (selectedCompany?.name || 'Company Dashboard')}</span>
          </h1>
          <p className="text-xs text-[var(--color-text-secondary)] mt-0.5">
            {!isAdmin ? 'Access your assigned modules and daily tasks.' : 'Performance analytics & operations summary'}
          </p>
        </div>
        <div className="flex items-center gap-2 self-start sm:self-auto shrink-0">
          {isSuperAdmin && (
            <Link
              to={buildPath('/super-admin/dashboard')}
              className="h-8 px-3 text-xs font-semibold text-[var(--color-text-primary)] bg-[var(--color-surface)] border border-[var(--color-border)] rounded-md hover:bg-[var(--color-surface-2)] transition-colors flex items-center gap-1.5"
            >
              <ShieldCheck size={14} className="text-[var(--color-text-secondary)]" />
              <span>Global Admin</span>
            </Link>
          )}
          {isAdmin && (
            <Link
              to={buildPath('accounts/dashboard')}
              className="h-8 px-3 text-xs font-semibold text-[var(--color-text-primary)] bg-[var(--color-surface)] border border-[var(--color-border)] rounded-md hover:bg-[var(--color-surface-2)] transition-colors flex items-center gap-1.5"
            >
              <IndianRupee size={14} className="text-[var(--color-text-secondary)]" />
              <span>Finance Center</span>
            </Link>
          )}
        </div>
      </div>

      {!isAdmin ? (
        <div className="space-y-0">
          {allowedModules.length > 1 && (
            <div className="border-b border-[var(--color-border)] bg-[var(--color-surface)]">
              <nav className="flex gap-5 px-4 pt-2 -mb-px overflow-x-auto no-scrollbar">
                {allowedModules.map((mod) => (
                  <button
                    key={mod.id}
                    type="button"
                    onClick={() => setActiveModule(mod.id)}
                    className={`pb-2.5 text-xs font-semibold uppercase tracking-wider border-b-2 transition-colors whitespace-nowrap shrink-0 ${activeModule === mod.id
                      ? 'border-[var(--color-primary)] text-[var(--color-primary)]'
                      : 'border-transparent text-[var(--color-text-muted)] hover:text-[var(--color-text-primary)]'
                      }`}
                  >
                    {mod.name}
                  </button>
                ))}
              </nav>
            </div>
          )}

          <div>
            {activeModule === 'finance' && <FinanceDashboard embedded />}
            {activeModule === 'hr' && <HRDashboard />}
            {activeModule === 'inventory' && <InventoryDashboard />}
            {(activeModule === 'sales' || activeModule === 'crm') && <SalesDashboard />}
            {activeModule === 'purchase' && <PurchaseDashboard />}
            {activeModule === 'manufacturing' && <ManufacturingDashboard />}
          </div>

          {allowedModules.length === 0 && (
            <div className="bg-white dark:bg-[#161922] rounded-none border border-dashed border-zinc-300 dark:border-[#2A2F3D] p-12 text-center flex flex-col items-center justify-center">
              <ShieldCheck size={48} className="text-zinc-300 dark:text-[#6B7184] mb-4" />
              <h3 className="text-base font-bold text-zinc-800 dark:text-[#E6E8EE]">No Modules Assigned</h3>
              <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] mt-2 max-w-sm">You currently do not have access to any modules. Please contact your company administrator to assign permissions to your account.</p>
            </div>
          )}
        </div>
      ) : (
        <div className="space-y-0 flex-1 flex flex-col">
          {/* ── 4 Stat Cards ── */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-0 divide-y sm:divide-y-0 sm:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)] bg-[var(--color-surface)]">
            {/* Total Users */}
            <div className="p-3.5 flex flex-col justify-between">
              <div className="flex items-center justify-between gap-2 mb-2">
                <span className="text-[11px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">Total Users</span>
                <div className="w-7 h-7 rounded-md bg-[var(--color-primary-light)] flex items-center justify-center text-[var(--color-primary)] shrink-0">
                  <Users size={15} />
                </div>
              </div>
              <p className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight">{coData?.users?.total ?? 0}</p>
              <div className="mt-1.5 flex items-center gap-1 text-[11px] font-medium text-emerald-600 dark:text-emerald-400">
                <CheckCircle2 size={12} />
                <span>{coData?.users?.active ?? 0} Active accounts</span>
              </div>
            </div>

            {/* Active Sessions */}
            <div className="p-3.5 flex flex-col justify-between">
              <div className="flex items-center justify-between gap-2 mb-2">
                <span className="text-[11px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">Active Sessions</span>
                <div className="w-7 h-7 rounded-md bg-emerald-50 dark:bg-emerald-950/40 flex items-center justify-center text-emerald-600 dark:text-emerald-400 shrink-0">
                  <Activity size={15} />
                </div>
              </div>
              <p className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight">{coData?.sessions?.active ?? 0}</p>
              <div className="mt-1.5 flex items-center gap-1 text-[11px] font-medium text-emerald-600 dark:text-emerald-400">
                <ArrowUpRight size={12} />
                <span>Live currently online</span>
              </div>
            </div>

            {/* Assigned Roles */}
            <div className="p-3.5 flex flex-col justify-between">
              <div className="flex items-center justify-between gap-2 mb-2">
                <span className="text-[11px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">Assigned Roles</span>
                <div className="w-7 h-7 rounded-md bg-[var(--color-primary-light)] flex items-center justify-center text-[var(--color-primary)] shrink-0">
                  <UserCheck size={15} />
                </div>
              </div>
              <p className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight">{coData?.roles?.total ?? 0}</p>
              <p className="mt-1.5 text-[11px] text-[var(--color-text-muted)]">
                Total configured roles
              </p>
            </div>

            {/* Active Modules */}
            <div className="p-3.5 flex flex-col justify-between">
              <div className="flex items-center justify-between gap-2 mb-2">
                <span className="text-[11px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">Active Modules</span>
                <div className="w-7 h-7 rounded-md bg-blue-50 dark:bg-blue-950/40 flex items-center justify-center text-blue-600 dark:text-blue-400 shrink-0">
                  <Layers size={15} />
                </div>
              </div>
              <p className="text-xl font-bold text-[var(--color-text-primary)] tracking-tight">{coData?.modules?.active ?? 0}</p>
              <p className="mt-1.5 text-[11px] text-[var(--color-text-muted)]">
                Out of {coData?.modules?.total ?? 0} provisioned
              </p>
            </div>
          </div>

          {/* ── Available Modules Section ── */}
          <div className="border-b border-[var(--color-border)] bg-[var(--color-surface)]">
            <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between gap-2">
              <div>
                <h3 className="text-sm font-semibold text-[var(--color-text-primary)] tracking-tight">Available Modules</h3>
                <p className="text-[11px] text-[var(--color-text-secondary)]">Select a module to access its dashboard and capabilities.</p>
              </div>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5">
              {Array.from(new Set([
                'dashboard',
                ...allModules.map(m => m.id).filter(id => id !== 'crm'),
                ...accessibleModuleKeys.map(k => {
                  const lower = String(k || '').toLowerCase();
                  if (lower === 'account' || lower === 'accounting') return 'finance';
                  if (lower === 'sales-crm' || lower === 'sales_crm' || lower === 'crm') return 'sales';
                  return lower;
                })
              ])).map((modKey) => {
                const knownMod = allModules.find(m => m.id === modKey);
                const fallbackLabels = {
                  dashboard: 'Company Dashboard',
                  sso: 'SSO & Admin',
                  workflow: 'Workflows',
                  communication: 'Communication',
                };
                const config = knownMod || {
                  name: fallbackLabels[modKey] || (modKey?.charAt(0)?.toUpperCase() + modKey?.slice(1) || ''),
                  icon: Layers,
                  color: 'text-[var(--color-text-secondary)]',
                  bg: 'bg-[var(--color-surface-2)]',
                  path: modKey === 'dashboard' ? buildPath('company-dashboard') : (modKey === 'sso' ? buildPath('admin') : (modKey === 'workflow' ? buildPath('workflows') : (modKey === 'communication' ? buildPath('communication') : buildPath('dashboard'))))
                };
                const Icon = config.icon;
                const isCurrentPage = modKey === 'dashboard';
                const isActive = isCurrentPage || accessibleModuleKeys.includes(modKey) ||
                  (modKey === 'finance' && (accessibleModuleKeys.includes('account') || accessibleModuleKeys.includes('accounting'))) ||
                  (modKey === 'sales' && (accessibleModuleKeys.includes('sales-crm') || accessibleModuleKeys.includes('crm')));

                const cardInner = (
                  <div className="flex items-center justify-between gap-2.5 w-full min-w-0">
                    <div className="flex items-center gap-2.5 min-w-0">
                      <div className={`w-8 h-8 ${config.bg} rounded-md flex items-center justify-center shrink-0`}>
                        <Icon className={config.color} size={16} strokeWidth={1.75} />
                      </div>
                      <div className="min-w-0">
                        <div className={`text-xs font-semibold truncate ${isActive ? 'text-[var(--color-text-primary)]' : 'text-[var(--color-text-muted)]'}`}>
                          {config.name}
                        </div>
                        <div className={`text-[10px] font-medium flex items-center gap-1 mt-0.5 ${
                          isActive ? 'text-emerald-600 dark:text-emerald-400' : 'text-[var(--color-text-muted)]'
                        }`}>
                          {isActive ? <><CheckCircle2 size={10} /> Active</> : <><Lock size={10} /> Locked</>}
                        </div>
                      </div>
                    </div>
                    {isActive && <ArrowRight size={13} className="text-[var(--color-text-muted)] group-hover:text-[var(--color-primary)] shrink-0 transition-colors" />}
                  </div>
                );

                const cardCls = `group flex items-center p-3 border-r border-b border-[var(--color-border)] transition-colors ${
                  isCurrentPage
                    ? 'bg-[var(--color-primary-light)]/40'
                    : isActive
                    ? 'bg-[var(--color-surface)] hover:bg-[var(--color-surface-2)]/60 cursor-pointer'
                    : 'bg-[var(--color-surface-2)]/30 opacity-60 cursor-not-allowed'
                }`;

                if (isActive && config.path) {
                  return (
                    <Link key={modKey} to={config.path} className={cardCls}>
                      {cardInner}
                    </Link>
                  );
                }

                return (
                  <div key={modKey} className={cardCls}>
                    {cardInner}
                  </div>
                );
              })}
            </div>
          </div>

          {/* ── Business Metrics Overview ── */}
          <div className="border-b border-[var(--color-border)] bg-[var(--color-surface)]">
            <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60">
              <h3 className="text-sm font-semibold text-[var(--color-text-primary)] tracking-tight">Business Metrics Overview</h3>
              <p className="text-[11px] text-[var(--color-text-secondary)]">Financial performance and inventory health summary.</p>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)]">
              {/* Financial Snapshot */}
              <div className="bg-[var(--color-surface)] flex flex-col">
                <div className="flex items-center gap-2 px-3 py-2 border-b border-[var(--color-border)]">
                  <Banknote size={15} className="text-emerald-600 dark:text-emerald-400 shrink-0" />
                  <h4 className="text-xs font-semibold uppercase tracking-wider text-[var(--color-text-secondary)]">Financial Snapshot</h4>
                </div>

                <div className="grid grid-cols-2 divide-x divide-y divide-[var(--color-border)] flex-1">
                  <div className="p-3">
                    <p className="text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mb-0.5">Cash Balance</p>
                    <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
                      {financeLoading ? '...' : formatCurrency(financeData?.cashBalance)}
                    </p>
                  </div>

                  <div className="p-3">
                    <p className="text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mb-0.5">Runway</p>
                    <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
                      {financeLoading ? '...' : `${(financeData?.monthsOfCash || 0).toFixed(1)} Mo`}
                    </p>
                  </div>

                  <div className="p-3">
                    <p className="text-[11px] font-medium text-blue-600 dark:text-blue-400 uppercase tracking-wider mb-0.5">Receivables</p>
                    <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
                      {financeLoading ? '...' : formatCurrency(financeData?.totalReceivables)}
                    </p>
                    {financeData?.overdueReceivables > 0 && (
                      <p className="text-[10px] font-semibold text-rose-600 dark:text-rose-400 mt-1 flex items-center gap-1">
                        <AlertTriangle size={11} /> {formatCurrency(financeData.overdueReceivables)} overdue
                      </p>
                    )}
                  </div>

                  <div className="p-3">
                    <p className="text-[11px] font-medium text-amber-600 dark:text-amber-400 uppercase tracking-wider mb-0.5">Payables</p>
                    <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
                      {financeLoading ? '...' : formatCurrency(financeData?.totalPayables)}
                    </p>
                    {financeData?.overduePayables > 0 && (
                      <p className="text-[10px] font-semibold text-rose-600 dark:text-rose-400 mt-1 flex items-center gap-1">
                        <AlertTriangle size={11} /> {formatCurrency(financeData.overduePayables)} overdue
                      </p>
                    )}
                  </div>
                </div>
              </div>

              {/* Inventory Snapshot */}
              <div className="bg-[var(--color-surface)] flex flex-col">
                <div className="flex items-center gap-2 px-3 py-2 border-b border-[var(--color-border)]">
                  <Package size={15} className="text-amber-600 dark:text-amber-400 shrink-0" />
                  <h4 className="text-xs font-semibold uppercase tracking-wider text-[var(--color-text-secondary)]">Inventory Snapshot</h4>
                </div>

                <div className="grid grid-cols-2 divide-x divide-y divide-[var(--color-border)] flex-1">
                  <div className="col-span-2 flex items-center justify-between p-3">
                    <div>
                      <p className="text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mb-0.5">Total Items</p>
                      <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
                        {inventoryLoading ? '...' : totalItemsVal}
                      </p>
                    </div>
                    <Boxes size={18} className="text-[var(--color-text-muted)]" />
                  </div>

                  <div className="p-3">
                    <p className="text-[11px] font-medium text-amber-600 dark:text-amber-400 uppercase tracking-wider mb-0.5 flex items-center gap-1">
                      <AlertTriangle size={11} />
                      <span>Low Stock</span>
                    </p>
                    <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
                      {inventoryLoading ? '...' : lowStockVal}
                    </p>
                    <p className="text-[10px] text-[var(--color-text-muted)] mt-0.5">Needs restock</p>
                  </div>

                  <div className="p-3">
                    <p className="text-[11px] font-medium text-rose-600 dark:text-rose-400 uppercase tracking-wider mb-0.5 flex items-center gap-1">
                      <TrendingDown size={11} />
                      <span>Out of Stock</span>
                    </p>
                    <p className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
                      {inventoryLoading ? '...' : outOfStockVal}
                    </p>
                    <p className="text-[10px] text-[var(--color-text-muted)] mt-0.5">Zero quantity</p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* ── Lower Section: Roles & Assignments + Organization Profile ── */}
          <div className="flex-1 grid grid-cols-1 lg:grid-cols-2 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)] bg-[var(--color-surface)]">
            {/* Roles & Assignments */}
            <div className="flex flex-col overflow-hidden">
              <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <Briefcase size={15} className="text-[var(--color-primary)]" />
                  <h3 className="text-sm font-semibold text-[var(--color-text-primary)] tracking-tight">Roles & Assignments</h3>
                </div>
                <span className="px-2 py-0.5 text-[11px] font-semibold rounded bg-[var(--color-primary-light)] text-[var(--color-primary)] border border-[var(--color-primary)]/30">
                  {coData?.roles?.total ?? 0} Total Roles
                </span>
              </div>
              <div className="p-0 flex-1 flex flex-col">
                {coData?.roles?.items?.length > 0 ? (
                  <ul className="divide-y divide-[var(--color-border)] max-h-[240px] overflow-y-auto">
                    {coData.roles.items.map((role, idx) => (
                      <li key={idx} className="flex items-center justify-between px-3 py-2 hover:bg-[var(--color-surface-2)]/50 transition-colors">
                        <span className="text-xs font-semibold text-[var(--color-text-primary)] font-mono">{role.roleName}</span>
                        <span className="text-xs font-medium text-[var(--color-text-secondary)] bg-[var(--color-surface-2)] border border-[var(--color-border)] px-2 py-0.5 rounded">
                          {role.assignedUsers} Users
                        </span>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <div className="p-6 text-center text-xs text-[var(--color-text-muted)]">No roles configured yet.</div>
                )}
              </div>
            </div>

            {/* Organization Profile */}
            <div className="flex flex-col">
              <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center gap-2">
                <Building2 size={15} className="text-[var(--color-primary)]" />
                <h3 className="text-sm font-semibold text-[var(--color-text-primary)] tracking-tight">Organization Profile</h3>
              </div>
              <div className="p-3 space-y-2.5 flex-1">
                <p className="text-xs text-[var(--color-text-secondary)] leading-relaxed">
                  Centralized view of your enterprise workspace. Use the module portals above to access applications, configure roles, or manage users.
                </p>

                <div className="divide-y divide-[var(--color-border)] border-t border-[var(--color-border)]">
                  <div className="flex items-center justify-between py-2">
                    <span className="text-xs font-medium text-[var(--color-text-secondary)]">Primary Domain</span>
                    <span className="text-xs font-semibold text-[var(--color-text-primary)]">{selectedCompany?.domain || 'N/A'}</span>
                  </div>
                  <div className="flex items-center justify-between py-2">
                    <span className="text-xs font-medium text-[var(--color-text-secondary)]">Company Code</span>
                    <span className="text-xs font-bold font-mono text-[var(--color-primary)]">{selectedCompany?.code || 'N/A'}</span>
                  </div>
                  <div className="flex items-center justify-between py-2">
                    <span className="text-xs font-medium text-[var(--color-text-secondary)]">Global ID</span>
                    <span className="text-[11px] font-mono text-[var(--color-text-muted)] truncate max-w-[220px]" title={selectedCompany?.id}>
                      {selectedCompany?.id || 'N/A'}
                    </span>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}

