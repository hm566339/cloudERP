import React from 'react';
import { AlertCircle, ShieldAlert, Loader2, RefreshCw } from 'lucide-react';

export function LoadingState({ message = 'Loading automation workflows...' }) {
  return (
    <div className="w-full h-72 flex flex-col items-center justify-center text-slate-500 space-y-3">
      <Loader2 className="w-8 h-8 animate-spin text-indigo-500" />
      <p className="text-sm font-medium">{message}</p>
    </div>
  );
}

export function ErrorState({ title = 'Error', message = 'Something went wrong', onRetry }) {
  return (
    <div className="w-full max-w-md mx-auto my-12 p-6 bg-white dark:bg-slate-900 border border-rose-200 dark:border-rose-900/50 rounded-2xl shadow-sm text-center space-y-3">
      <div className="w-12 h-12 mx-auto rounded-full bg-rose-50 dark:bg-rose-950/60 flex items-center justify-center text-rose-500">
        <AlertCircle className="w-6 h-6" />
      </div>
      <h3 className="text-base font-semibold text-slate-800 dark:text-slate-100">{title}</h3>
      <p className="text-xs text-slate-500 dark:text-slate-400">{message}</p>
      {onRetry && (
        <button
          onClick={onRetry}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-700 dark:text-slate-200 bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 rounded-lg transition-colors mt-2"
        >
          <RefreshCw className="w-3.5 h-3.5" /> Try Again
        </button>
      )}
    </div>
  );
}

export function PermissionDeniedState({
  title = 'Permission Required',
  message = 'You do not have administrative permissions to view or edit automation workflows.',
}) {
  return (
    <div className="w-full max-w-md mx-auto my-16 p-8 bg-white dark:bg-slate-900 border border-amber-200 dark:border-amber-900/50 rounded-2xl shadow-sm text-center space-y-3">
      <div className="w-12 h-12 mx-auto rounded-full bg-amber-50 dark:bg-amber-950/60 flex items-center justify-center text-amber-500">
        <ShieldAlert className="w-6 h-6" />
      </div>
      <h3 className="text-base font-semibold text-slate-800 dark:text-slate-100">{title}</h3>
      <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">{message}</p>
    </div>
  );
}

export function EmptyWorkflowsState({ onCreateNew }) {
  return (
    <div className="w-full max-w-md mx-auto my-12 p-8 border-2 border-dashed border-slate-200 dark:border-slate-800 rounded-2xl text-center space-y-4">
      <div className="w-12 h-12 mx-auto rounded-xl bg-indigo-50 dark:bg-indigo-950/50 flex items-center justify-center text-indigo-500">
        <span className="text-2xl">⚡</span>
      </div>
      <div>
        <h3 className="text-sm font-semibold text-slate-800 dark:text-slate-100">No Automation Workflows Yet</h3>
        <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">
          Automate repetitive business processes across ERP modules, webhooks, and third-party APIs.
        </p>
      </div>
      {onCreateNew && (
        <button
          onClick={onCreateNew}
          className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-lg shadow-sm transition-all"
        >
          Create First Workflow
        </button>
      )}
    </div>
  );
}

export default {
  LoadingState,
  ErrorState,
  PermissionDeniedState,
  EmptyWorkflowsState,
};
