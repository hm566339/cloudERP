import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { Megaphone, Send, Plus, FileText } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs from '../../../components/module-tabs';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import { extractHrApiError } from '../components/HrCrudModal';
import useHrPermissions from '../hooks/useHrPermissions';
import {
  useGetHrAnnouncementsQuery, useCreateHrAnnouncementMutation, useUpdateHrAnnouncementMutation, useDeleteHrAnnouncementMutation,
  useGetHrRequestsQuery, useCreateHrRequestMutation, useUpdateHrRequestMutation, useDeleteHrRequestMutation, useSubmitHrRequestMutation,
} from '../../../api/hr';

const SUB_TABS = [
  { key: 'announcements', label: 'Announcements', icon: Megaphone },
  { key: 'requests', label: 'HR Requests', icon: FileText },
];

const TAB_CREATE_LABELS = {
  announcements: 'New Announcement',
  requests: 'New HR Request',
};

export default function HrEssPage() {
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const { ess: perms } = useHrPermissions();
  const [activeTab, setActiveTab] = useState('announcements');
  const [createTrigger, setCreateTrigger] = useState(0);

  const [submitHrRequest] = useSubmitHrRequestMutation();

  const handleSubmitRequest = async (row, refetch) => {
    try {
      await submitHrRequest({ id: row.id, data: {}, companyId }).unwrap();
      dispatch(addAlert({ type: 'success', message: 'HR request submitted to approval workflow.' }));
      refetch?.();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: extractHrApiError(err, 'Failed to submit HR request.') }));
    }
  };

  const activeCreateLabel = TAB_CREATE_LABELS[activeTab];

  return (
    <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <PageHeader
        title="ESS & HR Requests"
        description="Publish company announcements and manage employee self-service HR requests with workflow approvals."
        icon={Megaphone}
      >
        {activeCreateLabel && perms.canCreate && (
          <button
            type="button"
            onClick={() => setCreateTrigger((c) => c + 1)}
            className="btn-primary flex items-center gap-2"
          >
            <Plus size={16} /> <span>{activeCreateLabel}</span>
          </button>
        )}
      </PageHeader>

      <ModuleTabs
        tabs={SUB_TABS}
        module="HR"
        activeTab={activeTab}
        onTabChange={(nextTab) => {
          setActiveTab(nextTab);
          setCreateTrigger(0);
        }}
      />

      <div className="flex-1 p-6 overflow-hidden flex flex-col min-h-0">
        {activeTab === 'announcements' && (
          <HrResourceTab
            title="HR Announcements"
            entityName="Announcement"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetHrAnnouncementsQuery}
            useCreateMutation={useCreateHrAnnouncementMutation}
            useUpdateMutation={useUpdateHrAnnouncementMutation}
            useDeleteMutation={useDeleteHrAnnouncementMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'title', label: 'Title', sortable: true },
              { id: 'priority', label: 'Priority', render: (v) => <HrStatusBadge status={v || 'NORMAL'} /> },
              { id: 'publishedAt', label: 'Published At' },
              { id: 'expiresAt', label: 'Expires At' },
              { id: 'isActive', label: 'Status', render: (v) => <HrStatusBadge status={v !== false ? 'ACTIVE' : 'INACTIVE'} /> },
            ]}
            fields={[
              { name: 'title', label: 'Title', required: true },
              {
                name: 'priority',
                label: 'Priority',
                type: 'select',
                defaultValue: 'NORMAL',
                options: [
                  { label: 'Low', value: 'LOW' },
                  { label: 'Normal', value: 'NORMAL' },
                  { label: 'High', value: 'HIGH' },
                  { label: 'Urgent', value: 'URGENT' },
                ],
              },
              { name: 'branchId', label: 'Branch', type: 'entity-select', endpoint: '/api/hr/branches' },
              { name: 'departmentId', label: 'Department', type: 'entity-select', endpoint: '/api/hr/departments' },
              { name: 'content', label: 'Content', type: 'textarea', required: true },
              { name: 'isActive', label: 'Active', type: 'checkbox', defaultValue: true },
            ]}
          />
        )}

        {activeTab === 'requests' && (
          <HrResourceTab
            title="HR Requests"
            entityName="HR Request"
            companyId={companyId}
            createSignal={createTrigger}
            useListQuery={useGetHrRequestsQuery}
            useCreateMutation={useCreateHrRequestMutation}
            useUpdateMutation={useUpdateHrRequestMutation}
            useDeleteMutation={useDeleteHrRequestMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            getRowLabel={(r) => r?.subject || r?.requestType}
            extraRowActions={[
              {
                key: 'submit',
                label: 'Submit to Workflow',
                icon: Send,
                when: (r) => perms.canSubmit && !r?.workflowTransactionId && (r?.status === 'DRAFT' || r?.status === 'PENDING' || !r?.status),
                onClick: handleSubmitRequest,
                tooltip: 'Submit HR Request for Workflow Approval',
                className: 'hover:text-emerald-600 hover:bg-emerald-50 dark:hover:bg-emerald-950/40',
              },
            ]}
            columns={[
              { id: 'requestType', label: 'Type', sortable: true },
              { id: 'subject', label: 'Subject', sortable: true },
              { id: 'status', label: 'Status', render: (v) => <HrStatusBadge status={v || 'DRAFT'} /> },
              { id: 'workflowStatus', label: 'Workflow', render: (v) => (v ? <HrStatusBadge status={v} /> : '-') },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee', type: 'entity-select', endpoint: '/api/hr/employees', required: true },
              { name: 'requestType', label: 'Request Type', required: true, placeholder: 'NOC / ADDRESS_CHANGE / LETTER' },
              { name: 'subject', label: 'Subject', required: true },
              { name: 'description', label: 'Description', type: 'textarea', required: true },
              { name: 'resolutionNotes', label: 'Resolution Notes', type: 'textarea' },
            ]}
          />
        )}
      </div>
    </div>
  );
}
