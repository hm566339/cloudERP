import React from 'react';
import SortableHeader from '../common/SortableHeader';
import DataTableRow from './DataTableRow';
import DataTableLoading from './DataTableLoading';
import DataTableEmptyState from './DataTableEmptyState';
import DataTableActionMenu from './DataTableActionMenu';
import { getSerialNumber } from '../../utils/serialNumberHelper';

/**
 * Core table body component: renders table, thead with sortable headers,
 * and tbody with skeleton loading, empty state, or DataTableRow list.
 */
export default function DataTableBody({
  columns = [],
  data = [],
  loading = false,
  skeletonRows = 8,
  emptyMessage = 'No records found',
  emptyDescription,
  onReset,
  sort,
  onSortChange,
  showIndex = true,
  pageIndexOffset = 0,
  rowActions = [],
  selectable = false,
  selectedRows = [],
  onSelectRow,
  onSelectAll,
  expandedRowId,
  onToggleExpand,
  renderExpandedRow,
  rowKey = 'id',
  onRowClick,
  rowClassName,
  tableClassName = '',
  permissionFeature
}) {
  const selectAllRef = React.useRef(null);

  const getRowKey = (row, index) => {
    if (typeof rowKey === 'function') return rowKey(row, index);
    if (rowKey && row[rowKey] !== undefined) return row[rowKey];
    if (row.id !== undefined) return row.id;
    if (row._id !== undefined) return row._id;
    return index;
  };

  const currentPageKeys = React.useMemo(() => {
    return (data || []).map((row, idx) => getRowKey(row, idx));
  }, [data, rowKey]);

  const allSelected = React.useMemo(() => {
    if (!currentPageKeys.length) return false;
    return currentPageKeys.every((k) => selectedRows.includes(k));
  }, [currentPageKeys, selectedRows]);

  const someSelected = React.useMemo(() => {
    if (allSelected || !currentPageKeys.length) return false;
    return currentPageKeys.some((k) => selectedRows.includes(k));
  }, [allSelected, currentPageKeys, selectedRows]);

  React.useEffect(() => {
    if (selectAllRef.current) {
      selectAllRef.current.indeterminate = someSelected;
    }
  }, [someSelected]);

  const handleToggleSelectAll = (e) => {
    e.stopPropagation();
    if (onSelectAll) {
      onSelectAll(!allSelected && !someSelected, currentPageKeys);
    }
  };

  const hasRowActions = Boolean(
    typeof rowActions === 'function' ||
    (Array.isArray(rowActions) && rowActions.length > 0)
  );

  const totalColSpan = columns.length + (showIndex ? 1 : 0) + (hasRowActions ? 1 : 0) + (selectable ? 1 : 0);

  const handleSort = (field) => {
    if (!onSortChange) return;

    let nextDirection = 'asc';
    if (sort && sort.key === field) {
      if (sort.direction === 'asc') {
        nextDirection = 'desc';
      } else if (sort.direction === 'desc') {
        nextDirection = null; // reset to none
      }
    }

    onSortChange({
      key: nextDirection ? field : null,
      direction: nextDirection
    });
  };

  return (
    <div className={`flex-1 overflow-auto min-h-0 min-w-0 custom-scrollbar ${tableClassName}`}>
      <table className="w-full text-left text-sm whitespace-nowrap" aria-label="Data table">
        <thead className="bg-[var(--color-table-header)] dark:bg-[#161922] border-b border-[var(--color-border)] dark:border-[#2A2F3D] text-[var(--color-text-primary)] dark:text-[#A0A6B5] font-semibold sticky top-0 z-20">
          <tr>
            {/* Selection Checkbox Header */}
            {selectable && (
              <th scope="col" className="px-4 py-3 w-10 text-center select-none">
                <div className="flex items-center justify-center">
                  <input
                    ref={selectAllRef}
                    type="checkbox"
                    checked={allSelected}
                    onChange={handleToggleSelectAll}
                    onClick={(e) => e.stopPropagation()}
                    className="w-4 h-4 rounded border-zinc-300 dark:border-[#2A2F3D] text-zinc-900 dark:text-[#4C8DFF] accent-zinc-900 dark:accent-[#4C8DFF] focus:ring-zinc-900/20 dark:focus:ring-[#4C8DFF]/20 focus:ring-offset-0 transition-colors cursor-pointer"
                    aria-label="Select all visible rows"
                  />
                </div>
              </th>
            )}

            {/* Index Header */}
            {showIndex && (
              <th scope="col" className="px-4 py-3 w-12 text-center text-xs font-semibold text-zinc-600 dark:text-[#A0A6B5] uppercase tracking-wider select-none">
                #
              </th>
            )}

            {/* Dynamic Column Headers */}
            {columns.map((col) => {
              const colKey = col.key || col.id;
              const sortKey = col.sortKey || colKey;
              const isSortable = Boolean(col.sortable && onSortChange);

              const alignClass =
                col.align === 'right'
                  ? 'text-right'
                  : col.align === 'center'
                  ? 'text-center'
                  : 'text-left';

              if (isSortable) {
                return (
                  <SortableHeader
                    key={colKey}
                    field={sortKey}
                    sortBy={sort?.key}
                    sortOrder={sort?.direction}
                    onSort={handleSort}
                    align={col.align}
                    width={col.width}
                    className={`p-4 text-xs font-semibold uppercase tracking-wider text-zinc-600 dark:text-[#A0A6B5] ${col.headerClassName || ''}`}
                    label={col.label || col.header || colKey}
                  />
                );
              }

              return (
                <th
                  scope="col"
                  key={colKey}
                  style={col.width ? { width: col.width, minWidth: col.width } : undefined}
                  className={`p-4 text-xs font-semibold uppercase tracking-wider text-zinc-600 dark:text-[#A0A6B5] select-none ${alignClass} ${col.headerClassName || ''}`}
                >
                  {col.label || col.header || colKey}
                </th>
              );
            })}

            {/* Actions Header */}
            {hasRowActions && (
              <th scope="col" className="p-4 text-right sticky right-0 bg-[var(--color-table-header)] dark:bg-[#161922] z-30 shadow-[-10px_0_15px_-3px_rgba(0,0,0,0.05)] text-xs font-semibold uppercase tracking-wider text-[var(--color-text-primary)] dark:text-[#A0A6B5] select-none">
                Actions
              </th>
            )}
          </tr>
        </thead>

        <tbody className="divide-y divide-zinc-100 dark:divide-[#2A2F3D]/60">
          {loading ? (
            <DataTableLoading columnCount={totalColSpan} rowCount={skeletonRows} />
          ) : !data || data.length === 0 ? (
            <DataTableEmptyState
              colSpan={totalColSpan}
              message={emptyMessage}
              description={emptyDescription}
              onReset={onReset}
            />
          ) : (
            data.map((row, index) => {
              const key = typeof rowKey === 'function' ? rowKey(row, index) : row[rowKey] || index;
              const isExpanded = expandedRowId !== undefined && expandedRowId !== null
                ? expandedRowId === key || expandedRowId === row.id
                : false;

              return (
                <DataTableRow
                  key={key}
                  row={row}
                  index={index}
                  rowIndex={getSerialNumber({ offset: pageIndexOffset, rowIndex: index })}
                  columns={columns}
                  rowActions={rowActions}
                  showIndex={showIndex}
                  selectable={selectable}
                  isSelected={selectedRows.includes(key)}
                  onSelectRow={(e) => onSelectRow && onSelectRow(key, row, e)}
                  isExpanded={isExpanded}
                  onToggleExpand={() => onToggleExpand && onToggleExpand(key, row)}
                  renderExpandedRow={renderExpandedRow}
                  onRowClick={onRowClick}
                  rowClassName={rowClassName}
                  permissionFeature={permissionFeature}
                />
              );
            })
          )}
        </tbody>
      </table>

      {/* ── MOBILE CARD-BASED VIEW (< md screens) ── */}
      <div className="md:hidden divide-y divide-[var(--color-border)] dark:divide-[#2A2F3D]/60 bg-[var(--color-surface)] dark:bg-[#161922] p-3 space-y-3">
        {loading ? (
          Array.from({ length: Math.min(skeletonRows, 4) }).map((_, i) => (
            <div key={i} className="p-4 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#1D212C] animate-pulse space-y-3">
              <div className="h-4 bg-zinc-200 dark:bg-zinc-800 rounded w-1/3"></div>
              <div className="grid grid-cols-2 gap-2">
                <div className="h-3 bg-zinc-100 dark:bg-zinc-800/60 rounded"></div>
                <div className="h-3 bg-zinc-100 dark:bg-zinc-800/60 rounded"></div>
              </div>
            </div>
          ))
        ) : !data || data.length === 0 ? (
          <div className="p-6 text-center text-xs text-zinc-500 dark:text-[#A0A6B5]">
            <p className="font-semibold text-sm mb-1">{emptyMessage}</p>
            {emptyDescription && <p className="text-zinc-400">{emptyDescription}</p>}
          </div>
        ) : (
          data.map((row, index) => {
            const key = typeof rowKey === 'function' ? rowKey(row, index) : row[rowKey] || index;
            const isExpanded = expandedRowId !== undefined && expandedRowId !== null
              ? expandedRowId === key || expandedRowId === row.id
              : false;

            const primaryCol = columns[0];
            const primaryVal = primaryCol ? row[primaryCol.key || primaryCol.id] : null;
            const primaryRendered = primaryCol?.render
              ? primaryCol.render(primaryVal, row, index)
              : (primaryVal !== undefined && primaryVal !== null && primaryVal !== '' ? String(primaryVal) : '-');

            return (
              <div
                key={key}
                onClick={onRowClick ? (e) => onRowClick(row, index, e) : undefined}
                className={`p-3.5 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#1D212C] shadow-2xs space-y-2.5 transition-colors ${
                  onRowClick ? 'cursor-pointer active:bg-zinc-50 dark:active:bg-[#222736]' : ''
                } ${selectedRows.includes(key) ? 'ring-2 ring-[var(--color-primary)] dark:ring-[#4C8DFF]' : ''}`}
              >
                {/* Mobile Card Header */}
                <div className="flex items-center justify-between gap-2 border-b border-zinc-100 dark:border-[#2A2F3D]/60 pb-2">
                  <div className="flex items-center gap-2 min-w-0">
                    {selectable && (
                      <input
                        type="checkbox"
                        checked={Boolean(selectedRows.includes(key))}
                        onChange={(e) => onSelectRow && onSelectRow(key, row, e)}
                        onClick={(e) => e.stopPropagation()}
                        className="w-4 h-4 rounded border-zinc-300 dark:border-[#2A2F3D] text-zinc-900 dark:text-[#4C8DFF] accent-zinc-900 dark:accent-[#4C8DFF]"
                        aria-label={`Select row ${index + 1}`}
                      />
                    )}
                    {showIndex && (
                      <span className="text-[10px] font-mono font-bold text-zinc-400 dark:text-[#6B7184] bg-zinc-100 dark:bg-zinc-800 px-1.5 py-0.5 rounded">
                        #{getSerialNumber({ offset: pageIndexOffset, rowIndex: index })}
                      </span>
                    )}
                    <div className="font-bold text-xs text-zinc-900 dark:text-[#E6E8EE] truncate">
                      {primaryRendered}
                    </div>
                  </div>

                  {hasRowActions && (
                    <div className="shrink-0" onClick={(e) => e.stopPropagation()}>
                      <DataTableActionMenu
                        actions={rowActions}
                        row={row}
                        index={index}
                        permissionFeature={permissionFeature}
                      />
                    </div>
                  )}
                </div>

                {/* Mobile Card Data Fields */}
                <div className="grid grid-cols-2 gap-x-3 gap-y-2 text-xs">
                  {columns.slice(1).map((col) => {
                    const colKey = col.key || col.id;
                    const rawVal = row[colKey];
                    const rendered = col.render
                      ? col.render(rawVal, row, index)
                      : (rawVal !== undefined && rawVal !== null && rawVal !== '' ? String(rawVal) : '-');

                    return (
                      <div key={colKey} className="space-y-0.5 min-w-0">
                        <span className="text-[9.5px] uppercase font-semibold text-zinc-400 dark:text-[#6B7184] block truncate">
                          {col.label || col.header || colKey}
                        </span>
                        <div className="text-zinc-800 dark:text-[#E6E8EE] font-medium text-[11px] truncate">
                          {rendered}
                        </div>
                      </div>
                    );
                  })}
                </div>

                {/* Mobile Expanded Drawer if applicable */}
                {isExpanded && renderExpandedRow && (
                  <div className="pt-2 border-t border-zinc-100 dark:border-[#2A2F3D]/60 text-xs">
                    {renderExpandedRow(row)}
                  </div>
                )}
              </div>
            );
          })
        )}
      </div>
    </div>
  );
}
