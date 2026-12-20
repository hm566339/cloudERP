import React from 'react';

/**
 * Compact bordered section card for Details pages.
 * Hides the entire section when `isEmpty` is true.
 *
 * @param {Object} props
 * @param {string} [props.title] - Section title (text-sm font-semibold)
 * @param {React.ComponentType} [props.icon] - Optional section icon
 * @param {React.ReactNode} [props.action] - Optional top-right action element
 * @param {boolean} [props.isEmpty=false] - When true, hides the section completely
 * @param {boolean} [props.noPadding=false] - Skip body padding (e.g. for full-bleed tables)
 * @param {React.ReactNode} [props.children]
 * @param {string} [props.className]
 */
export default function DetailsSection({
  title,
  icon: Icon,
  action = null,
  isEmpty = false,
  noPadding = false,
  children,
  className = '',
}) {
  if (isEmpty) return null;

  return (
    <section
      className={`bg-[var(--color-surface)] border border-[var(--color-border)] rounded-none overflow-hidden ${className}`}
    >
      {(title || action) && (
        <div className="px-3 sm:px-4 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/40 flex items-center justify-between gap-3">
          <h2 className="text-sm font-semibold text-[var(--color-text-primary)] flex items-center gap-2 min-w-0 truncate">
            {Icon && <Icon size={15} className="text-[var(--color-primary)] shrink-0" />}
            <span className="truncate">{title}</span>
          </h2>
          {action && <div className="shrink-0 flex items-center gap-2">{action}</div>}
        </div>
      )}
      <div className={noPadding ? '' : 'p-3 sm:p-4'}>{children}</div>
    </section>
  );
}
