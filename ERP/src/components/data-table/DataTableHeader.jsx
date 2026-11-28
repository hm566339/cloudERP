import React, { useState, useEffect } from 'react';
import { createPortal } from 'react-dom';
import {
  Search,
  SlidersHorizontal,
  RotateCcw,
  RefreshCw,
  ChevronDown,
  ChevronUp,
  Download,
  Settings2,
  Check,
  X
} from 'lucide-react';
import DataTableFilters from './DataTableFilters';
import DataTableSearch from './DataTableSearch';
import ColumnVisibilityToggle from '../common/ColumnVisibilityToggle';
import { usePermission } from '../../hooks/usePermission';
import { useAuth } from '../../hooks/useAuth';
import { hasPermission } from '../../utils/moduleNormalization';

/**
 * Top toolbar for DataTable including search, quick filters, advanced filter toggle,
 * column visibility, export, reset, and refresh.
 *
 * Provides responsive dual layouts:
 * - Desktop (>= 640px): Standard enterprise horizontal toolbar
 * - Mobile (< 640px): Full-width search, dedicated filter row, and unified Tools menu
 */
export default function DataTableHeader({
  searchable = false,
  searchValue = '',
  searchPlaceholder = 'Search...',
  onSearchChange,
  searchAction,
  searchDebounceMs = 400,
  createOption,
  data = [],
  filters = [],
  filterValues = {},
  onFilterChange,
  onReset,
  hasAdvancedFilters = false,
  isAdvancedOpen = false,
  onToggleAdvanced,
  activeAdvancedCount = 0,
  onRefresh,
  isRefreshing = false,
  columns = [],
  visibleColumns,
  onVisibleColumnsChange,
  onExport,
  exportLabel = 'Export',
  headerActions,
  leftHeaderActions,
  selectable = false,
  selectedCount = 0,
  onClearSelection,
  bulkActions = [],
  selectedRows = [],
  permissionFeature,
  feature,
  module
}) {
  const { user } = useAuth();
  const tableFeature = permissionFeature || feature || module;
  const [mobileToolsOpen, setMobileToolsOpen] = useState(false);
  const [mobileColumnsOpen, setMobileColumnsOpen] = useState(false);

  // Close tools on Escape
  useEffect(() => {
    if (!mobileToolsOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') setMobileToolsOpen(false);
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [mobileToolsOpen]);

  const createPermFeature =
    createOption?.permission?.feature ||
    createOption?.permission?.module ||
    (typeof createOption?.permission === 'string' && createOption.permission.includes(':')
      ? createOption.permission.split(':')[0]
      : createOption?.permission || tableFeature);

  const createPermAction =
    createOption?.permission?.action ||
    (typeof createOption?.permission === 'string' && createOption.permission.includes(':')
      ? createOption.permission.split(':')[1]
      : 'CREATE');

  const canCreate = usePermission(createPermFeature, createPermAction);
  const effectiveCreateOption = (!createOption || (createPermFeature && !canCreate)) ? null : createOption;
  const effectiveSearchAction = (!searchAction || (tableFeature && !canCreate)) ? null : searchAction;

  const permittedBulkActions = React.useMemo(() => {
    if (!Array.isArray(bulkActions)) return [];
    return bulkActions.filter((action) => {
      if (!action) return false;
      if (action.permission) {
        return hasPermission(user?.permissions, action.permission, action.action);
      }
      const actionKey = String(action.key || action.id || action.action || '').toUpperCase();
      const actionLabel = String(action.label || '').toUpperCase();
      if (actionKey.includes('DELETE') || actionLabel.includes('DELETE') || action.action === 'DELETE') {
        const feat = action.feature || action.module || tableFeature;
        if (feat) {
          return hasPermission(user?.permissions, feat, 'DELETE');
        }
      }
      return true;
    });
  }, [bulkActions, user?.permissions, tableFeature]);

  const safeVisibleColumns = Array.isArray(visibleColumns) ? visibleColumns : columns.map(c => c.key || c.id);

  const toggleColumnVisibility = (colId) => {
    if (!onVisibleColumnsChange) return;
    const next = safeVisibleColumns.includes(colId)
      ? safeVisibleColumns.filter(id => id !== colId)
      : [...safeVisibleColumns, colId];
    onVisibleColumnsChange(next);
  };

  return (
    <div className="p-3 sm:p-4 border-b border-[var(--color-border)] dark:border-[#2A2F3D] bg-[var(--color-surface)] dark:bg-[#161922] space-y-3">
      {/* ── DESKTOP & TABLET TOOLBAR (>= sm, EXACT ORIGINAL) ── */}
      <div className="hidden sm:flex flex-wrap items-end justify-between gap-3">
        {/* Left Side: Search + Quick Basic Filters */}
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-3 flex-1 items-end">
          {searchable && (
            <DataTableSearch
              value={searchValue}
              onChange={onSearchChange}
              placeholder={searchPlaceholder}
              debounceMs={searchDebounceMs}
              createOption={effectiveCreateOption}
              searchAction={effectiveSearchAction}
              data={data}
            />
          )}

          <DataTableFilters
            filters={filters}
            filterValues={filterValues}
            onFilterChange={onFilterChange}
          />
        </div>

        {/* Right Side: Toolbar Action Buttons */}
        <div className="flex items-center gap-1.5 sm:gap-2 flex-wrap w-full sm:w-auto justify-start sm:justify-end shrink-0 pt-2 sm:pt-0">
          {/* Selected Count Indicator */}
          {selectable && selectedCount > 0 && (
            <div className="flex items-center gap-1.5 px-2.5 h-9 bg-[var(--color-primary)] text-white dark:bg-[#4C8DFF] dark:text-white rounded-lg text-[11px] font-medium shadow-2xs">
              <span className="font-semibold">{selectedCount}</span>
              <span>selected</span>
              {onClearSelection && (
                <button
                  type="button"
                  onClick={onClearSelection}
                  className="p-0.5 text-zinc-400 hover:text-white rounded transition-colors ml-0.5 cursor-pointer"
                  title="Clear selection"
                  aria-label="Clear selection"
                >
                  <X size={12} strokeWidth={2.5} />
                </button>
              )}
            </div>
          )}

          {/* Bulk Actions */}
          {selectable && selectedCount > 0 && permittedBulkActions && permittedBulkActions.length > 0 && (
            <div className="flex items-center gap-1.5">
              {permittedBulkActions.map((action) => (
                <button
                  key={action.key || action.id || action.label}
                  type="button"
                  onClick={() => action.onClick && action.onClick(selectedRows)}
                  disabled={action.disabled}
                  className={`h-9 px-3 text-[10.4px] font-semibold rounded-lg border transition-all flex items-center gap-1.5 active:scale-95 shadow-2xs cursor-pointer ${
                    action.className || 'bg-white border-zinc-200 text-zinc-700 hover:bg-zinc-50 dark:bg-[#1D212C] dark:border-[#2A2F3D] dark:text-[#E6E8EE] dark:hover:bg-[#222736]'
                  }`}
                  title={action.tooltip || action.label}
                >
                  {action.icon}
                  <span>{action.label}</span>
                </button>
              ))}
            </div>
          )}

          {/* Export Button */}
          {onExport && (
            <button
              type="button"
              onClick={onExport}
              className="h-9 px-3 text-[10.4px] font-semibold text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)] bg-[var(--color-surface)] dark:bg-[#1D212C] border border-[var(--color-border)] dark:border-[#2A2F3D] rounded-lg hover:bg-[var(--color-surface-2)] dark:text-[#E6E8EE] dark:hover:text-white dark:hover:bg-[#222736] transition-all flex items-center gap-1.5 active:scale-95 shadow-2xs cursor-pointer"
              title={exportLabel}
            >
              <Download size={14} />
              <span>
                {selectedCount > 0 ? `Export (${selectedCount})` : exportLabel}
              </span>
            </button>
          )}

          {leftHeaderActions}

          {/* Column Visibility Selector */}
          {columns && columns.length > 0 && onVisibleColumnsChange && (
            <ColumnVisibilityToggle
              allColumns={columns.map((col) => ({
                id: col.key || col.id,
                label: col.label || col.key || col.id
              }))}
              visibleColumns={visibleColumns || columns.map((c) => c.key || c.id)}
              setVisibleColumns={onVisibleColumnsChange}
            />
          )}

          {/* Reset Filters */}
          {onReset && (
            <button
              type="button"
              onClick={onReset}
              className="h-9 px-3 text-[10.4px] font-semibold text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)] bg-[var(--color-surface)] dark:bg-[#1D212C] border border-[var(--color-border)] dark:border-[#2A2F3D] rounded-lg hover:bg-[var(--color-surface-2)] dark:text-[#A0A6B5] dark:hover:text-[#E6E8EE] dark:hover:bg-[#222736] transition-all flex items-center gap-1.5 active:scale-95 shadow-2xs cursor-pointer"
              title="Reset all filters"
            >
              <RotateCcw size={14} />
              <span>Reset</span>
            </button>
          )}

          {/* Advanced Filters Toggle */}
          {hasAdvancedFilters && (
            <button
              type="button"
              onClick={onToggleAdvanced}
              className={`h-9 px-3 text-[10.4px] font-semibold rounded-lg border transition-all flex items-center gap-1.5 active:scale-95 cursor-pointer ${
                isAdvancedOpen || activeAdvancedCount > 0
                  ? 'bg-[var(--color-surface-2)] border-[var(--color-border)] text-[var(--color-text-primary)] shadow-xs dark:bg-[#222736] dark:border-[#4C8DFF]/50 dark:text-[#E6E8EE]'
                  : 'bg-[var(--color-surface)] border border-[var(--color-border)] text-[var(--color-text-secondary)] hover:bg-[var(--color-surface-2)] hover:text-[var(--color-text-primary)] shadow-2xs dark:bg-[#1D212C] dark:border-[#2A2F3D] dark:text-[#A0A6B5] dark:hover:text-[#E6E8EE] dark:hover:bg-[#222736]'
              }`}
            >
              <SlidersHorizontal size={14} />
              <span>Advanced Filters</span>
              {activeAdvancedCount > 0 && (
                <span className="w-5 h-5 rounded-full bg-[var(--color-primary)] text-white dark:bg-[#4C8DFF] text-[8.8px] flex items-center justify-center font-bold ml-0.5">
                  {activeAdvancedCount}
                </span>
              )}
              {isAdvancedOpen ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
            </button>
          )}

          {/* Refresh Button */}
          {onRefresh && (
            <button
              type="button"
              onClick={onRefresh}
              className="h-9 w-9 text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)] bg-[var(--color-surface)] dark:bg-[#1D212C] border border-[var(--color-border)] dark:border-[#2A2F3D] rounded-lg hover:bg-[var(--color-surface-2)] dark:text-[#A0A6B5] dark:hover:text-[#E6E8EE] dark:hover:bg-[#222736] flex items-center justify-center transition-all active:scale-95 shadow-2xs cursor-pointer"
              title="Refresh List"
            >
              <RefreshCw size={14} className={isRefreshing ? 'animate-spin' : ''} />
            </button>
          )}

          {headerActions}
        </div>
      </div>

      {/* ── MOBILE TOOLBAR (< sm screens) ── */}
      <div className="sm:hidden space-y-2.5">
        {/* Row 1: Full-Width Search Input */}
        {searchable && (
          <div className="w-full">
            <DataTableSearch
              value={searchValue}
              onChange={onSearchChange}
              placeholder={searchPlaceholder}
              debounceMs={searchDebounceMs}
              createOption={effectiveCreateOption}
              searchAction={effectiveSearchAction}
              data={data}
              className="w-full"
            />
          </div>
        )}

        {/* Row 2: Status & Quick Filters in Responsive Row */}
        {filters && filters.length > 0 && (
          <div className="w-full grid grid-cols-1 gap-2">
            <DataTableFilters
              filters={filters}
              filterValues={filterValues}
              onFilterChange={onFilterChange}
            />
          </div>
        )}

        {/* Row 3: Action Controls, Selection Pill, and Tools Menu */}
        <div className="flex items-center justify-between gap-2 pt-1 flex-wrap">
          {/* Left: Selection Pill or Advanced Filter Toggle */}
          <div className="flex items-center gap-1.5 flex-wrap">
            {selectable && selectedCount > 0 && (
              <div className="flex items-center gap-1.5 px-2.5 h-9 bg-[var(--color-primary)] text-white dark:bg-[#4C8DFF] rounded-lg text-xs font-semibold shadow-2xs">
                <span>{selectedCount} selected</span>
                {onClearSelection && (
                  <button
                    type="button"
                    onClick={onClearSelection}
                    className="p-0.5 text-white/80 hover:text-white rounded ml-0.5"
                    aria-label="Clear selection"
                  >
                    <X size={12} strokeWidth={2.5} />
                  </button>
                )}
              </div>
            )}

            {/* Mobile Bulk Actions */}
            {selectable && selectedCount > 0 && permittedBulkActions && permittedBulkActions.length > 0 && (
              <div className="flex items-center gap-1">
                {permittedBulkActions.map((action) => (
                  <button
                    key={action.key || action.id || action.label}
                    type="button"
                    onClick={() => action.onClick && action.onClick(selectedRows)}
                    disabled={action.disabled}
                    className="h-9 px-2.5 text-xs font-semibold rounded-lg border bg-white dark:bg-[#1D212C] border-zinc-200 dark:border-[#2A2F3D] text-zinc-700 dark:text-[#E6E8EE] flex items-center gap-1 shadow-2xs active:scale-95"
                  >
                    {action.icon}
                    <span>{action.label}</span>
                  </button>
                ))}
              </div>
            )}

            {/* Advanced Filters Button */}
            {hasAdvancedFilters && (
              <button
                type="button"
                onClick={onToggleAdvanced}
                className={`h-9 px-3 text-xs font-semibold rounded-lg border transition-all flex items-center gap-1.5 active:scale-95 cursor-pointer ${
                  isAdvancedOpen || activeAdvancedCount > 0
                    ? 'bg-[var(--color-surface-2)] border-[var(--color-border)] text-[var(--color-text-primary)] dark:bg-[#222736] dark:border-[#4C8DFF]/50 dark:text-[#E6E8EE]'
                    : 'bg-white dark:bg-[#1D212C] border-zinc-200 dark:border-[#2A2F3D] text-zinc-600 dark:text-[#A0A6B5]'
                }`}
              >
                <SlidersHorizontal size={14} />
                <span>Filters</span>
                {activeAdvancedCount > 0 && (
                  <span className="w-4 h-4 rounded-full bg-[var(--color-primary)] text-white dark:bg-[#4C8DFF] text-[9px] flex items-center justify-center font-bold">
                    {activeAdvancedCount}
                  </span>
                )}
              </button>
            )}
          </div>

          {/* Right: Compact Tools Menu & Header Actions */}
          <div className="flex items-center gap-1.5 ml-auto">
            {/* Unified Mobile Tools Button */}
            {(onExport || onReset || onRefresh || (columns && columns.length > 0 && onVisibleColumnsChange)) && (
              <button
                type="button"
                onClick={() => setMobileToolsOpen(true)}
                className="h-9 px-3 text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] bg-white dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg hover:bg-zinc-50 dark:hover:bg-[#222736] flex items-center gap-1.5 active:scale-95 shadow-2xs cursor-pointer"
                aria-label="Table tools and options"
              >
                <Settings2 size={14} />
                <span>Tools</span>
              </button>
            )}

            {/* Refresh Shortcut on Mobile */}
            {onRefresh && (
              <button
                type="button"
                onClick={onRefresh}
                className="h-9 w-9 text-zinc-600 dark:text-[#A0A6B5] bg-white dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg hover:bg-zinc-50 dark:hover:bg-[#222736] flex items-center justify-center active:scale-95 shadow-2xs cursor-pointer"
                title="Refresh List"
                aria-label="Refresh list"
              >
                <RefreshCw size={14} className={isRefreshing ? 'animate-spin' : ''} />
              </button>
            )}

            {/* Extra header actions (e.g. + Add button) */}
            {headerActions}
          </div>
        </div>
      </div>

      {/* ── MOBILE TOOLS BOTTOM SHEET MODAL ── */}
      {mobileToolsOpen && createPortal(
        <div className="fixed inset-0 z-[9999] flex flex-col justify-end">
          {/* Dimmed Backdrop */}
          <div
            className="fixed inset-0 bg-black/50 backdrop-blur-2xs transition-opacity animate-fade-in"
            onClick={() => {
              setMobileToolsOpen(false);
              setMobileColumnsOpen(false);
            }}
          />

          {/* Bottom Sheet Modal */}
          <div
            className="relative w-full bg-white dark:bg-[#161922] border-t border-zinc-200 dark:border-[#2A2F3D] rounded-t-2xl shadow-2xl safe-pb max-h-[85dvh] flex flex-col z-10 animate-slide-up"
            role="dialog"
            aria-modal="true"
            aria-label="Table tools and settings"
          >
            {/* Drag Handle */}
            <div className="w-12 h-1.5 bg-zinc-300 dark:bg-zinc-700 rounded-full mx-auto my-2.5 shrink-0" />

            {/* Sheet Header */}
            <div className="px-5 py-2.5 border-b border-zinc-100 dark:border-[#2A2F3D] flex items-center justify-between shrink-0">
              <h3 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5]">
                {mobileColumnsOpen ? 'Configure Columns' : 'Table Tools & Actions'}
              </h3>
              <button
                type="button"
                onClick={() => {
                  setMobileToolsOpen(false);
                  setMobileColumnsOpen(false);
                }}
                className="p-1.5 rounded-lg text-zinc-400 hover:text-zinc-700 dark:text-zinc-500 dark:hover:text-zinc-200 hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors"
                aria-label="Close tools"
              >
                <X size={18} />
              </button>
            </div>

            {/* Sheet Body */}
            <div className="p-4 overflow-y-auto touch-scroll space-y-2 flex-1">
              {!mobileColumnsOpen ? (
                <>
                  {/* Export Action */}
                  {onExport && (
                    <button
                      type="button"
                      onClick={() => {
                        setMobileToolsOpen(false);
                        onExport();
                      }}
                      className="w-full min-h-[44px] px-4 py-3 rounded-xl flex items-center justify-between bg-zinc-50/70 dark:bg-[#1D212C] hover:bg-zinc-100 dark:hover:bg-[#222736] border border-zinc-200/80 dark:border-[#2A2F3D] transition-colors active:scale-[0.98]"
                    >
                      <div className="flex items-center gap-3">
                        <div className="w-8 h-8 rounded-lg bg-emerald-50 dark:bg-emerald-950/40 text-emerald-600 dark:text-emerald-400 flex items-center justify-center shrink-0">
                          <Download size={16} />
                        </div>
                        <div className="text-left">
                          <p className="text-xs font-bold text-zinc-800 dark:text-[#E6E8EE]">
                            {exportLabel} {selectedCount > 0 ? `(${selectedCount} Selected)` : `All (${data.length})`}
                          </p>
                          <p className="text-[10px] text-zinc-400 dark:text-[#6B7184]">
                            Download records to CSV / Excel spreadsheet
                          </p>
                        </div>
                      </div>
                    </button>
                  )}

                  {/* Column Visibility Selector Option */}
                  {columns && columns.length > 0 && onVisibleColumnsChange && (
                    <button
                      type="button"
                      onClick={() => setMobileColumnsOpen(true)}
                      className="w-full min-h-[44px] px-4 py-3 rounded-xl flex items-center justify-between bg-zinc-50/70 dark:bg-[#1D212C] hover:bg-zinc-100 dark:hover:bg-[#222736] border border-zinc-200/80 dark:border-[#2A2F3D] transition-colors active:scale-[0.98]"
                    >
                      <div className="flex items-center gap-3">
                        <div className="w-8 h-8 rounded-lg bg-blue-50 dark:bg-blue-950/40 text-blue-600 dark:text-[#4C8DFF] flex items-center justify-center shrink-0">
                          <SlidersHorizontal size={16} />
                        </div>
                        <div className="text-left">
                          <p className="text-xs font-bold text-zinc-800 dark:text-[#E6E8EE]">
                            Column Visibility
                          </p>
                          <p className="text-[10px] text-zinc-400 dark:text-[#6B7184]">
                            {safeVisibleColumns.length} of {columns.length} columns active
                          </p>
                        </div>
                      </div>
                      <span className="text-xs text-zinc-400 font-semibold">Customize →</span>
                    </button>
                  )}

                  {/* Reset Filters Option */}
                  {onReset && (
                    <button
                      type="button"
                      onClick={() => {
                        setMobileToolsOpen(false);
                        onReset();
                      }}
                      className="w-full min-h-[44px] px-4 py-3 rounded-xl flex items-center justify-between bg-zinc-50/70 dark:bg-[#1D212C] hover:bg-zinc-100 dark:hover:bg-[#222736] border border-zinc-200/80 dark:border-[#2A2F3D] transition-colors active:scale-[0.98]"
                    >
                      <div className="flex items-center gap-3">
                        <div className="w-8 h-8 rounded-lg bg-amber-50 dark:bg-amber-950/40 text-amber-600 dark:text-[#F5B544] flex items-center justify-center shrink-0">
                          <RotateCcw size={16} />
                        </div>
                        <div className="text-left">
                          <p className="text-xs font-bold text-zinc-800 dark:text-[#E6E8EE]">
                            Reset All Filters
                          </p>
                          <p className="text-[10px] text-zinc-400 dark:text-[#6B7184]">
                            Clear search queries and return to default view
                          </p>
                        </div>
                      </div>
                    </button>
                  )}

                  {/* Refresh Table Option */}
                  {onRefresh && (
                    <button
                      type="button"
                      onClick={() => {
                        setMobileToolsOpen(false);
                        onRefresh();
                      }}
                      className="w-full min-h-[44px] px-4 py-3 rounded-xl flex items-center justify-between bg-zinc-50/70 dark:bg-[#1D212C] hover:bg-zinc-100 dark:hover:bg-[#222736] border border-zinc-200/80 dark:border-[#2A2F3D] transition-colors active:scale-[0.98]"
                    >
                      <div className="flex items-center gap-3">
                        <div className="w-8 h-8 rounded-lg bg-zinc-100 dark:bg-[#161922] text-zinc-700 dark:text-[#E6E8EE] flex items-center justify-center shrink-0">
                          <RefreshCw size={16} className={isRefreshing ? 'animate-spin' : ''} />
                        </div>
                        <div className="text-left">
                          <p className="text-xs font-bold text-zinc-800 dark:text-[#E6E8EE]">
                            Refresh Data
                          </p>
                          <p className="text-[10px] text-zinc-400 dark:text-[#6B7184]">
                            Fetch the newest records from the server
                          </p>
                        </div>
                      </div>
                    </button>
                  )}
                </>
              ) : (
                /* Sub-view: Column Visibility Checklist */
                <div className="space-y-1">
                  <div className="flex items-center justify-between pb-2 mb-1 border-b border-zinc-100 dark:border-[#2A2F3D]">
                    <button
                      type="button"
                      onClick={() => setMobileColumnsOpen(false)}
                      className="text-xs font-bold text-primary dark:text-[#4C8DFF]"
                    >
                      ← Back to Tools
                    </button>
                    <span className="text-[10px] text-zinc-400">
                      Tap to show/hide
                    </span>
                  </div>

                  {columns.map((col, idx) => {
                    const colKey = col.key || col.id;
                    const isVisible = safeVisibleColumns.includes(colKey);
                    const label = col.label || col.header || colKey || `Column ${idx + 1}`;

                    return (
                      <button
                        key={colKey}
                        type="button"
                        onClick={() => toggleColumnVisibility(colKey)}
                        className="w-full min-h-[42px] px-3.5 py-2 rounded-xl flex items-center justify-between hover:bg-zinc-50 dark:hover:bg-[#1D212C] transition-colors text-left"
                      >
                        <span className="text-xs font-medium text-zinc-800 dark:text-[#E6E8EE]">
                          {label}
                        </span>
                        <div className={`w-5 h-5 rounded-md border flex items-center justify-center transition-colors ${
                          isVisible
                            ? 'bg-zinc-900 dark:bg-[#4C8DFF] border-zinc-900 dark:border-[#4C8DFF]'
                            : 'border-zinc-300 dark:border-[#2A2F3D] bg-white dark:bg-[#161922]'
                        }`}>
                          {isVisible && <Check size={13} className="text-white stroke-[3]" />}
                        </div>
                      </button>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Cancel / Done Button */}
            <div className="p-3 border-t border-zinc-100 dark:border-[#2A2F3D] shrink-0">
              <button
                type="button"
                onClick={() => {
                  setMobileToolsOpen(false);
                  setMobileColumnsOpen(false);
                }}
                className="w-full h-11 rounded-xl bg-zinc-100 dark:bg-[#1D212C] text-zinc-700 dark:text-[#E6E8EE] font-semibold text-xs hover:bg-zinc-200 dark:hover:bg-[#222736] active:scale-[0.98] transition-all"
              >
                {mobileColumnsOpen ? 'Done' : 'Close'}
              </button>
            </div>
          </div>
        </div>,
        document.body
      )}
    </div>
  );
}
