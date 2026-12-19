import React from 'react';

export function SettingsPageHeader({ title, description, actions }) {
  return (
    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 px-3 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface)]">
      <div>
        <h1 className="text-base sm:text-lg font-semibold text-[var(--color-text-primary)]">{title}</h1>
        {description && <p className="text-[var(--color-text-secondary)] text-xs mt-0.5">{description}</p>}
      </div>
      {actions && <div className="shrink-0">{actions}</div>}
    </div>
  );
}
