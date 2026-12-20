import React, { useState, useRef, useEffect } from 'react';
import { ArrowLeft, MoreVertical } from 'lucide-react';
import StatusBadge from './StatusBadge';
import RequirePermission from './RequirePermission';
import { partitionHeaderActions } from './detailsHelpers';

/**
 * Compact, single-row header for Details pages (~48-56px).
 *
 * @param {Object} props
 * @param {Function} [props.onBack] - Back button click handler
 * @param {string} props.title - Entity title
 * @param {Object} [props.badge] - StatusBadge props
 * @param {Array<{ icon?: React.ComponentType, label: string }>} [props.metadata] - Compact metadata chips
 * @param {Array<{ label: string, icon?: React.ComponentType, onClick?: Function, variant?: 'primary'|'secondary'|'danger', disabled?: boolean, hidden?: boolean, collapseBelowMd?: boolean, permission?: Object }>} [props.actions]
 * @param {React.ReactNode} [props.breadcrumb] - Optional breadcrumb (only when layout does not render one)
 * @param {React.ReactNode} [props.bottomSlot] - Optional summary strip or tab bar
 * @param {boolean} [props.sticky=true]
 * @param {string} [props.className]
 */
export default function DetailsPageHeader({
  onBack,
  title,
  badge,
  metadata = [],
  actions = [],
  breadcrumb = null,
  bottomSlot = null,
  sticky = true,
  className = '',
}) {
  const [moreOpen, setMoreOpen] = useState(false);
  const menuRef = useRef(null);
  const { primary, secondary } = partitionHeaderActions(actions);

  useEffect(() => {
    if (!moreOpen) return undefined;
    const handleKey = (e) => {
      if (e.key === 'Escape') setMoreOpen(false);
    };
    const handleClickOutside = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) {
        setMoreOpen(false);
      }
    };
    document.addEventListener('keydown', handleKey);
    document.addEventListener('mousedown', handleClickOutside);
    return () => {
      document.removeEventListener('keydown', handleKey);
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [moreOpen]);

  const renderActionBtn = (act, idx, compact = false) => {
    const Icon = act.icon;
    const variantCls =
      act.variant === 'primary'
        ? 'btn-primary'
        : act.variant === 'danger'
          ? 'btn-danger'
          : 'btn-secondary';

    const btn = (
      <button
        key={act.label || idx}
        type="button"
        onClick={act.onClick}
        disabled={act.disabled}
        className={`${variantCls} inline-flex items-center gap-1.5 text-xs h-8 px-3 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-primary)]/40 disabled:opacity-50 ${compact ? 'w-full justify-start rounded-md' : ''}`}
      >
        {Icon && <Icon size={14} className="shrink-0" />}
        <span>{act.label}</span>
      </button>
    );

    if (act.permission) {
      return (
        <RequirePermission key={act.label || idx} {...act.permission}>
          {btn}
        </RequirePermission>
      );
    }
    return btn;
  };

  return (
    <header
      className={`bg-[var(--color-surface)] border-b border-[var(--color-border)] ${sticky ? 'sticky top-0 z-30' : ''} ${className}`}
    >
      <div className="w-full px-3 py-2">
        {breadcrumb && <div className="mb-1 text-xs text-[var(--color-text-muted)]">{breadcrumb}</div>}

        <div className="flex items-center justify-between gap-3 min-h-[36px]">
          {/* Left: Back + Title + Badge + Metadata */}
          <div className="flex items-center gap-2.5 min-w-0 flex-1">
            {onBack && (
              <button
                type="button"
                onClick={onBack}
                aria-label="Go back"
                title="Go back"
                className="w-8 h-8 flex items-center justify-center rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)] hover:bg-[var(--color-bg)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-primary)]/40 shrink-0"
              >
                <ArrowLeft size={15} />
              </button>
            )}
            <div className="min-w-0">
              <div className="flex items-center gap-2 flex-wrap">
                {title && (
                  <h1 className="text-lg font-semibold text-[var(--color-text-primary)] tracking-tight truncate leading-tight">
                    {title}
                  </h1>
                )}
                {badge && <StatusBadge {...badge} />}
              </div>
              {metadata.length > 0 && (
                <div className="flex items-center flex-wrap gap-x-2.5 gap-y-0.5 text-xs text-[var(--color-text-muted)] mt-0.5">
                  {metadata.map((item, i) => {
                    const Icon = item.icon;
                    return (
                      <React.Fragment key={i}>
                        {i > 0 && <span aria-hidden="true">•</span>}
                        <span className="inline-flex items-center gap-1 whitespace-nowrap">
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

          {/* Right: Actions */}
          {(primary.length > 0 || secondary.length > 0) && (
            <div className="flex items-center gap-2 shrink-0">
              {/* Secondary actions visible on md+ */}
              {secondary.length > 0 && (
                <div className="hidden md:flex items-center gap-2">
                  {secondary.map((act, i) => renderActionBtn(act, i))}
                </div>
              )}

              {/* Primary actions always visible */}
              {primary.map((act, i) => renderActionBtn(act, i))}

              {/* Collapsed "More" menu below md */}
              {secondary.length > 0 && (
                <div className="relative md:hidden" ref={menuRef}>
                  <button
                    type="button"
                    aria-label="More actions"
                    aria-haspopup="menu"
                    aria-expanded={moreOpen}
                    onClick={() => setMoreOpen((v) => !v)}
                    className="w-8 h-8 flex items-center justify-center rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-secondary)] hover:bg-[var(--color-surface-2)] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-primary)]/40"
                  >
                    <MoreVertical size={15} />
                  </button>
                  {moreOpen && (
                    <div
                      role="menu"
                      className="absolute right-0 mt-1.5 w-44 rounded-lg bg-[var(--color-surface)] border border-[var(--color-border)] shadow-md p-1.5 space-y-1 z-40"
                    >
                      {secondary.map((act, i) => (
                        <div key={act.label || i} role="menuitem" onClick={() => setMoreOpen(false)}>
                          {renderActionBtn(act, i, true)}
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              )}
            </div>
          )}
        </div>

        {bottomSlot && <div className="mt-2.5">{bottomSlot}</div>}
      </div>
    </header>
  );
}
