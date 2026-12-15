import React, { useState, useMemo, useEffect, useRef } from 'react';
import { Plus, Edit2, Trash2 } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import DataTable from '../../../components/data-table';
import ConfirmModal from '../../../components/common/ConfirmModal';
import { Button } from '../../../components/common';
import HrCrudModal, { extractHrApiError } from './HrCrudModal';

export default function HrResourceTab({
  title,
  entityName,
  companyId,
  useListQuery,
  useCreateMutation,
  useUpdateMutation,
  useDeleteMutation,
  columns = [],
  fields = [],
  canCreate = false,
  canUpdate = false,
  canDelete = false,
  isRowLocked,
  extraRowActions = [],
  searchPlaceholder = 'Search...',
  getRowLabel = (row) => row?.name || row?.title || row?.code || row?.id,
  onRowClick,
  createSignal,
  showToolbarCreate,
  transformRows,
}) {
  const dispatch = useAppDispatch();
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(10);
  const [searchTerm, setSearchTerm] = useState('');
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingRow, setEditingRow] = useState(null);
  const [deletingRow, setDeletingRow] = useState(null);
  const prevSignalRef = useRef(createSignal);

  useEffect(() => {
    if (createSignal !== undefined && createSignal !== prevSignalRef.current) {
      prevSignalRef.current = createSignal;
      if (createSignal > 0) {
        setEditingRow(null);
        setIsModalOpen(true);
      }
    }
  }, [createSignal]);

  const shouldShowToolbarCreate = showToolbarCreate !== undefined
    ? showToolbarCreate
    : createSignal === undefined;

  const { data: listRes, isLoading, isFetching, refetch } = useListQuery({
    companyId,
    page,
    size,
  });

  const [createItem, { isLoading: isCreating }] = useCreateMutation ? useCreateMutation() : [null, { isLoading: false }];
  const [updateItem, { isLoading: isUpdating }] = useUpdateMutation ? useUpdateMutation() : [null, { isLoading: false }];
  const [deleteItem, { isLoading: isDeleting }] = useDeleteMutation ? useDeleteMutation() : [null, { isLoading: false }];

  const rows = useMemo(() => {
    const rawList = Array.isArray(listRes)
      ? listRes
      : Array.isArray(listRes?.data)
        ? listRes.data
        : Array.isArray(listRes?.content)
          ? listRes.content
          : [];
    const raw = typeof transformRows === 'function' ? transformRows(rawList) : rawList;
    if (!searchTerm.trim()) return raw;
    const q = searchTerm.trim().toLowerCase();
    return raw.filter((r) => JSON.stringify(r).toLowerCase().includes(q));
  }, [listRes, searchTerm, transformRows]);

  const pageInfo = listRes?._pageInfo || listRes?.pagination || {};
  const totalElements = pageInfo.totalElements ?? rows.length;
  const totalPages = pageInfo.totalPages ?? Math.max(1, Math.ceil(totalElements / size));

  const handleSave = async (payload, meta = {}) => {
    if (editingRow?.id && updateItem) {
      await updateItem({ id: editingRow.id, data: payload, companyId }).unwrap();
      dispatch(addAlert({ type: 'success', message: `${entityName} updated successfully.` }));
    } else if (createItem) {
      await createItem({ data: payload, companyId, idempotencyKey: meta?.idempotencyKey }).unwrap();
      dispatch(addAlert({ type: 'success', message: `${entityName} created successfully.` }));
    }
    setIsModalOpen(false);
    setEditingRow(null);
    refetch();
  };

  const handleDeleteConfirm = async () => {
    if (!deletingRow || !deleteItem) return;
    try {
      await deleteItem({ id: deletingRow.id, companyId }).unwrap();
      dispatch(addAlert({ type: 'success', message: `${entityName} deleted successfully.` }));
      setDeletingRow(null);
      refetch();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, `Failed to delete ${entityName}.`) }));
      setDeletingRow(null);
    }
  };

  const getRowActions = (row) => {
    const locked = typeof isRowLocked === 'function' ? isRowLocked(row) : false;
    const actions = [];

    extraRowActions.forEach((act) => {
      if (!act.when || act.when(row)) {
        actions.push({
          ...act,
          onClick: () => act.onClick(row, refetch),
        });
      }
    });

    if (canUpdate && updateItem && !locked) {
      actions.push({
        key: 'edit',
        label: `Edit ${entityName}`,
        icon: Edit2,
        onClick: () => {
          setEditingRow(row);
          setIsModalOpen(true);
        },
        tooltip: `Edit ${entityName}`,
        className: 'hover:text-blue-600 hover:bg-blue-50 dark:hover:bg-blue-950/40',
      });
    }

    if (canDelete && deleteItem && !locked) {
      actions.push({
        key: 'delete',
        label: `Delete ${entityName}`,
        icon: Trash2,
        onClick: () => setDeletingRow(row),
        tooltip: `Delete ${entityName}`,
        className: 'hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/40',
      });
    }

    return actions;
  };

  const handleResetFilters = () => {
    setSearchTerm('');
    setPage(1);
  };

  const handleExportCsv = () => {
    if (!rows.length || !columns.length) return;
    const exportCols = columns.filter((c) => (c.key || c.id) && c.label);
    const escapeCsv = (val) => {
      const str = val === null || val === undefined ? '' : String(val);
      return /[",\n]/.test(str) ? `"${str.replace(/"/g, '""')}"` : str;
    };
    const header = exportCols.map((c) => escapeCsv(c.label)).join(',');
    const body = rows
      .map((r) => exportCols.map((c) => escapeCsv(r?.[c.key || c.id])).join(','))
      .join('\n');
    const blob = new Blob([`${header}\n${body}`], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${(title || entityName || 'hr-records').toLowerCase().replace(/\s+/g, '-')}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const entityPlural = (title || `${entityName || 'record'}s`).toLowerCase();

  return (
    <div className="flex-1 min-h-0 flex flex-col">
      <DataTable
        title={title}
        columns={columns}
        data={rows}
        loading={isLoading}
        isRefreshing={isFetching}
        onRefresh={refetch}
        onReset={handleResetFilters}
        onResetFilters={handleResetFilters}
        onExport={handleExportCsv}
        searchable
        searchValue={searchTerm}
        searchPlaceholder={searchPlaceholder}
        onSearchChange={(val) => {
          setSearchTerm(val);
          setPage(1);
        }}
        itemName={entityPlural}
        emptyMessage={`No ${entityPlural} found`}
        emptyDescription={
          searchTerm.trim()
            ? 'Try adjusting your search or reset filters to see all records.'
            : `Try adjusting your search or create a new ${(entityName || 'record').toLowerCase()}.`
        }
        pageIndexBase={1}
        pagination={{
          page,
          size,
          totalElements,
          totalPages,
        }}
        onPageChange={(nextPage) => setPage(nextPage)}
        onPageSizeChange={(nextSize) => {
          setSize(nextSize);
          setPage(1);
        }}
        getRowActions={getRowActions}
        onRowClick={onRowClick}
        headerActions={
          shouldShowToolbarCreate && canCreate && createItem ? (
            <Button
              size="sm"
              onClick={() => {
                setEditingRow(null);
                setIsModalOpen(true);
              }}
            >
              <Plus size={14} className="mr-1.5" />
              New {entityName}
            </Button>
          ) : null
        }
      />

      <HrCrudModal
        isOpen={isModalOpen}
        onClose={() => {
          setIsModalOpen(false);
          setEditingRow(null);
        }}
        title={editingRow?.id ? `Edit ${entityName}` : `New ${entityName}`}
        fields={fields}
        initialData={editingRow}
        companyId={companyId}
        onSubmit={handleSave}
        isSubmitting={isCreating || isUpdating}
      />

      <ConfirmModal
        isOpen={Boolean(deletingRow)}
        onClose={() => setDeletingRow(null)}
        onConfirm={handleDeleteConfirm}
        loading={isDeleting}
        type="danger"
        title={`Delete ${entityName}`}
        message={`Are you sure you want to delete "${getRowLabel(deletingRow)}"?`}
        confirmLabel="Delete"
      />
    </div>
  );
}
