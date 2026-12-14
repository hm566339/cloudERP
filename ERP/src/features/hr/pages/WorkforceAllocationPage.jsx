import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { Factory, Plus } from 'lucide-react';
import PageHeader from '../../../components/common/PageHeader';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import useHrPermissions from '../hooks/useHrPermissions';
import {
  useGetWorkforceAllocationsQuery,
  useCreateWorkforceAllocationMutation,
  useUpdateWorkforceAllocationMutation,
  useDeleteWorkforceAllocationMutation,
} from '../../../api/hr';

export default function WorkforceAllocationPage() {
  const { companyId } = useParams();
  const { workforce: perms } = useHrPermissions();
  const [createTrigger, setCreateTrigger] = useState(0);

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <PageHeader
        title="Workforce Allocations"
        description="Assign employees and shifts to manufacturing orders and operations. Work center ID is optional when not yet configured."
        icon={Factory}
      >
        {perms.canCreate && (
          <button
            type="button"
            onClick={() => setCreateTrigger((c) => c + 1)}
            className="btn-primary flex items-center gap-2"
          >
            <Plus size={16} /> <span>New Allocation</span>
          </button>
        )}
      </PageHeader>

      <div className="flex-1 p-6 overflow-hidden flex flex-col min-h-0">
        <HrResourceTab
          title="Workforce Allocations"
          entityName="Workforce Allocation"
          companyId={companyId}
          createSignal={createTrigger}
          useListQuery={useGetWorkforceAllocationsQuery}
          useCreateMutation={useCreateWorkforceAllocationMutation}
          useUpdateMutation={useUpdateWorkforceAllocationMutation}
          useDeleteMutation={useDeleteWorkforceAllocationMutation}
          canCreate={perms.canCreate}
          canUpdate={perms.canUpdate}
          canDelete={perms.canDelete}
          columns={[
            { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
            { id: 'manufacturingOrderId', label: 'Mfg Order ID', render: (v) => v ? <span className="font-mono text-xs">{String(v).slice(0, 8)}</span> : '-' },
            { id: 'manufacturingOperationId', label: 'Operation ID', render: (v) => v ? <span className="font-mono text-xs">{String(v).slice(0, 8)}</span> : '-' },
            { id: 'workCenterId', label: 'Work Center ID', render: (v) => v ? <span className="font-mono text-xs">{String(v).slice(0, 8)}</span> : <span className="text-zinc-400">Unassigned</span> },
            { id: 'effectiveFrom', label: 'From', sortable: true },
            { id: 'effectiveTo', label: 'To' },
            { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
          ]}
          fields={[
            { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
            { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches' },
            { name: 'shiftId', label: 'Shift', type: 'entity-select', endpoint: '/api/hr/shifts' },
            { name: 'workCenterId', label: 'Work Center', type: 'entity-select', endpoint: '/api/manufacturing/work-centers', optionalLabel: 'Optional' },
            { name: 'manufacturingOrderId', label: 'Manufacturing Order', type: 'entity-select', endpoint: '/api/manufacturing/production-orders' },
            { name: 'manufacturingOperationId', label: 'Manufacturing Operation', type: 'entity-select', endpoint: '/api/manufacturing/operations' },
            { name: 'effectiveFrom', label: 'Effective From', type: 'date', required: true },
            { name: 'effectiveTo', label: 'Effective To', type: 'date' },
            { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
          ]}
        />
      </div>
    </div>
  );
}
