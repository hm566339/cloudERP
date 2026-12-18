import React from 'react';
import { Clock, CheckCircle2 } from 'lucide-react';
import { SkeletonBox } from './SkeletonLoader';

function ApprovalList({ approvals = [], loading = false, emptyMessage = 'No pending approvals.' }) {
  if (loading) {
    return (
      <div className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] divide-y divide-[var(--color-border)]">
        {Array.from({ length: 3 }).map((_, i) => (
          <div key={i} className="flex items-center gap-3 px-3.5 py-2.5 animate-pulse">
            <div className="w-7 h-7 rounded-lg bg-[var(--color-surface-2)] shrink-0" />
            <div className="flex-1 space-y-1.5">
              <SkeletonBox className="h-3.5 w-1/2 rounded" />
              <SkeletonBox className="h-2.5 w-1/4 rounded" />
            </div>
          </div>
        ))}
      </div>
    );
  }

  if (!approvals || approvals.length === 0) {
    return (
      <div className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] p-6 text-center flex flex-col items-center justify-center h-full min-h-[140px]">
        <CheckCircle2 className="mx-auto text-[var(--color-text-muted)] opacity-45 mb-2" size={26} />
        <p className="text-xs text-[var(--color-text-secondary)] font-medium">{emptyMessage}</p>
      </div>
    );
  }

  return (
    <ul className="bg-[var(--color-surface)] rounded-xl border border-[var(--color-border)] divide-y divide-[var(--color-border)] overflow-hidden h-full">
      {approvals.map((item, idx) => (
        <li key={item.id || idx} className="flex items-center justify-between gap-3 px-3.5 py-2.5 hover:bg-[var(--color-surface-2)]/50 transition-colors">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="w-7 h-7 rounded-lg bg-amber-50 dark:bg-amber-950/40 border border-amber-200/70 dark:border-amber-800/40 flex items-center justify-center text-amber-600 dark:text-amber-400 shrink-0">
              <Clock size={14} />
            </div>
            <div className="min-w-0">
              <p className="text-xs font-semibold text-[var(--color-text-primary)] truncate">{item.title || item.reference || 'Pending Approval'}</p>
              <p className="text-[10px] text-[var(--color-text-muted)] font-medium uppercase tracking-wider mt-0.5 truncate">{item.module || 'DASHBOARD'} • {item.status || 'PENDING'}</p>
            </div>
          </div>
          {item.amount && (
            <span className="text-xs font-bold text-[var(--color-text-primary)] tabular-nums shrink-0">
              {typeof item.amount === 'number' ? item.amount.toLocaleString('en-IN', { style: 'currency', currency: 'INR' }) : item.amount}
            </span>
          )}
        </li>
      ))}
    </ul>
  );
}

export default React.memo(ApprovalList);
