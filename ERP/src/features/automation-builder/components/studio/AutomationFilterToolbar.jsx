import React from 'react';
import { Search } from 'lucide-react';

export const AUTOMATION_STATUS_FILTERS = ['ALL', 'ACTIVE', 'DRAFT', 'INACTIVE'];

export function AutomationFilterToolbar({
  searchQuery = '',
  onSearchChange,
  selectedStatus = 'ALL',
  onStatusChange,
  statuses = AUTOMATION_STATUS_FILTERS,
}) {
  return (
    <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3 bg-white dark:bg-[#161922] px-3.5 py-2.5 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] shadow-2xs">
      <div className="relative flex-1 max-w-md min-w-0">
        <Search className="w-4 h-4 text-zinc-400 dark:text-[#6B7184] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
        <input
          type="text"
          placeholder="Search by workflow name..."
          value={searchQuery}
          onChange={(e) => onSearchChange?.(e.target.value)}
          aria-label="Search workflows by name"
          className="w-full h-9 pl-9 pr-3 text-xs bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-zinc-900 dark:text-[#E6E8EE] placeholder:text-zinc-400 dark:placeholder:text-[#6B7184] focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/20 focus:border-[var(--color-primary)] transition-colors"
        />
      </div>

      <div
        className="flex items-center gap-1 bg-zinc-100 dark:bg-[#1D212C] p-1 rounded-lg border border-zinc-200/70 dark:border-[#2A2F3D] self-start sm:self-auto overflow-x-auto max-w-full"
        role="tablist"
        aria-label="Filter workflows by status"
      >
        {statuses.map((st) => {
          const isSelected = selectedStatus === st;
          return (
            <button
              key={st}
              type="button"
              role="tab"
              aria-selected={isSelected}
              onClick={() => onStatusChange?.(st)}
              className={`px-3 py-1 text-xs font-medium rounded-md transition-all whitespace-nowrap cursor-pointer ${
                isSelected
                  ? 'bg-white dark:bg-[#2A2F3D] text-zinc-900 dark:text-white shadow-2xs border border-zinc-200/80 dark:border-[#3A4154]'
                  : 'text-zinc-500 hover:text-zinc-900 dark:text-[#A0A6B5] dark:hover:text-white border border-transparent'
              }`}
            >
              {st}
            </button>
          );
        })}
      </div>
    </div>
  );
}

export default AutomationFilterToolbar;
