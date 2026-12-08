import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { ShieldCheck, Eye } from 'lucide-react';
import PageHeader from '../../../components/common/PageHeader';
import DataTable from '../../../components/data-table';
import { FormField, Input, Modal } from '../../../components/common';
import HrStatusBadge from '../components/HrStatusBadge';
import { useGetHrmsAuditLogsQuery, useGetHrmsAuditLogByIdQuery } from '../../../api/hr';

export default function HrAuditLogsPage() {
  const { companyId } = useParams();
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(10);
  const [moduleName, setModuleName] = useState('');
  const [entityName, setEntityName] = useState('');
  const [actionType, setActionType] = useState('');
  const [selectedId, setSelectedId] = useState(null);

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
  const pageInfo = logsRes?._pageInfo || logsRes?.pagination || {};
  const totalElements = pageInfo.totalElements ?? rows.length;
  const totalPages = pageInfo.totalPages ?? Math.max(1, Math.ceil(totalElements / size));
  const detail = detailRes?.data || detailRes;

  const handleResetFilters = () => {
    setModuleName('');
    setEntityName('');
    setActionType('');
    setPage(1);
  };

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <PageHeader
        title="HRMS Audit Logs"
        description="Read-only compliance audit trail of HR, Leave, Attendance, and Payroll mutations."
        icon={ShieldCheck}
      />

      <div className="flex-1 p-6 overflow-hidden flex flex-col gap-4 min-h-0">
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 p-4 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922]">
          <FormField label="Module Name">
            <Input value={moduleName} onChange={(e) => { setModuleName(e.target.value); setPage(1); }} placeholder="e.g. PAYROLL, LEAVE" />
          </FormField>
          <FormField label="Entity Name">
            <Input value={entityName} onChange={(e) => { setEntityName(e.target.value); setPage(1); }} placeholder="e.g. PAYROLL_RUN" />
          </FormField>
          <FormField label="Action Type">
            <Input value={actionType} onChange={(e) => { setActionType(e.target.value); setPage(1); }} placeholder="e.g. CREATE, FINALIZE" />
          </FormField>
        </div>

        <DataTable
          title="Audit Trail"
          data={rows}
          loading={isLoading}
          isRefreshing={isFetching}
          onRefresh={refetch}
          onReset={handleResetFilters}
          onResetFilters={handleResetFilters}
          itemName="audit logs"
          emptyMessage="No audit logs found"
          emptyDescription="Try adjusting your filters or wait for HR, Leave, Attendance, or Payroll activity."
          pageIndexBase={1}
          pagination={{ page, size, totalElements, totalPages }}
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
            { id: 'performedAt', label: 'Timestamp', sortable: true, render: (v) => v ? String(v).slice(0, 19).replace('T', ' ') : '-' },
            { id: 'moduleName', label: 'Module' },
            { id: 'entityName', label: 'Entity' },
            { id: 'actionType', label: 'Action', render: (v) => <HrStatusBadge status={v} /> },
            { id: 'entityId', label: 'Entity ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
            { id: 'actorUserId', label: 'Actor ID', render: (v) => v ? <span className="font-mono text-xs">{String(v).slice(0, 8)}</span> : '-' },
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
