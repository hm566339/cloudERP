import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { Megaphone, Send } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs, { hrTabs } from '../../../components/module-tabs';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import { extractHrApiError } from '../components/HrCrudModal';
import useHrPermissions from '../hooks/useHrPermissions';
import {
  useGetHrAnnouncementsQuery, useCreateHrAnnouncementMutation, useUpdateHrAnnouncementMutation, useDeleteHrAnnouncementMutation,
  useGetHrRequestsQuery, useCreateHrRequestMutation, useUpdateHrRequestMutation, useDeleteHrRequestMutation, useSubmitHrRequestMutation,
} from '../../../api/hr';

export default function HrEssPage() {
  const { companyId } = useParams();
  const dispatch = useAppDispatch();
  const { ess: perms } = useHrPermissions();
  const [activeTab, setActiveTab] = useState('announcements');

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

  return (
    <div className="space-y-4">
      <PageHeader
        title="ESS & HR Requests"
        description="Publish company announcements and manage employee self-service HR requests with workflow approvals."
        icon={Megaphone}
      />

      <ModuleTabs tabs={hrTabs} module="HR" />

      <div className="px-3 sm:px-5 space-y-4 pb-6">
        <div className="flex flex-wrap gap-2 border-b border-zinc-200 dark:border-[#2A2F3D] pb-2">
          {[
            { key: 'announcements', label: 'Announcements' },
            { key: 'requests', label: 'HR Requests' },
          ].map((t) => (
            <button
              key={t.key}
              type="button"
              onClick={() => setActiveTab(t.key)}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-colors ${
                activeTab === t.key
                  ? 'bg-primary text-white'
                  : 'bg-zinc-100 text-zinc-700 hover:bg-zinc-200 dark:bg-[#1D212C] dark:text-[#A0A6B5] dark:hover:bg-[#252A38]'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>

        {activeTab === 'announcements' && (
          <HrResourceTab
            title="HR Announcements"
            entityName="Announcement"
            companyId={companyId}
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
              { name: 'branchId', label: 'Branch ID (UUID)' },
              { name: 'departmentId', label: 'Department ID (UUID)' },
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
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true },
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
