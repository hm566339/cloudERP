import React, { useState, useRef, useEffect } from 'react';
import { ArrowLeft, ChevronDown } from 'lucide-react';
import StatusBadge from './StatusBadge';
import RequirePermission from './RequirePermission';

/**
 * Generic reusable EntityHeader for detail pages.
 *
 * Works for: Customer, Vendor, Product, Invoice, Sales Order,
 *            Purchase Order, Employee, Company — any entity detail page.
 *
 * Layout (sticky):
 *   [← Back]  Title  <StatusBadge>
 *              # CODE · Company · Updated date
 *                                        [Edit] [Delete] [More Actions ▾]
 *   ─────────────────────────────────────────────────────────────────────
 *   bottomSlot  (e.g. KPI card strip)
 *
 * Props:
 *   onBack       () => void            — back button handler
 *   title        string                — entity name
 *   badge        { label, isActive, isDeleted, isClosed, status }
 *                  — forwarded to <StatusBadge>; if omitted no badge shown
 *   metadata     Array<{ icon: LucideIcon, label: string }>
 *                  — small info chips below the title
 *   actions      Array<ActionItem>     — header action buttons
 *   bottomSlot   ReactNode            — rendered below the divider (KPI strip)
 *   sticky       boolean (default true)
 *   className    string
 *
 * ActionItem shape:
 *   { label, icon?, onClick?, variant?, type?, items?,
 *     permission?: { module, action, behavior? } }
 *
 *   type = 'button'   (default) — renders a plain button
 *   type = 'dropdown' — renders a dropdown; requires `items[]`
 *
 *   variant = 'primary' | 'secondary' (default) | 'danger'
 *
 *   permission — wraps with <RequirePermission> when provided
 */
export default function EntityHeader({
  onBack,
  title,
  badge,
  metadata = [],
  actions = [],
  bottomSlot,
  sticky = true,
  className = '',
}) {
  const stickyClass = sticky ? 'sticky top-0 z-40' : '';

  return (
    <div
      className={`bg-[var(--color-surface)] border-b border-[var(--color-border)] pt-3.5 pb-0 ${stickyClass} ${className}`}
    >
      <div className="max-w-[1440px] mx-auto px-4 lg:px-6">
        {/* Top row: identity + actions */}
        <div className="flex flex-col md:flex-row justify-between items-start md:items-center gap-3 mb-3.5">
          {/* Left: back + title + metadata */}
          <div className="flex items-center gap-3 min-w-0">
            {onBack && (
              <button
                type="button"
                onClick={onBack}
                className="w-8 h-8 flex items-center justify-center bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] hover:bg-[var(--color-bg)] hover:text-[var(--color-text-primary)] border border-[var(--color-border)] rounded-lg transition-colors shrink-0"
                title="Go Back"
                aria-label="Go back"
              >
                <ArrowLeft size={16} />
              </button>
            )}
            <div className="min-w-0">
              {/* Title + badge */}
              <div className="flex items-center gap-2.5 flex-wrap">
                {title && (
                  <h1 className="text-lg sm:text-xl font-bold text-[var(--color-text-primary)] tracking-tight truncate">
                    {title}
                  </h1>
                )}
                {badge && <StatusBadge {...badge} />}
              </div>
              {/* Metadata chips */}
              {metadata.length > 0 && (
                <div className="flex items-center flex-wrap gap-x-2.5 gap-y-1 mt-0.5 text-xs font-medium text-[var(--color-text-muted)]">
                  {metadata.map((item, i) => {
                    const Icon = item.icon;
                    return (
                      <React.Fragment key={i}>
                        {i > 0 && (
                          <span className="w-1 h-1 rounded-full bg-[var(--color-border)] shrink-0" />
                        )}
                        <span className="flex items-center gap-1 whitespace-nowrap">
                          {Icon && <Icon size={12} className="shrink-0" />}
                          {item.label}
                        </span>
                      </React.Fragment>
                    );
                  })}
                </div>
              )}
            </div>
          </div>

          {/* Right: action buttons */}
          {actions.length > 0 && (
            <div className="flex items-center gap-2.5 shrink-0 flex-wrap sm:flex-nowrap">
              {actions.map((action, i) =>
                action.type === 'dropdown' ? (
                  <DropdownAction key={i} action={action} />
                ) : (
                  <ButtonAction key={i} action={action} />
                )
              )}
            </div>
          )}
        </div>

        {/* Bottom slot (KPI strip, tabs, etc.) */}
        {bottomSlot && <div>{bottomSlot}</div>}
      </div>
    </div>
  );
}

