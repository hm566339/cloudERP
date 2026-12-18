import React from 'react';
import { AlertTriangle, AlertCircle, Info, Bell } from 'lucide-react';
import { SkeletonBox } from './SkeletonLoader';

function AlertList({ alerts = [], loading = false, emptyMessage = 'No alerts at this time.' }) {
  if (loading) {
    return (
      <div className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] divide-y divide-[var(--color-border)]">
        {Array.from({ length: 3 }).map((_, i) => (
          <div key={i} className="flex items-start gap-3 px-3.5 py-2.5 animate-pulse">
            <div className="w-5 h-5 rounded bg-[var(--color-surface-2)] shrink-0 mt-0.5" />
            <div className="flex-1 space-y-1.5">
              <SkeletonBox className="h-3.5 w-3/4 rounded" />
              <SkeletonBox className="h-2.5 w-1/2 rounded" />
            </div>
          </div>
        ))}
      </div>
    );
  }

  if (!alerts || alerts.length === 0) {
    return (
      <div className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] p-6 text-center flex flex-col items-center justify-center h-full min-h-[140px]">
        <Bell className="mx-auto text-[var(--color-text-muted)] opacity-45 mb-2" size={26} />
        <p className="text-xs text-[var(--color-text-secondary)] font-medium">{emptyMessage}</p>
      </div>
    );
  }

  const getSeverityStyles = (severity) => {
    switch ((severity || 'INFO').toUpperCase()) {
      case 'HIGH':
        return { text: 'text-red-500', icon: AlertTriangle };
      case 'MEDIUM':
        return { text: 'text-amber-500', icon: AlertCircle };
      case 'LOW':
        return { text: 'text-emerald-600 dark:text-emerald-400', icon: Info };
      case 'INFO':
      default:
        return { text: 'text-sky-600 dark:text-sky-400', icon: Info };
    }
  };

  return (
    <div className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] divide-y divide-[var(--color-border)] overflow-hidden h-full">
      {alerts.map((alert, idx) => {
        const { text, icon: Icon } = getSeverityStyles(alert.severity);
        return (
          <div key={alert.id || idx} className="flex items-center gap-2.5 px-3.5 py-2.5 hover:bg-[var(--color-surface-2)]/50 transition-colors">
            <Icon size={15} className={`${text} shrink-0`} />
            <div className="min-w-0">
              <p className="text-xs font-semibold text-[var(--color-text-primary)] truncate">{alert.title}</p>
              {alert.message && <p className="text-[11px] mt-0.5 text-[var(--color-text-muted)] truncate">{alert.message}</p>}
            </div>
          </div>
        );
      })}
    </div>
  );
}

export default React.memo(AlertList);
