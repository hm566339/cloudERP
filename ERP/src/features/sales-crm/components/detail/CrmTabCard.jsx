import React from 'react';

/**
 * Reusable card wrapper for detail tab content panels.
 * Mirrors the exact styling, border, background, and header structure
 * of TabCard in CustomerDetails.jsx / VendorDetails.jsx.
 *
 * Props:
 *   title        string
 *   count        number | string (optional badge)
 *   action       ReactNode (optional right-side header action)
 *   children     ReactNode
 *   className    string
 *   bodyClass    string
 *   noPadding    boolean
 */
export default function CrmTabCard({
  title,
  count,
  action,
  children,
  className = '',
  bodyClass = '',
  noPadding = false,
}) {
  return (
    <div
      className={`animate-fade-in bg-[var(--color-surface)] rounded-none border border-[var(--color-border)] overflow-hidden ${className}`}
    >
      {(title || count != null || action) && (
        <div className="px-3 sm:px-4 py-2.5 border-b border-[var(--color-border)] flex items-center justify-between bg-[var(--color-surface-2)]/40">
          <div className="flex items-center gap-2.5">
            {title && (
              <h3 className="text-sm font-semibold text-[var(--color-text-primary)]">
                {title}
              </h3>
            )}
            {count != null && (
              <span className="text-xs font-semibold bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] px-2 py-0.5 rounded border border-[var(--color-border)]">
                {count} {typeof count === 'number' ? 'Total' : ''}
              </span>
            )}
          </div>
          {action && <div className="shrink-0">{action}</div>}
        </div>
      )}
      <div className={noPadding ? '' : `p-3 sm:p-4 ${bodyClass}`}>{children}</div>
    </div>
  );
}
