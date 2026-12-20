import React from 'react';

function DashboardSection({ title, icon: Icon, description, action, children, className = '' }) {
  return (
    <div className={`mb-0 min-w-0 ${className}`}>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between px-3 py-2 bg-[var(--color-surface-2)]/60 border-b border-[var(--color-border)] gap-2">
        <div>
          <h2 className="text-xs sm:text-sm font-bold text-[var(--color-text-primary)] flex items-center gap-2 uppercase tracking-wider">
            {Icon && <Icon size={15} className="text-[var(--color-primary)] shrink-0" />}
            {title}
          </h2>
          {description && <p className="text-[11px] text-[var(--color-text-muted)] mt-0.5">{description}</p>}
        </div>
        {action && (
          <div className="mt-1 sm:mt-0 flex-shrink-0">
            {action}
          </div>
        )}
      </div>
      <div className="w-full">
        {children}
      </div>
    </div>
  );
}

export default React.memo(DashboardSection);
