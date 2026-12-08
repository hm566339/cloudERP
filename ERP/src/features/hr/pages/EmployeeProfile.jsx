import React, { useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { UserCheck, ArrowLeft } from 'lucide-react';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs, { hrTabs } from '../../../components/module-tabs';
import { Button } from '../../../components/common';
import HrResourceTab from '../components/HrResourceTab';
import HrStatusBadge from '../components/HrStatusBadge';
import useHrPermissions from '../hooks/useHrPermissions';
import {
  useGetEmployeeByIdQuery,
  useGetEmployeeProfilesQuery, useCreateEmployeeProfileMutation, useUpdateEmployeeProfileMutation, useDeleteEmployeeProfileMutation,
  useGetEmergencyContactsQuery, useCreateEmergencyContactMutation, useUpdateEmergencyContactMutation, useDeleteEmergencyContactMutation,
  useGetEmployeeDocumentsQuery, useCreateEmployeeDocumentMutation, useUpdateEmployeeDocumentMutation, useDeleteEmployeeDocumentMutation,
  useGetEmploymentHistoriesQuery, useCreateEmploymentHistoryMutation, useUpdateEmploymentHistoryMutation, useDeleteEmploymentHistoryMutation,
} from '../../../api/hr';

const SUB_TABS = [
  { key: 'profiles', label: 'Personal Profiles' },
  { key: 'contacts', label: 'Emergency Contacts' },
  { key: 'documents', label: 'Documents' },
  { key: 'history', label: 'Employment History' },
];

export default function EmployeeProfile() {
  const { companyId, id } = useParams();
  const navigate = useNavigate();
  const { employees: perms } = useHrPermissions();
  const hrBase = companyId ? `/company/${companyId}/hr` : '/hr';
  const [activeTab, setActiveTab] = useState('profiles');

  const { data: empRes } = useGetEmployeeByIdQuery({ id, companyId }, { skip: !id });
  const employee = empRes?.data || empRes;

  return (
    <div className="space-y-4">
      <PageHeader
        title={employee?.fullName ? `Employee: ${employee.fullName}` : 'Employee Profiles & Records'}
        description="View masked statutory details and manage personal profiles, emergency contacts, documents, and employment history."
        icon={UserCheck}
        actions={
          <Button variant="secondary" size="sm" onClick={() => navigate(`${hrBase}/employees`)}>
            <ArrowLeft size={14} className="mr-1" /> Back to Directory
          </Button>
        }
      />

      <ModuleTabs tabs={hrTabs} module="HR" />

      <div className="px-3 sm:px-5 space-y-4 pb-6">
        {employee && (
          <div className="rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] p-4 grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
            <div><span className="text-zinc-500 block">Employee Code</span><span className="font-mono font-bold">{employee.employeeCode}</span></div>
            <div><span className="text-zinc-500 block">Work Email</span><span className="font-semibold">{employee.workEmail || '-'}</span></div>
            <div><span className="text-zinc-500 block">PAN (Masked)</span><span className="font-mono">{employee.panMasked || '-'}</span></div>
            <div><span className="text-zinc-500 block">Bank A/C (Masked)</span><span className="font-mono">{employee.bankAccountMasked || '-'}</span></div>
            <div><span className="text-zinc-500 block">Status</span><HrStatusBadge status={employee.status || 'ACTIVE'} /></div>
            <div><span className="text-zinc-500 block">Joining Date</span><span>{employee.joiningDate || '-'}</span></div>
          </div>
        )}

        <div className="flex flex-wrap gap-2 border-b border-zinc-200 dark:border-[#2A2F3D] pb-2">
          {SUB_TABS.map((t) => (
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

        {activeTab === 'profiles' && (
          <HrResourceTab
            title="Employee Profiles"
            entityName="Profile"
            companyId={companyId}
            useListQuery={useGetEmployeeProfilesQuery}
            useCreateMutation={useCreateEmployeeProfileMutation}
            useUpdateMutation={useUpdateEmployeeProfileMutation}
            useDeleteMutation={useDeleteEmployeeProfileMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'personalEmail', label: 'Personal Email' },
              { id: 'dateOfBirth', label: 'DOB' },
              { id: 'gender', label: 'Gender' },
              { id: 'bloodGroup', label: 'Blood Group' },
              { id: 'nationality', label: 'Nationality' },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true, defaultValue: id || '' },
              { name: 'personalEmail', label: 'Personal Email', type: 'email' },
              { name: 'dateOfBirth', label: 'Date of Birth', type: 'date' },
              { name: 'gender', label: 'Gender' },
              { name: 'maritalStatus', label: 'Marital Status' },
              { name: 'bloodGroup', label: 'Blood Group' },
              { name: 'nationality', label: 'Nationality' },
            ]}
          />
        )}

        {activeTab === 'contacts' && (
          <HrResourceTab
            title="Emergency Contacts"
            entityName="Emergency Contact"
            companyId={companyId}
            useListQuery={useGetEmergencyContactsQuery}
            useCreateMutation={useCreateEmergencyContactMutation}
            useUpdateMutation={useUpdateEmergencyContactMutation}
            useDeleteMutation={useDeleteEmergencyContactMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            getRowLabel={(r) => r?.contactName}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'contactName', label: 'Contact Name', sortable: true },
              { id: 'relationship', label: 'Relationship' },
              { id: 'phone', label: 'Phone' },
              { id: 'isPrimary', label: 'Primary', render: (v) => (v ? 'Yes' : 'No') },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true, defaultValue: id || '' },
              { name: 'contactName', label: 'Contact Name', required: true },
              { name: 'relationship', label: 'Relationship', required: true },
              { name: 'phone', label: 'Phone', required: true },
              { name: 'alternatePhone', label: 'Alternate Phone' },
              { name: 'isPrimary', label: 'Primary Contact', type: 'checkbox', defaultValue: false },
            ]}
          />
        )}

        {activeTab === 'documents' && (
          <HrResourceTab
            title="Employee Documents"
            entityName="Document"
            companyId={companyId}
            useListQuery={useGetEmployeeDocumentsQuery}
            useCreateMutation={useCreateEmployeeDocumentMutation}
            useUpdateMutation={useUpdateEmployeeDocumentMutation}
            useDeleteMutation={useDeleteEmployeeDocumentMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            getRowLabel={(r) => r?.title || r?.fileName}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'documentType', label: 'Type' },
              { id: 'title', label: 'Title', sortable: true },
              { id: 'fileName', label: 'File Name' },
              { id: 'expiryDate', label: 'Expiry Date' },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true, defaultValue: id || '' },
              { name: 'documentType', label: 'Document Type', required: true },
              { name: 'title', label: 'Title', required: true },
              { name: 'fileName', label: 'File Name', required: true },
              { name: 'storageKey', label: 'Storage Key', required: true },
              { name: 'contentType', label: 'Content Type', defaultValue: 'application/pdf' },
              { name: 'expiryDate', label: 'Expiry Date', type: 'date' },
              { name: 'notes', label: 'Notes', type: 'textarea' },
            ]}
          />
        )}

        {activeTab === 'history' && (
          <HrResourceTab
            title="Employment History"
            entityName="History Entry"
            companyId={companyId}
            useListQuery={useGetEmploymentHistoriesQuery}
            useCreateMutation={useCreateEmploymentHistoryMutation}
            useUpdateMutation={useUpdateEmploymentHistoryMutation}
            useDeleteMutation={useDeleteEmploymentHistoryMutation}
            canCreate={perms.canCreate}
            canUpdate={perms.canUpdate}
            canDelete={perms.canDelete}
            columns={[
              { id: 'employeeId', label: 'Employee ID', render: (v) => <span className="font-mono text-xs">{String(v || '').slice(0, 8)}</span> },
              { id: 'eventType', label: 'Event Type' },
              { id: 'effectiveDate', label: 'Effective Date' },
              { id: 'remarks', label: 'Remarks' },
            ]}
            fields={[
              { name: 'employeeId', label: 'Employee ID (UUID)', required: true, defaultValue: id || '' },
              { name: 'eventType', label: 'Event Type', required: true, placeholder: 'PROMOTION / TRANSFER / CONFIRMATION' },
              { name: 'effectiveDate', label: 'Effective Date', type: 'date', required: true },
              { name: 'fromBranchId', label: 'From Branch ID (UUID)' },
              { name: 'toBranchId', label: 'To Branch ID (UUID)' },
              { name: 'fromDepartmentId', label: 'From Department ID (UUID)' },
              { name: 'toDepartmentId', label: 'To Department ID (UUID)' },
              { name: 'fromDesignationId', label: 'From Designation ID (UUID)' },
              { name: 'toDesignationId', label: 'To Designation ID (UUID)' },
              { name: 'remarks', label: 'Remarks', type: 'textarea' },
            ]}
          />
        )}
      </div>
    </div>
  );
}
