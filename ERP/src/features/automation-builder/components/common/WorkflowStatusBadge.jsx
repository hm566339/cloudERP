import React from 'react';
import { WORKFLOW_STATUSES, EXECUTION_STATUSES } from '../../constants/nodeTypes.js';

export function WorkflowStatusBadge({ status, size = 'sm' }) {
  const normalized = (status || '').toUpperCase();

  const sizeClasses = size === 'xs' ? 'text-[10px] px-1.5 py-0.5' : 'text-xs px-2.5 py-1';

  switch (normalized) {
    case WORKFLOW_STATUSES.ACTIVE:
    case EXECUTION_STATUSES.COMPLETED:
      return (
        <span
          className={`inline-flex items-center gap-1.5 font-medium rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20 ${sizeClasses}`}
        >
          <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
          {normalized === WORKFLOW_STATUSES.ACTIVE ? 'Active' : 'Completed'}
        </span>
      );

    case WORKFLOW_STATUSES.DRAFT:
      return (
        <span
          className={`inline-flex items-center gap-1.5 font-medium rounded-full bg-slate-500/10 text-slate-600 dark:text-slate-400 border border-slate-500/20 ${sizeClasses}`}
        >
          <span className="w-1.5 h-1.5 rounded-full bg-slate-400" />
          Draft
        </span>
      );

    case EXECUTION_STATUSES.RUNNING:
      return (
        <span
          className={`inline-flex items-center gap-1.5 font-medium rounded-full bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20 animate-pulse ${sizeClasses}`}
        >
          <span className="w-1.5 h-1.5 rounded-full bg-amber-500 animate-ping" />
          Running
        </span>
      );

    case EXECUTION_STATUSES.FAILED:
      return (
        <span
          className={`inline-flex items-center gap-1.5 font-medium rounded-full bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20 ${sizeClasses}`}
        >
          <span className="w-1.5 h-1.5 rounded-full bg-rose-500" />
          Failed
        </span>
      );

    case EXECUTION_STATUSES.TIMED_OUT:
      return (
        <span
          className={`inline-flex items-center gap-1.5 font-medium rounded-full bg-orange-500/10 text-orange-600 dark:text-orange-400 border border-orange-500/20 ${sizeClasses}`}
        >
          <span className="w-1.5 h-1.5 rounded-full bg-orange-500" />
          Timed Out
        </span>
      );

    case WORKFLOW_STATUSES.ARCHIVED:
    case WORKFLOW_STATUSES.INACTIVE:
    default:
      return (
        <span
          className={`inline-flex items-center gap-1.5 font-medium rounded-full bg-slate-500/10 text-slate-500 dark:text-slate-400 border border-slate-500/20 ${sizeClasses}`}
        >
          <span className="w-1.5 h-1.5 rounded-full bg-slate-400" />
          {status || 'Unknown'}
        </span>
      );
  }
}

export default WorkflowStatusBadge;
