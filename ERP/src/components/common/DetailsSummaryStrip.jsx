import React from 'react';
import { filterVisibleStats } from './detailsHelpers';

/**
 * Single horizontal row of 3-5 compact stats for Details pages.
 * Automatically hides stats with no displayable value.
 *
 * @param {Object} props
 * @param {Array<{ label: string, value: React.ReactNode, hint?: string, variant?: 'default'|'success'|'warning'|'danger'|'info', showEmpty?: boolean, hidden?: boolean }>} [props.items]
 * @param {string} [props.className]
 */
export default function DetailsSummaryStrip({ items = [], className = '' }) {
  const visible = filterVisibleStats(items);
  if (visible.length === 0) return null;

  const valueColor = (variant) => {
    switch (variant) {
      case 'success':
        return 'text-emerald-600 dark:text-emerald-400';
      case 'warning':
        return 'text-amber-600 dark:text-amber-400';
      case 'danger':
        return 'text-red-600 dark:text-red-400';
      case 'info':
        return 'text-sky-600 dark:text-sky-400';
      default:
        return 'text-[var(--color-text-primary)]';
    }
  };

  return (
    <div
      className={`bg-[var(--color-surface)] border border-[var(--color-border)] rounded-none px-3 py-2 grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3 ${className}`}
    >
      {visible.map((item, idx) => (
        <div key={item.label || idx} className="min-w-0">
          <p className="text-xs text-[var(--color-text-muted)] truncate leading-tight">
            {item.label}
          </p>
          <p className={`text-sm font-semibold tabular-nums truncate mt-0.5 leading-tight ${valueColor(item.variant)}`}>
            {item.value}
          </p>
          {item.hint && (
            <p className="text-[11px] text-[var(--color-text-muted)] truncate mt-0.5">
              {item.hint}
            </p>
          )}
        </div>
      ))}
    </div>
  );
}
