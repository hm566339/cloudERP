import React from 'react';

export function SettingsCard({ title, description, children, className = "" }) {
  return (
    <div className={`bg-[var(--color-surface)] border-b border-[var(--color-border)] rounded-none overflow-hidden ${className}`}>
      {(title || description) && (
        <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60">
          {title && <h2 className="text-sm font-semibold text-[var(--color-text-primary)]">{title}</h2>}
          {description && <p className="text-xs text-[var(--color-text-secondary)] mt-0.5">{description}</p>}
        </div>
      )}
      <div className="p-3">
        {children}
      </div>
    </div>
  );
}
