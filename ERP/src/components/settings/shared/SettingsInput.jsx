import React from 'react';

export function SettingsInput({ label, id, description, className = '', ...props }) {
  return (
    <div className={`mb-2.5 last:mb-0 ${className}`}>
      {label && (
        <label htmlFor={id} className="block text-xs font-medium text-[var(--color-text-secondary)] mb-1">
          {label}
        </label>
      )}
      <input
        id={id}
        className="w-full px-3 py-1.5 text-sm border border-[var(--color-border)] rounded-md focus:ring-2 focus:ring-[var(--color-primary)]/20 focus:border-[var(--color-primary)] outline-none transition-colors text-[var(--color-text-primary)] bg-[var(--color-surface)] placeholder:text-[var(--color-text-muted)] disabled:opacity-60 disabled:cursor-not-allowed"
        {...props}
      />
      {description && <p className="text-xs text-[var(--color-text-muted)] mt-1">{description}</p>}
    </div>
  );
}
