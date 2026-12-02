import React from 'react';
import { ChevronDown, ChevronRight, Folder, FolderOpen, Trash2 } from 'lucide-react';
import WorkflowTemplateCard from './WorkflowTemplateCard.jsx';
import { isDeletableCustomFolder } from '../../utils/workflowFolders.js';

export function WorkflowFolderSection({
  folder,
  workflows = [],
  isCollapsed = false,
  onToggleCollapse,
  onDeleteFolder,
  availableFolders = [],
  onOpenWorkflow,
  onToggleActive,
  onDeleteWorkflow,
  onViewLogs,
  onMoveToFolder,
}) {
  const canDelete = Boolean(onDeleteFolder) && isDeletableCustomFolder(folder);

  return (
    <section
      aria-label={`${folder} workflows folder`}
      className="bg-white/70 dark:bg-[#161922]/60 border border-zinc-200 dark:border-[#2A2F3D] rounded-xl overflow-hidden"
    >
      <div className="w-full flex items-center justify-between gap-3 px-4 py-3 bg-zinc-50/80 dark:bg-[#1D212C]/80 border-b border-zinc-200/80 dark:border-[#2A2F3D]">
        <button
          type="button"
          onClick={() => onToggleCollapse?.(folder)}
          aria-expanded={!isCollapsed}
          className="flex items-center gap-2.5 min-w-0 flex-1 text-left cursor-pointer group"
        >
          {isCollapsed ? (
            <ChevronRight className="w-4 h-4 text-zinc-500 dark:text-[#A0A6B5] shrink-0" />
          ) : (
            <ChevronDown className="w-4 h-4 text-zinc-500 dark:text-[#A0A6B5] shrink-0" />
          )}
          {isCollapsed ? (
            <Folder className="w-4 h-4 text-zinc-600 dark:text-[#A0A6B5] shrink-0" />
          ) : (
            <FolderOpen className="w-4 h-4 text-[var(--color-primary)] shrink-0" />
          )}
          <h2 className="text-sm font-semibold text-zinc-900 dark:text-[#E6E8EE] group-hover:text-[var(--color-primary)] transition-colors truncate">
            {folder}
          </h2>
          <span className="inline-flex items-center justify-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-zinc-200/70 text-zinc-700 dark:bg-[#2A2F3D] dark:text-[#E6E8EE] shrink-0">
            {workflows.length}
          </span>
        </button>

        <div className="flex items-center gap-2 shrink-0">
          {canDelete && (
            <button
              type="button"
              onClick={() => onDeleteFolder(folder)}
              title={`Delete folder "${folder}"`}
              aria-label={`Delete folder ${folder}`}
              className="inline-flex items-center gap-1 px-2 py-1 rounded-md text-[11px] font-medium text-zinc-500 dark:text-[#A0A6B5] hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 transition-colors cursor-pointer"
            >
              <Trash2 className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">Delete Folder</span>
            </button>
          )}
          <button
            type="button"
            onClick={() => onToggleCollapse?.(folder)}
            className="px-2 py-1 rounded-md text-[11px] font-medium text-zinc-500 dark:text-[#A0A6B5] hover:text-zinc-900 dark:hover:text-white hover:bg-zinc-200/50 dark:hover:bg-[#222736] transition-colors cursor-pointer"
          >
            {isCollapsed ? 'Expand' : 'Collapse'}
          </button>
        </div>
      </div>

      {!isCollapsed && (
        <div className="p-4 grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {workflows.map((wf) => (
            <WorkflowTemplateCard
              key={wf.id}
              workflow={wf}
              currentFolder={folder}
              availableFolders={availableFolders}
              onOpen={onOpenWorkflow}
              onToggleActive={onToggleActive}
              onDelete={onDeleteWorkflow}
              onViewLogs={onViewLogs}
              onMoveToFolder={onMoveToFolder}
            />
          ))}
        </div>
      )}
    </section>
  );
}

export default WorkflowFolderSection;
