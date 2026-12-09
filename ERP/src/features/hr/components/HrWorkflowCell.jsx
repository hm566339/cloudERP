import React from 'react';
import { Zap } from 'lucide-react';
import HrStatusBadge from './HrStatusBadge';

/**
 * Renders either the record's workflow transaction status badge, the active
 * automation badge for the tab (matching Sales), or '-' when none apply.
 */
export default function HrWorkflowCell({ workflowStatus, tabAutomation }) {
  const count = tabAutomation?.count || 0;
  const tooltip = count > 0
    ? `Active workflow${count > 1 ? 's' : ''}: ${(tabAutomation.workflows || []).map((w) => w.name).join(', ')}`
    : undefined;

  if (workflowStatus) {
    return (
      <div className="inline-flex items-center gap-1.5">
        <HrStatusBadge status={workflowStatus} />
        {count > 0 && (
          <span
            title={tooltip}
            className="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-800/50"
          >
            <Zap size={9} className="shrink-0" />
            {count}
          </span>
        )}
      </div>
    );
  }

  if (count > 0) {
    return (
      <span
        title={tooltip}
        className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-800/50"
      >
        <Zap size={10} className="shrink-0" />
        {count} Active
      </span>
    );
  }

  return '-';
}
