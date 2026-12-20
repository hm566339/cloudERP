import React, { useState, useEffect } from 'react';
import { createPortal } from 'react-dom';
import { MoreVertical, X } from 'lucide-react';
import RequirePermission from '../common/RequirePermission';
import Tooltip from '../common/Tooltip';

/**
 * Renders row action icons for DataTable rows.
 * Supports tooltips, permissions, danger states, dynamic disable/hide, and custom handlers.
 * 
 * Supports two rendering modes:
 * 1. Desktop: Inline icon buttons row
 * 2. Mobile (isMobile=true or mode='dropdown'): Single 3-dot trigger opening a mobile bottom sheet
 */
export default function DataTableActionMenu({
  actions = [],
  row,
  index,
  module,
  feature,
  permissionFeature,
  isMobile = false,
  mode = 'auto',
  rowTitle = ''
}) {
  const tableFeature = permissionFeature || feature || module;
  const resolvedActions = typeof actions === 'function' ? actions(row, index) : (Array.isArray(actions) ? actions : []);
  const [isSheetOpen, setIsSheetOpen] = useState(false);

  // Close sheet on Escape key
  useEffect(() => {
    if (!isSheetOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        setIsSheetOpen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isSheetOpen]);

  // Lock body scroll when sheet is open
  useEffect(() => {
    if (isSheetOpen) {
      const orig = document.body.style.overflow;
      document.body.style.overflow = 'hidden';
      return () => {
        document.body.style.overflow = orig;
      };
    }
  }, [isSheetOpen]);

  if (!resolvedActions || resolvedActions.length === 0) return null;

  // Helper to extract action icon and label
  const getActionDetails = (action) => {
    const isActive = typeof action.active === 'function' ? action.active(row) : !!action.active;
    const isDisabled = typeof action.disabled === 'function' ? action.disabled(row) : !!action.disabled;
    const isDanger = typeof action.danger === 'function' ? action.danger(row) : !!action.danger;
    const isLoading = typeof action.loading === 'function' ? action.loading(row) : !!action.loading;

    let RawIcon = typeof action.icon === 'function' ? action.icon(row) : action.icon;
    if (action.activeIcon && isActive) {
      RawIcon = typeof action.activeIcon === 'function' ? action.activeIcon(row) : action.activeIcon;
    } else if (action.inactiveIcon && !isActive) {
      RawIcon = typeof action.inactiveIcon === 'function' ? action.inactiveIcon(row) : action.inactiveIcon;
    }

    const rawLabel = typeof action.label === 'function' ? action.label(row) : action.label;
    const tooltip = typeof action.tooltip === 'function'
      ? action.tooltip(row)
      : (isDisabled && action.disabledHint ? action.disabledHint : (action.tooltip || rawLabel || ''));
    
    // Fallback label if action only provided icon/key
    const label = rawLabel || tooltip || action['aria-label'] || (
      action.key === 'view' ? 'View Details' :
      action.key === 'edit' ? 'Edit Record' :
      action.key === 'delete' ? 'Delete' :
      action.key === 'download' ? 'Download' :
      action.key === 'copy' ? 'Duplicate' :
      'Action'
    );

    return { isActive, isDisabled, isDanger, isLoading, RawIcon, label, tooltip };
  };

  // Helper to resolve permission
  const getActionPermission = (action) => {
    let targetFeature =
      action.permission?.feature ||
      action.permission?.module ||
      (typeof action.permission === 'string' && action.permission.includes(':')
        ? action.permission.split(':')[0]
        : action.feature || action.module || tableFeature);

    let targetAction =
      action.permission?.action ||
      (typeof action.permission === 'string' && action.permission.includes(':')
        ? action.permission.split(':')[1]
        : typeof action.permission === 'string'
        ? action.permission
        : action.action || null);

    if (!targetAction && targetFeature) {
      if (action.key === 'view' || action.key === 'preview') targetAction = 'READ';
      else if (action.key === 'edit' || action.key === 'update') targetAction = 'UPDATE';
      else if (action.key === 'delete' || action.key === 'remove') targetAction = 'DELETE';
    }

    const behavior = action.permission?.behavior || action.behavior || 'hide';
    return { targetFeature, targetAction, behavior };
  };

  const useDropdown = isMobile || mode === 'dropdown';

  // ── MOBILE: 3-DOT BUTTON + BOTTOM SHEET ────────────────────────────────
  if (useDropdown) {
    return (
      <div className="relative inline-flex items-center" onClick={(e) => e.stopPropagation()}>
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            setIsSheetOpen(true);
          }}
          className="w-10 h-10 min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg border border-zinc-200/80 dark:border-[#2A2F3D] bg-zinc-50 dark:bg-[#1D212C] text-zinc-600 dark:text-[#A0A6B5] hover:bg-zinc-100 dark:hover:bg-[#222736] hover:text-zinc-900 dark:hover:text-[#E6E8EE] active:scale-95 transition-colors cursor-pointer shadow-2xs"
          aria-label="More actions"
          title="More actions"
        >
          <MoreVertical size={16} />
        </button>

        {isSheetOpen && createPortal(
          <div className="fixed inset-0 z-[9999] flex flex-col justify-end">
            {/* Dimmed Backdrop */}
            <div aria-hidden="true"
              className="fixed inset-0 bg-black/50 backdrop-blur-2xs transition-opacity animate-fade-in"
              onClick={() => setIsSheetOpen(false)}
            />

            {/* Bottom Sheet Modal */}
            <div
              className="relative w-full bg-white dark:bg-[#161922] border-t border-zinc-200 dark:border-[#2A2F3D] rounded-t-2xl shadow-sm safe-pb max-h-[85dvh] flex flex-col z-10 animate-slide-up"
              role="dialog"
              aria-modal="true"
              aria-label="Actions menu"
            >
              {/* Drag Handle */}
              <div className="w-12 h-1.5 bg-zinc-300 dark:bg-zinc-700 rounded-full mx-auto my-2.5 shrink-0" />

              {/* Header */}
              <div className="px-5 py-2.5 border-b border-zinc-100 dark:border-[#2A2F3D] flex items-center justify-between shrink-0">
                <div className="min-w-0 pr-3">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5]">
                    Available Actions
                  </h3>
                  {rowTitle && (
                    <p className="text-xs font-semibold text-zinc-800 dark:text-[#E6E8EE] truncate mt-0.5">
                      {rowTitle}
                    </p>
                  )}
                </div>
                <button
                  type="button"
                  onClick={() => setIsSheetOpen(false)}
                  className="p-1.5 rounded-lg text-zinc-400 hover:text-zinc-700 dark:text-zinc-500 dark:hover:text-zinc-200 hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors"
                  aria-label="Close actions"
                >
                  <X size={18} />
                </button>
              </div>

              {/* Action List */}
              <div className="p-3 overflow-y-auto touch-scroll space-y-1.5 flex-1">
                {resolvedActions.map((action, actionIdx) => {
                  const isHidden = typeof action.hidden === 'function' ? action.hidden(row) : !!action.hidden;
                  if (isHidden) return null;

                  if (action.component) {
                    const CustomComponent = action.component;
                    return (
                      <div key={action.key || actionIdx} onClick={() => setIsSheetOpen(false)} role="button" tabIndex={0} onKeyDown={(e) => { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); (() => setIsSheetOpen(false))(e); } }}>
                        <CustomComponent row={row} action={action} />
                      </div>
                    );
                  }

                  const { isDisabled, isDanger, isLoading, RawIcon, label } = getActionDetails(action);
                  const { targetFeature, targetAction, behavior } = getActionPermission(action);

                  const itemBtn = (
                    <button
                      key={action.key || actionIdx}
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        setIsSheetOpen(false);
                        if (!isDisabled && !isLoading && action.onClick) {
                          action.onClick(row, e);
                        }
                      }}
                      disabled={isDisabled || isLoading}
                      className={`w-full min-h-[44px] px-4 py-2.5 rounded-xl flex items-center gap-3 text-xs font-semibold transition-colors active:scale-[0.98] cursor-pointer ${
                        isDanger
                          ? 'text-rose-600 dark:text-[#F0616D] hover:bg-rose-50 dark:hover:bg-[#F0616D]/15'
                          : 'text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-100 dark:hover:bg-[#222736]'
                      } disabled:opacity-40 disabled:pointer-events-none`}
                    >
                      <div
                        className={`w-8 h-8 rounded-lg flex items-center justify-center shrink-0 ${
                          isDanger
                            ? 'bg-rose-50 dark:bg-[#F0616D]/15 text-rose-600 dark:text-[#F0616D]'
                            : 'bg-zinc-100 dark:bg-[#1D212C] text-zinc-600 dark:text-[#A0A6B5]'
                        }`}
                      >
                        {RawIcon ? (
                          React.isValidElement(RawIcon) ? RawIcon : <RawIcon size={16} />
                        ) : (
                          <span className="text-xs">●</span>
                        )}
                      </div>
                      <span className="flex-1 text-left truncate">{label}</span>
                    </button>
                  );

                  if (targetFeature && targetAction) {
                    return (
                      <RequirePermission
                        key={action.key || actionIdx}
                        module={targetFeature}
                        action={targetAction}
                        behavior={behavior}
                      >
                        {itemBtn}
                      </RequirePermission>
                    );
                  }

                  return itemBtn;
                })}
              </div>

              {/* Cancel Button */}
              <div className="p-3 border-t border-zinc-100 dark:border-[#2A2F3D] shrink-0">
                <button
                  type="button"
                  onClick={() => setIsSheetOpen(false)}
                  className="w-full h-11 rounded-xl bg-zinc-100 dark:bg-[#1D212C] text-zinc-700 dark:text-[#E6E8EE] font-semibold text-xs hover:bg-zinc-200 dark:hover:bg-[#222736] active:scale-[0.98] transition-colors"
                >
                  Cancel
                </button>
              </div>
            </div>
          </div>,
          document.body
        )}
      </div>
    );
  }

  // ── DESKTOP: INLINE ACTION ICONS ROW (PRESERVED) ─────────────────────────
  return (
    <div className="flex items-center justify-end gap-1.5" onClick={(e) => e.stopPropagation()}>
      {resolvedActions.map((action, actionIdx) => {
        const isHidden = typeof action.hidden === 'function' ? action.hidden(row) : !!action.hidden;
        if (isHidden) return null;

        if (action.component) {
          const CustomComponent = action.component;
          return <CustomComponent key={action.key || actionIdx} row={row} action={action} />;
        }

        const { isActive, isDisabled, isDanger, isLoading, RawIcon, label, tooltip } = getActionDetails(action);
        const customClass = typeof action.className === 'function' ? action.className(row) : (action.className || '');
        const ariaLabel = action['aria-label'] || label || tooltip || 'Action';

        let colorClass = 'text-zinc-400 dark:text-[#A0A6B5] hover:text-zinc-700 dark:hover:text-[#E6E8EE] hover:bg-zinc-100 dark:hover:bg-[#222736]';
        if (isActive) {
          colorClass = isDanger 
            ? 'text-red-700 dark:text-[#F0616D] bg-red-50 dark:bg-[#F0616D]/15 border border-red-200 dark:border-[#F0616D]/30 hover:bg-red-100 dark:hover:bg-[#F0616D]/25 shadow-sm'
            : 'text-[var(--color-primary)] dark:text-[#4C8DFF] bg-[var(--color-primary-light)] dark:bg-[#4C8DFF]/15 border border-[var(--color-primary)]/40 dark:border-[#4C8DFF]/30 hover:bg-[var(--color-primary-light)] dark:hover:bg-[#4C8DFF]/25 shadow-sm';
        } else if (isDanger) {
          colorClass = 'text-zinc-400 dark:text-[#A0A6B5] hover:text-red-600 dark:hover:text-[#F0616D] hover:bg-red-50 dark:hover:bg-[#F0616D]/15';
        } else if (action.variant === 'primary' || action.variant === 'indigo') {
          colorClass = 'text-zinc-400 dark:text-[#A0A6B5] hover:text-[var(--color-primary)] dark:hover:text-[#4C8DFF] hover:bg-[var(--color-primary-light)] dark:hover:bg-[#4C8DFF]/15';
        } else if (action.variant === 'blue') {
          colorClass = 'text-zinc-400 dark:text-[#A0A6B5] hover:text-blue-600 dark:hover:text-[#38BDF8] hover:bg-blue-50 dark:hover:bg-[#38BDF8]/15';
        } else if (action.variant === 'emerald' || action.variant === 'success') {
          colorClass = 'text-zinc-400 dark:text-[#A0A6B5] hover:text-emerald-600 dark:hover:text-[#34C38F] hover:bg-emerald-50 dark:hover:bg-[#34C38F]/15';
        } else if (action.variant === 'amber' || action.variant === 'warning') {
          colorClass = 'text-zinc-400 dark:text-[#A0A6B5] hover:text-amber-600 dark:hover:text-[#F5B544] hover:bg-amber-50 dark:hover:bg-[#F5B544]/15';
        }

        const buttonElement = (
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              if (!isDisabled && !isLoading && action.onClick) {
                action.onClick(row, e);
              }
            }}
            disabled={isDisabled || isLoading}
            aria-label={ariaLabel}
            aria-disabled={isDisabled || isLoading ? true : undefined}
            aria-pressed={action.active !== undefined ? isActive : undefined}
            className={`w-8 h-8 sm:w-7 sm:h-7 min-w-[32px] min-h-[32px] sm:min-w-[28px] sm:min-h-[28px] flex items-center justify-center shrink-0 rounded-lg transition-colors duration-micro ease-enter active:scale-[0.96] disabled:opacity-40 disabled:pointer-events-none focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-zinc-500/40 focus-visible:ring-offset-1 focus-visible:ring-offset-white dark:focus-visible:ring-offset-[#161922] ${colorClass} ${customClass}`}
          >
            {RawIcon ? (
              React.isValidElement(RawIcon) ? (
                RawIcon
              ) : (
                <RawIcon size={16} />
              )
            ) : (
              <span className="text-xs font-semibold">{label}</span>
            )}
          </button>
        );

        const tooltipElement = (
          <Tooltip key={action.key || actionIdx} content={tooltip} className={isDisabled ? 'cursor-not-allowed' : ''}>
            {buttonElement}
          </Tooltip>
        );

        const { targetFeature, targetAction, behavior } = getActionPermission(action);

        if (targetFeature && targetAction) {
          if (behavior === 'disable') {
            return (
              <Tooltip key={action.key || actionIdx} content={tooltip}>
                <RequirePermission
                  module={targetFeature}
                  action={targetAction}
                  behavior="disable"
                >
                  {buttonElement}
                </RequirePermission>
              </Tooltip>
            );
          }
          return (
            <RequirePermission
              key={action.key || actionIdx}
              module={targetFeature}
              action={targetAction}
              behavior="hide"
            >
              {tooltipElement}
            </RequirePermission>
          );
        }

        return tooltipElement;
      })}
    </div>
  );
}