/* ── Internal: standard button action ───────────────────────────────────── */
function ButtonAction({ action }) {
  const { label, icon: Icon, onClick, variant = 'secondary', permission, disabled } = action;

  const variantClass =
    variant === 'danger'
      ? 'bg-white dark:bg-[#1D212C] border-rose-200 dark:border-[#F0616D]/30 text-rose-600 dark:text-[#F0616D] hover:bg-rose-50 dark:hover:bg-[#F0616D]/15 hover:text-rose-700 focus:ring-rose-200'
      : variant === 'primary'
      ? 'bg-zinc-900 dark:bg-[#4C8DFF] border-zinc-900 dark:border-[#4C8DFF] text-white hover:bg-zinc-800 dark:hover:bg-[#6AA1FF] focus:ring-zinc-900'
      : 'bg-white dark:bg-[#1D212C] border-zinc-200 dark:border-[#2A2F3D] text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-50 dark:hover:bg-[#222736] hover:text-zinc-900 dark:hover:text-white focus:ring-zinc-200';

  const btn = (
    <button
      onClick={onClick}
      disabled={disabled}
      className={`inline-flex items-center gap-2 px-4 py-2 border rounded-xl text-sm font-bold shadow-sm transition-colors focus:ring-2 focus:outline-none disabled:opacity-50 disabled:pointer-events-none ${variantClass}`}
    >
      {Icon && <Icon size={15} />}
      {label}
    </button>
  );

  if (permission) {
    const permModule =
      typeof permission === 'string' && permission.includes(':')
        ? permission.split(':')[0]
        : permission.module || (typeof permission === 'string' ? permission : null);
    const permAction =
      typeof permission === 'string' && permission.includes(':')
        ? permission.split(':')[1]
        : permission.action || null;

    return (
      <RequirePermission
        module={permModule}
        action={permAction}
        permission={typeof permission === 'string' ? permission : undefined}
        behavior={permission.behavior ?? (variant === 'danger' ? 'hide' : 'disable')}
      >
        {btn}
      </RequirePermission>
    );
  }
  return btn;
}

/* ── Internal: dropdown action ──────────────────────────────────────────── */
function DropdownAction({ action }) {
  const { label, icon: Icon, items = [], variant = 'primary' } = action;
  const [open, setOpen] = useState(false);
  const ref = useRef(null);

  // Close on outside click
  useEffect(() => {
    function handler(e) {
      if (ref.current && !ref.current.contains(e.target)) setOpen(false);
    }
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, []);

  const variantClass =
    variant === 'primary'
      ? 'bg-zinc-900 dark:bg-[#4C8DFF] border-zinc-900 dark:border-[#4C8DFF] text-white hover:bg-zinc-800 dark:hover:bg-[#6AA1FF]'
      : 'bg-white dark:bg-[#1D212C] border-zinc-200 dark:border-[#2A2F3D] text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-50 dark:hover:bg-[#222736]';

  return (
    <div ref={ref} className="relative">
      <button
        onClick={() => setOpen((v) => !v)}
        className={`inline-flex items-center gap-2 px-4 py-2 border rounded-xl text-sm font-bold shadow-sm transition-colors focus:outline-none focus:ring-2 focus:ring-zinc-900 dark:focus:ring-[#4C8DFF] ${variantClass}`}
        aria-haspopup="true"
        aria-expanded={open}
      >
        {Icon && <Icon size={15} />}
        {label}
        <ChevronDown
          size={15}
          className={`transition-transform duration-200 ${open ? 'rotate-180' : ''}`}
        />
      </button>

      {open && (
        <div className="absolute right-0 top-full mt-1.5 w-52 bg-white dark:bg-[#1D212C] rounded-xl shadow-xl dark:shadow-2xl border border-zinc-200 dark:border-[#2A2F3D] z-50 overflow-hidden animate-fade-in">
          <div className="p-1.5 space-y-0.5">
            {items.map((item, i) => {
              if (item.type === 'divider') {
                return <div key={i} className="h-px bg-zinc-100 dark:bg-[#2A2F3D] my-1 mx-2" />;
              }
              const ItemIcon = item.icon;
              const content = (
                <button
                  key={i}
                  onClick={() => { item.onClick?.(); setOpen(false); }}
                  disabled={item.disabled}
                  className={`w-full text-left px-3 py-2 text-sm font-medium rounded-lg flex items-center gap-2.5 transition-colors disabled:opacity-40 disabled:pointer-events-none ${
                    item.variant === 'danger'
                      ? 'text-rose-600 dark:text-[#F0616D] hover:bg-rose-50 dark:hover:bg-[#F0616D]/15'
                      : 'text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-50 dark:hover:bg-[#222736] hover:text-zinc-900 dark:hover:text-white'
                  }`}
                >
                  {ItemIcon && <ItemIcon size={15} />}
                  {item.label}
                </button>
              );
              if (item.permission) {
                const itemMod =
                  typeof item.permission === 'string' && item.permission.includes(':')
                    ? item.permission.split(':')[0]
                    : item.permission.module || (typeof item.permission === 'string' ? item.permission : null);
                const itemAct =
                  typeof item.permission === 'string' && item.permission.includes(':')
                    ? item.permission.split(':')[1]
                    : item.permission.action || null;

                return (
                  <RequirePermission
                    key={i}
                    module={itemMod}
                    action={itemAct}
                    permission={typeof item.permission === 'string' ? item.permission : undefined}
                    behavior={item.permission.behavior ?? 'hide'}
                  >
                    {content}
                  </RequirePermission>
                );
              }
              return content;
            })}
          </div>
        </div>
      )}
    </div>
  );
}
