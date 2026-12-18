import React from 'react';
import { Trash2, ArrowLeft, ChevronRight, FolderOpen, Plus } from 'lucide-react';
import { isDeletableCustomFolder } from '../../utils/workflowFolders.js';
import WorkflowTemplateCard from './WorkflowTemplateCard.jsx';

/**
 * Classic Windows "This PC" / File Explorer style folder icon SVG.
 */
export function ExplorerFolderIcon({ isEmpty = false }) {
  return (
    <svg
      viewBox="0 0 64 52"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className="w-16 h-14 drop-shadow-xs transition-transform duration-150 group-hover:scale-105"
      aria-hidden="true"
    >
      {/* Folder back tab */}
      <path
        d="M4 8C4 5.79086 5.79086 4 8 4H22.3431C23.404 4 24.4214 4.42143 25.1716 5.17157L28.8284 8.82843C29.5786 9.57857 30.596 10 31.6569 10H56C58.2091 10 60 11.7909 60 14V44C60 46.2091 58.2091 48 56 48H8C5.79086 48 4 46.2091 4 44V8Z"
        fill="#E5A91A"
      />
      {/* Paper peek inside non-empty folders */}
      {!isEmpty && (
        <rect
          x="10"
          y="13"
          width="44"
          height="10"
          rx="2"
          fill="#FFFFFF"
          fillOpacity="0.92"
        />
      )}
      {/* Folder front flap */}
      <path
        d="M4 17C4 15.3431 5.34315 14 7 14H57C58.6569 14 60 15.3431 60 17V44C60 46.2091 58.2091 48 56 48H8C5.79086 48 4 46.2091 4 44V17Z"
        fill="url(#erpFolderGrad)"
      />
      <defs>
        <linearGradient id="erpFolderGrad" x1="32" y1="14" x2="32" y2="48" gradientUnits="userSpaceOnUse">
          <stop stopColor="#FCD34D" />
          <stop offset="1" stopColor="#F59E0B" />
        </linearGradient>
      </defs>
    </svg>
  );
}

/**
 * Explorer-style grid of folders ("This PC" view) and opened folder contents view.
 */
