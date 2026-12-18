import React from 'react';
import { Activity } from 'lucide-react';
import { SkeletonBox } from './SkeletonLoader';

function ActivityList({ activities = [], loading = false, emptyMessage = 'No recent activity.' }) {
  if (loading) {
    return (
      <div className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] divide-y divide-[var(--color-border)]">
        {Array.from({ length: 4 }).map((_, i) => (
          <div key={i} className="flex items-start gap-3 px-3.5 py-2.5 animate-pulse">
            <div className="w-2 h-2 rounded-full bg-[var(--color-surface-2)] mt-2 shrink-0" />
            <div className="flex-1 space-y-1.5">
              <SkeletonBox className="h-3.5 w-3/4 rounded" />
              <SkeletonBox className="h-2.5 w-1/3 rounded" />
            </div>
          </div>
        ))}
      </div>
    );
  }

  if (!activities || activities.length === 0) {
    return (
      <div className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] p-6 text-center flex flex-col items-center justify-center h-full min-h-[140px]">
        <Activity className="mx-auto text-[var(--color-text-muted)] opacity-45 mb-2" size={26} />
        <p className="text-xs text-[var(--color-text-secondary)] font-medium">{emptyMessage}</p>
      </div>
    );
  }

  return (
    <ul className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] divide-y divide-[var(--color-border)] overflow-hidden h-full">
      {activities.map((activity, idx) => {
        const Icon = activity.icon || Activity;
        return (
          <li key={activity.id || idx} className="flex items-center gap-2.5 px-3.5 py-2.5 hover:bg-[var(--color-surface-2)]/50 transition-colors">
            <div className="w-7 h-7 rounded-full bg-[var(--color-surface-2)] border border-[var(--color-border)] flex items-center justify-center text-[var(--color-text-secondary)] shrink-0">
              <Icon size={13} />
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-xs text-[var(--color-text-primary)] font-semibold truncate">{activity.title}</p>
              {activity.description && <p className="text-[11px] text-[var(--color-text-muted)] mt-0.5 truncate">{activity.description}</p>}
              {activity.timestamp && (
                <p className="text-[10px] text-[var(--color-text-muted)] mt-0.5">
                  {new Date(activity.timestamp).toLocaleString()}
                </p>
              )}
            </div>
          </li>
        );
      })}
    </ul>
  );
}

export default React.memo(ActivityList);
