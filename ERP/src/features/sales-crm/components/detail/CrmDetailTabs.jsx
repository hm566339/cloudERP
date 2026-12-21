import React from 'react';

/**
 * Reusable detail tabs navigation for Sales & CRM entity detail views.
 * Mirrors the exact styling, grid rhythm, active state tokens, and sticky positioning
 * of CustomerDetails.jsx / VendorDetails.jsx in the Accounts module.
 *
 * Props:
 *   tabs        Array<{ id: string, label: string, icon: LucideIcon, count?: number }>
 *   activeTab   string
 *   onChange    (tabId: string) => void
 *   topOffset   string (default 'top-[192px]')
 *   className   string
 */
export default function CrmDetailTabs({
  tabs = [],
  activeTab,
  onChange,
  topOffset = 'top-[192px]',
  className = '',
}) {
  if (!tabs || tabs.length === 0) return null;

  return (
    <div
      className={`border-b border-[var(--color-border)] bg-[var(--color-surface)] px-2 ${className}`}
    >
      <div className="flex items-center gap-1 overflow-x-auto no-scrollbar">
        {tabs.map((tab) => {
          const Icon = tab.icon;
          const isActive = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => onChange(tab.id)}
              className={`inline-flex items-center gap-1.5 px-3 py-2.5 text-xs font-semibold whitespace-nowrap border-b-2 transition-colors outline-none shrink-0 cursor-pointer ${
                isActive
                  ? 'border-[var(--color-primary)] text-[var(--color-primary)]'
                  : 'border-transparent text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)]'
              }`}
            >
              {Icon && (
                <Icon
                  size={14}
                  strokeWidth={isActive ? 2.5 : 2}
                  className="shrink-0"
                />
              )}
              <span>{tab.label}</span>
              {tab.count != null && (
                <span
                  className={`text-[11px] px-1.5 py-0.5 rounded-full font-semibold ${
                    isActive
                      ? 'bg-[var(--color-primary)]/10 text-[var(--color-primary)]'
                      : 'bg-[var(--color-surface-2)] text-[var(--color-text-muted)]'
                  }`}
                >
                  {tab.count}
                </span>
              )}
            </button>
          );
        })}
      </div>
    </div>
  );
}
