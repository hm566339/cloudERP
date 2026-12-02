import React from 'react';
import {
  Play,
  Zap,
  Clock,
  Webhook,
  Trash2,
  ArrowRight,
  Shield,
  Power,
  Edit3,
  History,
  Folder,
} from 'lucide-react';
import WorkflowStatusBadge from '../common/WorkflowStatusBadge.jsx';
import { WORKFLOW_STATUSES } from '../../constants/nodeTypes.js';

export function getTriggerIcon(type) {
  switch (type) {
    case 'WEBHOOK':
      return <Webhook className="w-3.5 h-3.5 text-zinc-600 dark:text-[#A0A6B5]" />;
    case 'SCHEDULE':
      return <Clock className="w-3.5 h-3.5 text-sky-600 dark:text-sky-400" />;
    case 'MANUAL':
      return <Play className="w-3.5 h-3.5 text-zinc-500 dark:text-[#A0A6B5]" />;
    case 'ERP_EVENT':
    default:
      return <Zap className="w-3.5 h-3.5 text-amber-600 dark:text-amber-400" />;
  }
}

export function WorkflowTemplateCard({
  workflow,
  currentFolder = 'General',
  availableFolders = [],
  onOpen,
  onToggleActive,
  onDelete,
  onViewLogs,
  onMoveToFolder,
}) {
  if (!workflow) return null;

  const isSystemDefault = Boolean(
    workflow.systemDefault || workflow.sourceTemplateId || workflow.templateKey
  );
  const canToggle =
    workflow.publishedVersion != null && workflow.status !== WORKFLOW_STATUSES.ARCHIVED;
  const updatedLabel = new Date(
    workflow.updatedAt || workflow.createdAt || Date.now()
  ).toLocaleDateString();

  return (
    <div
      role="button"
      tabIndex={0}
      onClick={() => onOpen?.(workflow)}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          onOpen?.(workflow);
        }
      }}
      className="group p-5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-xl shadow-2xs hover:shadow-md hover:border-zinc-300 dark:hover:border-[#3A4154] transition-all cursor-pointer flex flex-col justify-between min-w-0"
    >
      <div className="space-y-3 min-w-0">
        {/* Card Header: 2-line title wrapping + non-shrinking badges */}
        <div className="flex items-start justify-between gap-2.5 min-w-0">
          <div className="flex items-start gap-2.5 min-w-0 flex-1">
            <div className="p-2 rounded-lg bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] shrink-0 mt-0.5">
              {getTriggerIcon(workflow.triggerType)}
            </div>
            <h3
              title={workflow.name}
              className="font-semibold text-sm leading-snug text-zinc-900 dark:text-[#E6E8EE] group-hover:text-[var(--color-primary)] transition-colors line-clamp-2 min-w-0"
            >
              {workflow.name}
            </h3>
          </div>

          <div className="flex items-center gap-1.5 shrink-0 flex-wrap justify-end">
            {isSystemDefault && (
              <span
                className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-semibold bg-zinc-100 text-zinc-700 dark:bg-[#222736] dark:text-[#A0A6B5] border border-zinc-200 dark:border-[#2A2F3D] shrink-0 whitespace-nowrap"
                title="Cloned from SystemAdmin Default Workflow Template — you can customize or toggle it for your company without changing the global master."
              >
                <Shield className="w-2.5 h-2.5 shrink-0" />
                System Default
              </span>
            )}
            <span className="shrink-0">
              <WorkflowStatusBadge status={workflow.status} size="xs" />
            </span>
          </div>
        </div>

        {/* Description with proper line-height so 2 lines never clip */}
        <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] leading-relaxed line-clamp-2 min-h-[2.25rem]">
          {workflow.description || 'No description provided.'}
        </p>

        {/* Trigger & Version Metadata + Full-Width-Safe Folder Selector */}
        <div className="flex items-center justify-between flex-wrap gap-2 pt-1 text-[11px] text-zinc-500 dark:text-[#A0A6B5]">
          <div className="flex items-center flex-wrap gap-2">
            <span className="font-mono bg-zinc-100 dark:bg-[#1D212C] border border-zinc-200/80 dark:border-[#2A2F3D] px-1.5 py-0.5 rounded text-zinc-700 dark:text-[#E6E8EE]">
              {workflow.triggerType || 'ERP_EVENT'}
            </span>
            <span aria-hidden="true">•</span>
            <span>
              {workflow.publishedVersion ? `Version ${workflow.publishedVersion}` : 'Unpublished Draft'}
            </span>
          </div>

          {onMoveToFolder && availableFolders.length > 0 && (
            <div className="relative inline-flex items-center shrink-0">
              <Folder className="w-3.5 h-3.5 text-zinc-400 dark:text-[#6B7184] absolute left-2 pointer-events-none" />
              <select
                value={currentFolder}
                onClick={(e) => e.stopPropagation()}
                onChange={(e) => {
                  e.stopPropagation();
                  onMoveToFolder(workflow.id, e.target.value);
                }}
                aria-label={`Move ${workflow.name} to folder`}
                title="Move workflow to folder"
                className="h-7 min-w-[135px] pl-7 pr-6 text-[11px] font-medium bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-zinc-700 dark:text-[#E6E8EE] hover:border-zinc-300 dark:hover:border-[#3A4154] focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/20 cursor-pointer"
              >
                {availableFolders.map((f) => (
                  <option key={f} value={f}>
                    {f}
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>
      </div>

      {/* Card Footer */}
      <div className="pt-3.5 mt-4 border-t border-zinc-100 dark:border-[#2A2F3D] flex items-center justify-between gap-2 text-xs text-zinc-500 dark:text-[#A0A6B5]">
        <span className="truncate">Updated {updatedLabel}</span>

        <div className="flex items-center gap-1 shrink-0 opacity-100 sm:opacity-0 sm:group-hover:opacity-100 sm:group-focus-within:opacity-100 transition-opacity">
          {canToggle && (
            <button
              type="button"
              onClick={(e) => onToggleActive?.(workflow, e)}
              className="p-1.5 text-zinc-500 hover:text-zinc-900 dark:text-[#A0A6B5] dark:hover:text-white rounded-md hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors cursor-pointer"
              title={workflow.status === WORKFLOW_STATUSES.ACTIVE ? 'Pause Workflow' : 'Activate Workflow'}
              aria-label={workflow.status === WORKFLOW_STATUSES.ACTIVE ? 'Pause Workflow' : 'Activate Workflow'}
            >
              <Power className="w-3.5 h-3.5" />
            </button>
          )}
          {onViewLogs && (
            <button
              type="button"
              onClick={(e) => onViewLogs?.(workflow, e)}
              className="p-1.5 text-zinc-500 hover:text-zinc-900 dark:text-[#A0A6B5] dark:hover:text-white rounded-md hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors cursor-pointer"
              title="Execution Logs"
              aria-label="Execution Logs"
            >
              <History className="w-3.5 h-3.5" />
            </button>
          )}
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              onOpen?.(workflow);
            }}
            className="p-1.5 text-zinc-500 hover:text-zinc-900 dark:text-[#A0A6B5] dark:hover:text-white rounded-md hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors cursor-pointer"
            title="Edit Workflow"
            aria-label="Edit Workflow"
          >
            <Edit3 className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            onClick={(e) => onDelete?.(workflow.id, workflow.name, e)}
            className="p-1.5 text-zinc-500 hover:text-rose-600 dark:text-[#A0A6B5] dark:hover:text-rose-400 rounded-md hover:bg-rose-50 dark:hover:bg-rose-950/40 transition-colors cursor-pointer"
            title="Delete Workflow"
            aria-label="Delete Workflow"
          >
            <Trash2 className="w-3.5 h-3.5" />
          </button>
          <span className="text-zinc-800 dark:text-[#E6E8EE] flex items-center font-medium pl-1">
            Open <ArrowRight className="w-3 h-3 ml-0.5" />
          </span>
        </div>
      </div>
    </div>
  );
}

export default WorkflowTemplateCard;
