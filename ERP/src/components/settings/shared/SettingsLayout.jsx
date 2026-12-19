import React from 'react';
import { Outlet } from 'react-router-dom';
import SettingsNavbar from '../SettingsNavbar';

/**
 * Shared SettingsLayout component.
 * Integrates the application header, SettingsNavbar, active title/description,
 * and nested route content or children.
 */
export function SettingsLayout({
  children,
  title,
  description,
  badge,
  activeTab,
  onTabChange,
  showNavbar = true,
  className = '',
}) {
  return (
    <div className={`p-0 w-full min-h-full flex flex-col bg-[var(--color-surface)] space-y-0 animate-fade-in ${className}`}>
      {/* ── Reusable Settings Navigation Bar ── */}
      {showNavbar && (
        <div className="shrink-0">
          <SettingsNavbar activeTab={activeTab} onTabChange={onTabChange} />
        </div>
      )}

      {/* ── Optional Page Header when passed directly to Layout ── */}
      {title && (
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 px-3 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface)]">
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-base sm:text-lg font-semibold text-[var(--color-text-primary)] tracking-tight">{title}</h1>
              {badge && (
                <span className="px-1.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] rounded border border-[var(--color-border)]">
                  {badge}
                </span>
              )}
            </div>
            {description && <p className="text-[var(--color-text-secondary)] text-xs mt-0.5">{description}</p>}
          </div>
        </div>
      )}

      {/* ── Main Settings Content (Children or Nested Route Outlet) ── */}
      <div className="w-full flex-1">
        {children || <Outlet />}
      </div>
    </div>
  );
}

export default SettingsLayout;
