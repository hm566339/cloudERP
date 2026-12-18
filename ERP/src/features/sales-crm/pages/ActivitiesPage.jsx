import React, { useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import {
  Phone,
  Users,
  Mail,
  FileText,
  Plus,
  Clock,
  RefreshCw,
  Bot
} from 'lucide-react';
import TasksActivitiesHeader from '../components/TasksActivitiesHeader';
import { Select } from '../../../components/common';
import { useGetCrmActivitiesQuery } from '../../../api/sales-crm/crm.api';
import ActivityFormModal from '../components/ActivityFormModal';
import useCrmPermissions from '../hooks/useCrmPermissions';

export default function ActivitiesPage() {
  const { companyId } = useParams();
  const navigate = useNavigate();
  const [selectedType, setSelectedType] = useState('');
  const [selectedEntityType, setSelectedEntityType] = useState('');
  const [isLogOpen, setIsLogOpen] = useState(false);

  const crmBase = companyId ? `/company/${companyId}/crm` : '/crm';

  const { data: activitiesRes, isLoading, refetch, isFetching } = useGetCrmActivitiesQuery({
    companyId,
    activityType: selectedType || undefined,
    entityType: selectedEntityType || undefined,
  });

  const toArray = (res) => {
    if (Array.isArray(res)) return res;
    if (Array.isArray(res?.data)) return res.data;
    if (Array.isArray(res?.data?.content)) return res.data.content;
    return [];
  };

  const activities = toArray(activitiesRes);

  const { activities: actPerms } = useCrmPermissions();

  return (
    <div className="flex flex-col h-full bg-zinc-50/50 dark:bg-[#0F1117]">
      <TasksActivitiesHeader
        activeTab="activities"
        actions={
          actPerms.canCreate ? (
            <button
              type="button"
              onClick={() => setIsLogOpen(true)}
              className="btn-primary flex items-center gap-1.5 text-xs font-semibold h-8 px-3.5 cursor-pointer rounded-lg shadow-sm"
            >
              <Plus size={15} />
              <span>Log Activity</span>
            </button>
          ) : null
        }
      />

      <div className="flex-1 p-6 overflow-y-auto flex flex-col gap-5 min-h-0">
        {/* Filter toolbar */}
        <div className="bg-white dark:bg-[#161922] p-4 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] shadow-2xs flex flex-col sm:flex-row sm:items-center justify-between gap-3 shrink-0">
          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2">
              <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5]">Activity Type</span>
              <Select
                value={selectedType}
                onChange={(e) => setSelectedType(e.target.value)}
                className="w-48"
              >
                <option value="">All Activity Types</option>
                <option value="CALL">Phone Calls</option>
                <option value="MEETING">Client Meetings</option>
                <option value="EMAIL">Email Threads</option>
                <option value="NOTE">Internal Notes</option>
              </Select>
            </div>

            <div className="flex items-center gap-2">
              <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5]">Related To</span>
              <Select
                value={selectedEntityType}
                onChange={(e) => setSelectedEntityType(e.target.value)}
                className="w-44"
              >
                <option value="">All Records</option>
                <option value="LEAD">Leads</option>
                <option value="CONTACT">Contacts</option>
                <option value="OPPORTUNITY">Opportunities</option>
                <option value="ACCOUNT">Accounts</option>
              </Select>
            </div>
          </div>

          <button
            type="button"
            onClick={() => refetch()}
            disabled={isFetching}
            className="h-8 px-3 text-xs font-semibold text-zinc-600 dark:text-[#A0A6B5] hover:text-zinc-900 dark:hover:text-[#E6E8EE] bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg hover:bg-zinc-50 dark:hover:bg-[#222736] transition-colors flex items-center gap-1.5 active:scale-95 shadow-2xs cursor-pointer"
            title="Refresh Timeline"
          >
            <RefreshCw size={13} className={isFetching ? 'animate-spin' : ''} />
            <span>Refresh</span>
          </button>
        </div>

        <div className="bg-white dark:bg-[#161922] p-6 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] shadow-sm flex-1">
          {isLoading ? (
            <div className="p-12 text-center text-xs text-zinc-400">Loading activity timeline...</div>
          ) : activities.length === 0 ? (
            <div className="p-16 text-center text-xs text-zinc-400 space-y-3">
              <Clock size={36} className="mx-auto text-zinc-300 dark:text-zinc-600" />
              <p className="text-sm font-semibold text-zinc-700 dark:text-[#E6E8EE]">No customer activities logged yet</p>
              <p className="text-xs text-zinc-500">Record phone calls, in-person meetings, and email threads to establish an audit trail.</p>
              <button
                onClick={() => setIsLogOpen(true)}
                className="btn-primary inline-flex items-center gap-1.5 text-xs font-semibold"
              >
                <Plus size={13} />
                <span>Log First Interaction</span>
              </button>
            </div>
          ) : (
            <div className="relative pl-6 space-y-6 before:absolute before:left-2.5 before:top-3 before:bottom-3 before:w-0.5 before:bg-zinc-200 dark:before:bg-[#2A2F3D]">
              {activities.map((a) => {
                let Icon = FileText;
                let iconBg = 'bg-primary/10 text-primary';
                if (a.activityType === 'CALL') {
                  Icon = Phone;
                  iconBg = 'bg-blue-500/10 text-blue-500';
                } else if (a.activityType === 'MEETING') {
                  Icon = Users;
                  iconBg = 'bg-emerald-500/10 text-emerald-500';
                } else if (a.activityType === 'EMAIL') {
                  Icon = Mail;
                  iconBg = 'bg-[var(--color-primary-light)] text-[var(--color-primary)]';
                }

                const linkedType = (a.relatedEntityType || a.entityType || '').toUpperCase();
                const linkedId = a.relatedEntityId || a.entityId;
                const linkedName = a.relatedEntityName;
                const targetPath =
                  linkedType === 'OPPORTUNITY'
                    ? `${crmBase}/opportunities`
                    : linkedType === 'LEAD' && linkedId
                    ? `${crmBase}/leads/${linkedId}`
                    : linkedType === 'ACCOUNT' && linkedId
                    ? `${crmBase}/accounts/${linkedId}`
                    : linkedType === 'CONTACT'
                    ? `${crmBase}/contacts`
                    : null;

                return (
                  <div key={a.id} className="relative group">
                    <div className={`absolute -left-6 top-1 p-1 rounded-full ring-4 ring-white dark:ring-[#161922] ${iconBg}`}>
                      <Icon size={12} />
                    </div>
                    <div className="p-4 bg-zinc-50 dark:bg-[#1C202B] rounded-xl border border-zinc-200 dark:border-[#2A2F3D] space-y-1.5">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="flex flex-wrap items-center gap-2 min-w-0">
                          <span className="font-bold text-xs text-zinc-900 dark:text-white">{a.subject}</span>
                          {a.isAutomated && (
                            <span className="inline-flex items-center gap-1 px-1.5 py-0.5 rounded text-[10px] font-semibold bg-amber-500/10 text-amber-600 dark:text-amber-400">
                              <Bot size={11} />
                              <span>Automated</span>
                            </span>
                          )}
                          {linkedType && (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[10px] font-semibold bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] text-zinc-600 dark:text-[#A0A6B5]">
                              <span className="font-bold uppercase text-zinc-700 dark:text-[#E6E8EE]">{linkedType}</span>
                              {linkedName && (
                                <>
                                  <span>•</span>
                                  {targetPath ? (
                                    <button
                                      type="button"
                                      onClick={() => navigate(targetPath)}
                                      className="text-primary hover:underline font-semibold truncate max-w-[200px]"
                                      title={linkedName}
                                    >
                                      {linkedName}
                                    </button>
                                  ) : (
                                    <span className="font-semibold text-zinc-800 dark:text-zinc-200 truncate max-w-[200px]">
                                      {linkedName}
                                    </span>
                                  )}
                                </>
                              )}
                            </span>
                          )}
                        </div>
                        <span className="text-[11px] font-mono text-zinc-400 shrink-0">
                          {new Date(a.activityAt || a.createdAt || Date.now()).toLocaleString()}
                        </span>
                      </div>
                      {a.description && (
                        <p className="text-xs text-zinc-600 dark:text-[#A0A6B5] whitespace-pre-line leading-relaxed">
                          {a.description}
                        </p>
                      )}
                      <div className="flex flex-wrap items-center gap-4 text-[11px] text-zinc-500 pt-1">
                        <span>Type: <strong className="uppercase">{a.activityType}</strong></span>
                        {(a.callOutcome || a.outcome) && (
                          <span>Outcome: <strong className="text-zinc-700 dark:text-[#E6E8EE]">{(a.callOutcome || a.outcome).replace(/_/g, ' ')}</strong></span>
                        )}
                        {a.durationMinutes > 0 && (
                          <span>Duration: <strong className="text-zinc-700 dark:text-[#E6E8EE]">{a.durationMinutes} mins</strong></span>
                        )}
                        {(a.performedByName || a.createdByName) && (
                          <span>By: <strong className="text-zinc-700 dark:text-[#E6E8EE]">{a.performedByName || a.createdByName}</strong></span>
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>

      <ActivityFormModal
        isOpen={isLogOpen}
        onClose={() => setIsLogOpen(false)}
        companyId={companyId}
        onSuccess={() => refetch()}
      />
    </div>
  );
}
