import React, { useState, useMemo } from 'react';
import { useParams } from 'react-router-dom';
import { ShieldCheck, Eye } from 'lucide-react';
import PageHeader from '../../../components/common/PageHeader';
import DataTable from '../../../components/data-table';
import { extractPaginationMeta } from '../../../utils/paginationHelper';
import { Modal } from '../../../components/common';
import HrStatusBadge from '../components/HrStatusBadge';
import { useGetHrmsAuditLogsQuery, useGetHrmsAuditLogByIdQuery } from '../../../api/hr';

const MODULE_OPTIONS = [
  { value: 'EMPLOYEES', label: 'Employees' },
  { value: 'ATTENDANCE', label: 'Attendance' },
  { value: 'LEAVE', label: 'Leave' },
  { value: 'PAYROLL', label: 'Payroll' },
  { value: 'RECRUITMENT', label: 'Recruitment' },
];

const ACTION_OPTIONS = [
  { value: 'CREATE', label: 'Create' },
  { value: 'UPDATE', label: 'Update' },
  { value: 'DELETE', label: 'Delete' },
  { value: 'APPROVE', label: 'Approve' },
  { value: 'REJECT', label: 'Reject' },
  { value: 'FINALIZE', label: 'Finalize' },
];

export default function HrAuditLogsPage() {
  const { companyId } = useParams();
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(10);
  const [moduleName, setModuleName] = useState('');
  const [entityName, setEntityName] = useState('');
  const [actionType, setActionType] = useState('');
  const [selectedId, setSelectedId] = useState(null);
  const [expandedRowId, setExpandedRowId] = useState(null);

  const { data: logsRes, isLoading, isFetching, refetch } = useGetHrmsAuditLogsQuery({
    companyId,
    page,
    size,
    moduleName: moduleName || undefined,
    entityName: entityName || undefined,
    actionType: actionType || undefined,
  });

  const { data: detailRes } = useGetHrmsAuditLogByIdQuery(
    { id: selectedId, companyId },
    { skip: !selectedId }
  );

  const rows = Array.isArray(logsRes)
    ? logsRes
    : Array.isArray(logsRes?.data)
      ? logsRes.data
      : [];
  const { totalElements, totalPages } = extractPaginationMeta(logsRes, rows.length, size);
  const detail = detailRes?.data || detailRes;

  const handleResetFilters = () => {
    setModuleName('');
    setEntityName('');
    setActionType('');
    setPage(1);
  };

  const toolbarFilters = useMemo(() => [
    {
      id: 'moduleName',
      label: 'Module',
      type: 'select',
      placeholder: 'All Modules',
      options: MODULE_OPTIONS,
    },
    {
      id: 'actionType',
      label: 'Action',
      type: 'select',
      placeholder: 'All Actions',
      options: ACTION_OPTIONS,
    },
  ], []);

  const handleFilterChange = (key, val) => {
    if (key === 'moduleName') setModuleName(val || '');
    else if (key === 'actionType') setActionType(val || '');
    setPage(1);
  };

  const renderExpandedRow = (row) => (
    <div className="p-4 bg-zinc-50/70 dark:bg-[#161922] border-t border-zinc-100 dark:border-[#2A2F3D] grid grid-cols-2 md:grid-cols-4 gap-4 text-xs">
      <div>
        <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5]">Timestamp</span>
        <p className="font-mono text-zinc-900 dark:text-[#E6E8EE] mt-0.5">
          {row.performedAt ? String(row.performedAt).slice(0, 19).replace('T', ' ') : '-'}
        </p>
      </div>
      <div>
        <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5]">Module / Entity</span>
        <p className="font-semibold text-zinc-900 dark:text-[#E6E8EE] mt-0.5">
          {row.moduleName || '-'} / {row.entityName || '-'}
        </p>
      </div>
      <div>
        <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5]">Full Entity ID</span>
        <p className="font-mono text-zinc-700 dark:text-[#A0A6B5] break-all mt-0.5">{row.entityId || '-'}</p>
      </div>
      <div>
        <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5]">Full Actor ID</span>
        <p className="font-mono text-zinc-700 dark:text-[#A0A6B5] break-all mt-0.5">{row.actorUserId || '-'}</p>
      </div>
    </div>
  );

  return (
    <div className="flex flex-col h-full bg-zinc-50/50 dark:bg-[#0F1117] animate-in fade-in min-w-0 min-h-0">
      <PageHeader
        title="HRMS Audit Logs"
        description="Read-only compliance audit trail of HR, Leave, Attendance, and Payroll mutations."
        icon={ShieldCheck}
      />

      <div className="flex-1 overflow-hidden flex flex-col min-h-0 min-w-0">
        <DataTable
          title="Audit Trail"
          data={rows}
          rowKey="id"
          loading={isLoading}
          isRefreshing={isFetching}
          onRefresh={refetch}
          onReset={handleResetFilters}
          onResetFilters={handleResetFilters}
          searchable
          searchValue={entityName}
          searchPlaceholder="Filter by entity name (e.g. employees, PAYROLL_RUN)..."
          onSearchChange={(val) => { setEntityName(val); setPage(1); }}
          filters={toolbarFilters}
          filterValues={{ moduleName, actionType }}
          onFilterChange={handleFilterChange}
          expandedRowId={expandedRowId}
          onToggleExpand={(id) => setExpandedRowId(expandedRowId === id ? null : id)}
          renderExpandedRow={renderExpandedRow}
          itemName="audit logs"
          emptyMessage="No audit logs found"
          emptyDescription="Try adjusting your filters or wait for HR, Leave, Attendance, or Payroll activity."
          pageIndexBase={1}
          pagination={{ page, pageSize: size, totalElements, totalPages }}
          onPageChange={setPage}
          onPageSizeChange={(s) => { setSize(s); setPage(1); }}
          rowActions={[
            {
              key: 'view',
              label: 'View Details',
              icon: Eye,
              onClick: (row) => setSelectedId(row.id),
              tooltip: 'Inspect Audit Log Payload',
              className: 'hover:text-blue-600 hover:bg-blue-50 dark:hover:bg-blue-950/40',
            },
          ]}
          columns={[
            { id: 'performedAt', label: 'Timestamp', sortable: true, render: (v) => <span className="font-mono text-xs text-zinc-700 dark:text-[#A0A6B5]">{v ? String(v).slice(0, 19).replace('T', ' ') : '-'}</span> },
            { id: 'moduleName', label: 'Module', render: (v) => <span className="font-semibold text-zinc-900 dark:text-[#E6E8EE]">{v || '-'}</span> },
            { id: 'entityName', label: 'Entity', render: (v) => <span className="text-zinc-700 dark:text-[#A0A6B5]">{v || '-'}</span> },
            { id: 'actionType', label: 'Action', render: (v) => <HrStatusBadge status={v} /> },
            {
              id: 'entityId',
              label: 'Entity ID',
              render: (v) => v ? (
                <span title={String(v)} className="font-mono text-xs bg-zinc-100 dark:bg-[#1D212C] px-2 py-0.5 rounded text-zinc-700 dark:text-[#E6E8EE] border border-zinc-200/60 dark:border-[#2A2F3D]">
                  {String(v).slice(0, 8)}
                </span>
              ) : '-',
            },
            {
              id: 'actorUserId',
              label: 'Actor ID',
              render: (v) => v ? (
                <span title={String(v)} className="font-mono text-xs bg-zinc-100 dark:bg-[#1D212C] px-2 py-0.5 rounded text-zinc-700 dark:text-[#E6E8EE] border border-zinc-200/60 dark:border-[#2A2F3D]">
                  {String(v).slice(0, 8)}
                </span>
              ) : '-',
            },
          ]}
        />
      </div>

      <Modal
        isOpen={Boolean(selectedId)}
        onClose={() => setSelectedId(null)}
        title="Audit Log Details"
        maxWidth="max-w-2xl"
      >
        {detail && (
          <div className="space-y-3 text-xs">
            <div className="grid grid-cols-2 gap-2">
              <div><span className="text-zinc-500 block">Module / Entity</span><span className="font-semibold">{detail.moduleName} / {detail.entityName}</span></div>
              <div><span className="text-zinc-500 block">Action</span><HrStatusBadge status={detail.actionType} /></div>
              <div><span className="text-zinc-500 block">Entity ID</span><span className="font-mono">{detail.entityId}</span></div>
              <div><span className="text-zinc-500 block">IP Address</span><span className="font-mono">{detail.ipAddress || '-'}</span></div>
            </div>
            <div>
              <span className="text-zinc-500 block mb-1">Old Value</span>
              <pre className="p-2.5 rounded-lg bg-zinc-100 dark:bg-[#1D212C] overflow-x-auto text-[11px] font-mono">
                {detail.oldValue ? JSON.stringify(detail.oldValue, null, 2) : 'null'}
              </pre>
            </div>
            <div>
              <span className="text-zinc-500 block mb-1">New Value</span>
              <pre className="p-2.5 rounded-lg bg-zinc-100 dark:bg-[#1D212C] overflow-x-auto text-[11px] font-mono">
                {detail.newValue ? JSON.stringify(detail.newValue, null, 2) : 'null'}
              </pre>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
