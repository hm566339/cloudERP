import React from 'react';
import { AlertCircle, ShieldAlert, RefreshCw, Zap, Plus } from 'lucide-react';
import Button from '../../../../components/common/Button.jsx';

export function AutomationGridSkeleton({ count = 6 }) {
  return (
    <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4" aria-busy="true" aria-label="Loading automation workflows">
      {Array.from({ length: count }).map((_, idx) => (
        <div
          key={idx}
          className="p-5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-xl space-y-4 animate-pulse"
        >
          <div className="flex items-start justify-between gap-3">
            <div className="flex items-center gap-2.5 flex-1 min-w-0">
              <div className="w-8 h-8 rounded-lg bg-zinc-100 dark:bg-[#222736] shrink-0" />
              <div className="h-4 bg-zinc-100 dark:bg-[#222736] rounded w-3/4" />
            </div>
            <div className="h-5 w-16 rounded-full bg-zinc-100 dark:bg-[#222736] shrink-0" />
          </div>
          <div className="space-y-2">
            <div className="h-3 bg-zinc-100 dark:bg-[#222736] rounded w-full" />
            <div className="h-3 bg-zinc-100 dark:bg-[#222736] rounded w-2/3" />
          </div>
          <div className="pt-3 border-t border-zinc-100 dark:border-[#2A2F3D] flex items-center justify-between">
            <div className="h-3 w-24 bg-zinc-100 dark:bg-[#222736] rounded" />
            <div className="h-3 w-14 bg-zinc-100 dark:bg-[#222736] rounded" />
          </div>
        </div>
      ))}
    </div>
  );
}

export function LoadingState({ message = 'Loading automation workflows...' }) {
  return (
    <div className="space-y-4">
      <p className="sr-only">{message}</p>
      <AutomationGridSkeleton />
    </div>
  );
}

export function ErrorState({ title = 'Error', message = 'Something went wrong', onRetry }) {
  return (
    <div className="w-full max-w-md mx-auto my-12 p-6 bg-white dark:bg-[#161922] border border-rose-200 dark:border-rose-900/50 rounded-xl shadow-xs text-center space-y-3">
      <div className="w-11 h-11 mx-auto rounded-full bg-rose-50 dark:bg-rose-950/60 flex items-center justify-center text-rose-600 dark:text-rose-400">
        <AlertCircle className="w-5 h-5" />
      </div>
      <h3 className="text-sm font-semibold text-zinc-900 dark:text-[#E6E8EE]">{title}</h3>
      <p className="text-xs text-zinc-500 dark:text-[#A0A6B5]">{message}</p>
      {onRetry && (
        <div className="pt-1 flex justify-center">
          <Button variant="secondary" size="sm" icon={RefreshCw} onClick={onRetry}>
            Try Again
          </Button>
        </div>
      )}
    </div>
  );
}

export function PermissionDeniedState({
  title = 'Permission Required',
  message = 'You do not have administrative permissions to view or edit automation workflows.',
}) {
  return (
    <div className="w-full max-w-md mx-auto my-16 p-8 bg-white dark:bg-[#161922] border border-amber-200 dark:border-amber-900/50 rounded-xl shadow-xs text-center space-y-3">
      <div className="w-11 h-11 mx-auto rounded-full bg-amber-50 dark:bg-amber-950/60 flex items-center justify-center text-amber-600 dark:text-amber-400">
        <ShieldAlert className="w-5 h-5" />
      </div>
      <h3 className="text-sm font-semibold text-zinc-900 dark:text-[#E6E8EE]">{title}</h3>
      <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] leading-relaxed">{message}</p>
    </div>
  );
}

export function EmptyWorkflowsState({ onCreateNew }) {
  return (
    <div className="w-full max-w-md mx-auto my-12 p-8 bg-white dark:bg-[#161922] border border-dashed border-zinc-300 dark:border-[#2A2F3D] rounded-xl text-center space-y-4">
      <div className="w-11 h-11 mx-auto rounded-xl bg-zinc-100 dark:bg-[#222736] border border-zinc-200 dark:border-[#2A2F3D] flex items-center justify-center text-zinc-700 dark:text-[#E6E8EE]">
        <Zap className="w-5 h-5" />
      </div>
      <div>
        <h3 className="text-sm font-semibold text-zinc-900 dark:text-[#E6E8EE]">No Automation Workflows Yet</h3>
        <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] mt-1 leading-relaxed">
          Automate repetitive business processes across ERP modules, webhooks, and external APIs.
        </p>
      </div>
      {onCreateNew && (
        <div className="flex justify-center">
          <Button variant="primary" size="md" icon={Plus} onClick={onCreateNew}>
            Create First Workflow
          </Button>
        </div>
      )}
    </div>
  );
}

export default {
  AutomationGridSkeleton,
  LoadingState,
  ErrorState,
  PermissionDeniedState,
  EmptyWorkflowsState,
};
