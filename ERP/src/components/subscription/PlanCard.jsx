import React from 'react';
import {
  Check,
  Clock,
  Building2,
  Users,
  Layers,
  Eye,
  Edit2,
  CheckCircle2,
  CreditCard,
  ArrowRight,
  Trash2,
} from 'lucide-react';
import { formatPlanLimit } from '../../utils/subscriptionPlanHelper';
import { isCurrentPlan } from '../../utils/subscriptionCheckoutHelper';
import {
  getPlanIcon,
  getPlanIconStyle,
  formatPlanPrice,
} from './planUiUtils';

export default function PlanCard({
  plan,
  effectiveActiveSub,
  canManageCatalog,
  canUpgradeSubscription,
  onToggleStatus,
  onOpenDetails,
  onOpenEdit,
  onCheckout,
  onDelete,
}) {
  const Icon = getPlanIcon(plan);
  const iconStyle = getPlanIconStyle(plan);
  const priceDisplay = formatPlanPrice(plan);
  const isFreeTrial = plan.isTrial || plan.code === '30_DAY_FREE_TRIAL';
  const isCurrent = isCurrentPlan(plan, effectiveActiveSub);

  const activeModulesList = (plan.modules || []).filter((m) => m.active !== false);

  return (
    <div
      className={`bg-[var(--color-surface)] rounded-none border-r border-b border-[var(--color-border)] p-4 flex flex-col justify-between transition-colors ${
        isCurrent ? 'bg-[var(--color-primary-light)]/15' : ''
      }`}
    >
      <div className="space-y-3">
        {/* Top: Icon, Name, Code, Badges, Price */}
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-start gap-2.5 min-w-0">
            <div className={`w-9 h-9 rounded-md flex items-center justify-center shrink-0 ${iconStyle}`}>
              <Icon size={18} />
            </div>
            <div className="min-w-0">
              <div className="flex items-center gap-1.5 flex-wrap">
                <h3 className="text-sm sm:text-base font-semibold text-[var(--color-text-primary)] tracking-tight truncate">
                  {plan.name}
                </h3>
                {isCurrent && (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-semibold bg-emerald-50 dark:bg-emerald-500/15 text-emerald-700 dark:text-emerald-400 border border-emerald-200 dark:border-emerald-500/30">
                    <Check size={10} className="text-emerald-600 dark:text-emerald-400 stroke-[3]" />
                    <span>Current Plan</span>
                  </span>
                )}
                {isFreeTrial && !isCurrent && (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-semibold bg-emerald-50 dark:bg-emerald-500/15 text-emerald-700 dark:text-emerald-400 border border-emerald-200 dark:border-emerald-500/30">
                    <span>Free Trial</span>
                  </span>
                )}
                <span
                  className={`inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-semibold ${
                    plan.active
                      ? 'bg-emerald-50 dark:bg-emerald-500/15 text-emerald-700 dark:text-emerald-400 border border-emerald-200 dark:border-emerald-500/30'
                      : 'bg-[var(--color-surface-2)] text-[var(--color-text-muted)] border border-[var(--color-border)]'
                  }`}
                >
                  <span className={`w-1.5 h-1.5 rounded-full ${plan.active ? 'bg-emerald-500' : 'bg-zinc-400 dark:bg-zinc-500'}`} />
                  <span>{plan.active ? 'Active' : 'Inactive'}</span>
                </span>
              </div>

              <div className="font-mono text-[11px] font-medium text-[var(--color-text-muted)] uppercase tracking-wider mt-0.5">
                {plan.code}
              </div>
            </div>
          </div>

          {/* Right: Price & Duration */}
          <div className="text-right shrink-0">
            <div className="text-lg sm:text-xl font-bold text-[var(--color-text-primary)] tracking-tight">
              {priceDisplay}
            </div>
            <div className="text-[11px] font-medium text-[var(--color-text-muted)] flex items-center justify-end gap-1 mt-0.5">
              <Clock size={11} />
              <span>{plan.durationDays || 30} Days</span>
            </div>
          </div>
        </div>

        {/* Description */}
        <p className="text-xs text-[var(--color-text-secondary)] leading-relaxed">
          {plan.description || 'Configured SaaS subscription plan with quota limits and modular access.'}
        </p>

        {/* ── PLAN RULES & LIMITS HIGHLIGHT BAR ── */}
        <div className="border-y border-[var(--color-border)] grid grid-cols-2 divide-x divide-[var(--color-border)] py-2 text-xs">
          {/* Max Companies Quota */}
          <div className="pr-3 space-y-0.5">
            <div className="flex items-center gap-1 text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider">
              <Building2 size={11} />
              <span>Companies Limit</span>
            </div>
            <div className="text-sm font-semibold text-[var(--color-text-primary)]">
              {formatPlanLimit(plan.maxCompanies, 'companies')}
            </div>
            <p className="text-[11px] text-[var(--color-text-muted)]">
              {plan.maxCompanies === null || plan.maxCompanies === undefined
                ? 'No limit configured'
                : 'Active organizations'}
            </p>
          </div>

          {/* Max Users / Company Quota */}
          <div className="pl-3 space-y-0.5">
            <div className="flex items-center gap-1 text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider">
              <Users size={11} />
              <span>Users / Company</span>
            </div>
            <div className="text-sm font-semibold text-[var(--color-text-primary)]">
              {formatPlanLimit(plan.maxUsersPerCompany, 'users')}
            </div>
            <p className="text-[11px] text-[var(--color-text-muted)]">
              {plan.maxUsersPerCompany === null || plan.maxUsersPerCompany === undefined
                ? 'No limit configured'
                : 'Per legal company'}
            </p>
          </div>
        </div>

        {/* ── Modules Entitlement Section ── */}
        <div className="space-y-1.5">
          <div className="flex items-center justify-between text-[11px] font-semibold text-[var(--color-text-muted)] uppercase tracking-wider">
            <span className="flex items-center gap-1.5">
              <Layers size={12} />
              <span>INCLUDED MODULES ({activeModulesList.length})</span>
            </span>
          </div>

          <div className="flex flex-wrap gap-1">
            {activeModulesList.length > 0 ? (
              activeModulesList.map((m, idx) => (
                <span
                  key={m.moduleId || m.id || idx}
                  className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-medium bg-[var(--color-surface-2)] border border-[var(--color-border)] text-[var(--color-text-primary)]"
                >
                  <Check size={10} className="text-[var(--color-primary)] stroke-[2.5]" />
                  <span>{m.moduleName || m.name || 'Module'}</span>
                </span>
              ))
            ) : (
              <span className="text-xs text-[var(--color-text-muted)] italic">No modules assigned</span>
            )}
          </div>
        </div>
      </div>

      {/* Actions Footer */}
      <div className="flex items-center justify-between border-t border-[var(--color-border)] pt-3 mt-4">
        {canManageCatalog ? (
          <button
            type="button"
            onClick={() => onToggleStatus(plan)}
            className={`text-xs font-semibold px-2.5 py-1 rounded-md border transition-colors cursor-pointer ${
              plan.active
                ? 'text-[var(--color-text-secondary)] border-[var(--color-border)] hover:bg-[var(--color-surface-2)] hover:text-[var(--color-text-primary)]'
                : 'text-emerald-700 dark:text-emerald-400 border-emerald-200 dark:border-emerald-500/30 bg-emerald-50 dark:bg-emerald-500/15 hover:bg-emerald-100 dark:hover:bg-emerald-500/25'
            }`}
          >
            {plan.active ? 'Deactivate' : 'Activate Plan'}
          </button>
        ) : (
          <div />
        )}

        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => onOpenDetails(plan)}
            className="inline-flex items-center gap-1 text-xs font-semibold text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)] border border-[var(--color-border)] hover:bg-[var(--color-surface-2)] px-2.5 py-1 rounded-md transition-colors cursor-pointer"
          >
            <Eye size={13} />
            <span>Details</span>
          </button>

          {canManageCatalog && (
            <button
              type="button"
              onClick={() => onOpenEdit(plan)}
              className="inline-flex items-center gap-1 text-xs font-semibold text-[var(--color-text-primary)] bg-[var(--color-surface-2)] hover:bg-[var(--color-surface-2)]/80 border border-[var(--color-border)] px-2.5 py-1 rounded-md transition-colors cursor-pointer"
            >
              <Edit2 size={13} />
              <span>Edit</span>
            </button>
          )}

          {canManageCatalog && onDelete && (
            <button
              type="button"
              onClick={() => onDelete(plan)}
              className="inline-flex items-center gap-1 text-xs font-semibold text-rose-600 dark:text-rose-400 hover:text-rose-700 dark:hover:text-rose-300 hover:bg-rose-50 dark:hover:bg-rose-500/15 border border-rose-200/80 dark:border-rose-500/30 px-2.5 py-1 rounded-md transition-colors cursor-pointer"
              title="Deactivate and remove plan from catalog"
            >
              <Trash2 size={13} />
              <span>Delete</span>
            </button>
          )}

          {/* Upgrade / Choose Plan Button for Owner / Subscriber */}
          {canUpgradeSubscription && !canManageCatalog && (
            isCurrent ? (
              <span className="inline-flex items-center gap-1 text-xs font-semibold text-emerald-700 dark:text-emerald-400 bg-emerald-50 dark:bg-emerald-500/15 border border-emerald-200/80 dark:border-emerald-500/30 px-2.5 py-1 rounded-md cursor-default">
                <CheckCircle2 size={13} className="text-emerald-600 dark:text-emerald-400" />
                <span>Current Plan</span>
              </span>
            ) : (
              <button
                type="button"
                onClick={() => onCheckout(plan)}
                className="inline-flex items-center gap-1 text-xs font-semibold text-white bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] px-3 py-1 rounded-md transition-colors cursor-pointer"
              >
                <CreditCard size={13} />
                <span>{plan.isTrial ? 'Choose Trial' : 'Upgrade Plan'}</span>
                <ArrowRight size={13} />
              </button>
            )
          )}
        </div>
      </div>
    </div>
  );
}
