import React from 'react';

function DashboardSection({ title, icon: Icon, description, action, children, className = '' }) {
  return (
    <div className={`mb-5 min-w-0 ${className}`}>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between mb-3 gap-2">
        <div>
          <h2 className="text-sm sm:text-base font-bold text-[var(--color-text-primary)] flex items-center gap-2">
            {Icon && <Icon size={17} className="text-[var(--color-primary)] shrink-0" />}
            {title}
          </h2>
          {description && <p className="text-xs text-[var(--color-text-muted)] mt-0.5">{description}</p>}
        </div>
        {action && (
          <div className="mt-2 sm:mt-0 flex-shrink-0">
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