export function WorkflowFolderGrid({
  folderGroups = [],
  openedFolder = null,
  availableFolders = [],
  onOpenFolder,
  onCloseFolder,
  onDeleteFolder,
  onCreateInFolder,
  onOpenWorkflow,
  onToggleActive,
  onDeleteWorkflow,
  onViewLogs,
  onMoveToFolder,
}) {
  if (openedFolder) {
    const activeGroup = folderGroups.find((g) => g.folder === openedFolder);
    const folderWorkflows = activeGroup?.workflows || [];
    const canDelete = Boolean(onDeleteFolder) && isDeletableCustomFolder(openedFolder);

    return (
      <section
        aria-label={`${openedFolder} folder contents`}
        className="flex-1 flex flex-col bg-white/80 dark:bg-[#161922]/70 border border-zinc-200 dark:border-[#2A2F3D] rounded-xl overflow-hidden"
      >
        {/* Explorer Breadcrumb Header */}
        <div className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 bg-zinc-50/90 dark:bg-[#1D212C]/90 border-b border-zinc-200 dark:border-[#2A2F3D]">
          <div className="flex items-center gap-2 min-w-0">
            <button
              type="button"
              onClick={onCloseFolder}
              className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-medium text-zinc-700 dark:text-[#E6E8EE] bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors cursor-pointer shrink-0"
            >
              <ArrowLeft className="w-3.5 h-3.5" />
              <span>Back</span>
            </button>

            <nav aria-label="Folder breadcrumb" className="flex items-center gap-1.5 text-xs min-w-0">
              <button
                type="button"
                onClick={onCloseFolder}
                className="text-zinc-500 dark:text-[#A0A6B5] hover:text-zinc-900 dark:hover:text-white font-medium cursor-pointer truncate"
              >
                All Folders
              </button>
              <ChevronRight className="w-3.5 h-3.5 text-zinc-400 dark:text-[#6B7184] shrink-0" />
              <span className="inline-flex items-center gap-1.5 font-semibold text-zinc-900 dark:text-[#E6E8EE] truncate">
                <FolderOpen className="w-4 h-4 text-amber-500 shrink-0" />
                <span className="truncate">{openedFolder}</span>
              </span>
              <span className="inline-flex items-center justify-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-zinc-200/70 text-zinc-700 dark:bg-[#2A2F3D] dark:text-[#E6E8EE] shrink-0">
                {folderWorkflows.length}
              </span>
            </nav>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            {onCreateInFolder && (
              <button
                type="button"
                onClick={() => onCreateInFolder(openedFolder)}
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-medium text-zinc-700 dark:text-[#E6E8EE] bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors cursor-pointer"
              >
                <Plus className="w-3.5 h-3.5" />
                <span>New in Folder</span>
              </button>
            )}
            {canDelete && (
              <button
                type="button"
                onClick={() => onDeleteFolder(openedFolder)}
                title={`Delete folder "${openedFolder}"`}
                aria-label={`Delete folder ${openedFolder}`}
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-medium text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 transition-colors cursor-pointer"
              >
                <Trash2 className="w-3.5 h-3.5" />
                <span>Delete Folder</span>
              </button>
            )}
          </div>
        </div>

        {/* Folder Contents */}
        {folderWorkflows.length === 0 ? (
          <div className="py-14 px-6 text-center space-y-3">
            <div className="flex justify-center">
              <ExplorerFolderIcon isEmpty />
            </div>
            <h3 className="text-sm font-semibold text-zinc-900 dark:text-[#E6E8EE]">
              This folder is empty
            </h3>
            <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] max-w-sm mx-auto">
              Create a new workflow inside &ldquo;{openedFolder}&rdquo; or move an existing workflow here using its folder selector.
            </p>
            {onCreateInFolder && (
              <button
                type="button"
                onClick={() => onCreateInFolder(openedFolder)}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium bg-zinc-900 text-white dark:bg-[#4C8DFF] dark:text-white hover:opacity-90 transition-opacity cursor-pointer"
              >
                <Plus className="w-3.5 h-3.5" />
                <span>Create Workflow Here</span>
              </button>
            )}
          </div>
        ) : (
          <div className="p-4 grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
            {folderWorkflows.map((wf) => (
              <WorkflowTemplateCard
                key={wf.id}
                workflow={wf}
                currentFolder={openedFolder}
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

  return (
    <div
      aria-label="Workflow folders explorer grid"
      className="flex-1 flex flex-col bg-white/70 dark:bg-[#161922]/60 border border-zinc-200 dark:border-[#2A2F3D] rounded-xl p-5"
    >
      <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6 gap-3">
        {folderGroups.map(({ folder, workflows }) => {
          const canDelete = Boolean(onDeleteFolder) && isDeletableCustomFolder(folder);
          const count = workflows.length;
          return (
            <div
              key={folder}
              role="button"
              tabIndex={0}
              onClick={() => onOpenFolder?.(folder)}
              onKeyDown={(e) => {
                if (e.key === 'Enter' || e.key === ' ') {
                  e.preventDefault();
                  onOpenFolder?.(folder);
                }
              }}
              aria-label={`Open ${folder} folder (${count} ${count === 1 ? 'workflow' : 'workflows'})`}
              className="group relative flex flex-col items-center p-4 rounded-xl border border-transparent hover:border-zinc-200 dark:hover:border-[#2A2F3D] hover:bg-zinc-50/90 dark:hover:bg-[#1D212C] hover:shadow-xs transition-colors cursor-pointer select-none focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/30"
            >
              {canDelete && (
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onDeleteFolder(folder);
                  }}
                  title={`Delete folder "${folder}"`}
                  aria-label={`Delete folder ${folder}`}
                  className="absolute top-2 right-2 p-1.5 rounded-lg text-zinc-400 dark:text-[#6B7184] hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 opacity-0 group-hover:opacity-100 focus:opacity-100 transition-opacity cursor-pointer"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              )}

              <ExplorerFolderIcon isEmpty={count === 0} />

              <span className="mt-2.5 text-xs font-semibold text-zinc-900 dark:text-[#E6E8EE] text-center leading-snug line-clamp-2 break-words w-full">
                {folder}
              </span>
              <span className="mt-0.5 text-[11px] font-medium text-zinc-500 dark:text-[#A0A6B5]">
                {count} {count === 1 ? 'workflow' : 'workflows'}
              </span>
            </div>
          );
        })}
      </div>
    </div>
  );
}

export default WorkflowFolderGrid;
