import React, { useState, useEffect, useMemo } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import {
  Plus,
  Search,
  Filter,
  Play,
  Zap,
  Clock,
  Webhook,
  MoreVertical,
  Trash2,
  ExternalLink,
  Layers,
  ArrowRight,
  Shield,
  Power,
} from 'lucide-react';
import automationApi from '../api/automationApi.js';
import WorkflowStatusBadge from '../components/common/WorkflowStatusBadge.jsx';
import { LoadingState, ErrorState, EmptyWorkflowsState } from '../components/common/EmptyState.jsx';
import { WORKFLOW_STATUSES } from '../constants/nodeTypes.js';
import { useAppDispatch } from '../../../app/hooks.js';
import { addAlert } from '../../notifications/notificationSlice.js';
import { confirmDialog } from '../../../utils/confirmDialog.jsx';

export function AutomationListPage() {
  const navigate = useNavigate();
  const dispatch = useAppDispatch();
  const { companyId } = useParams();
  const [searchParams] = useSearchParams();

  const [workflows, setWorkflows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [searchQuery, setSearchQuery] = useState('');
  const [selectedStatus, setSelectedStatus] = useState('ALL');

  // Modal State
  const [isCreateOpen, setIsCreateOpen] = useState(false);
  const [createName, setCreateName] = useState('');
  const [createDesc, setCreateDesc] = useState('');
  const [createTriggerType, setCreateTriggerType] = useState('ERP_EVENT');
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState(null);

  useEffect(() => {
    if (searchParams.get('new') === 'true') {
      const docType = searchParams.get('documentType') || 'Document';
      setCreateName(`Post-Approval: ${docType} Automation`);
      setCreateDesc(`Event automation pipeline triggered when a ${docType} is approved in Workflow & Approvals.`);
      setCreateTriggerType('ERP_EVENT');
      setIsCreateOpen(true);
    }
  }, [searchParams]);

  const fetchWorkflows = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await automationApi.getWorkflows({
        status: selectedStatus,
        search: searchQuery,
        companyId,
      });
      // Page response or list
      const list = res?.data?.content || res?.data || res?.content || res || [];
      setWorkflows(Array.isArray(list) ? list : []);
    } catch (err) {
      console.error('Error fetching workflows:', err);
      setError(err?.response?.data?.message || err.message || 'Failed to load workflows.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const timer = setTimeout(() => {
      fetchWorkflows();
    }, 250);
    return () => clearTimeout(timer);
  }, [searchQuery, selectedStatus, companyId]);

  const handleCreate = async (e) => {
    e.preventDefault();
    if (!createName.trim()) {
      setCreateError('Workflow name is required.');
      return;
    }

    setCreating(true);
    setCreateError(null);
    try {
      const payload = {
        name: createName.trim(),
        description: createDesc.trim(),
        triggerType: createTriggerType,
      };

      const res = await automationApi.createWorkflow(payload, { companyId });
      const newWf = res?.data || res;
      setIsCreateOpen(false);
      setCreateName('');
      setCreateDesc('');

      // Navigate to builder
      const targetId = newWf.id;
      const editorUrl = companyId ? `/company/${companyId}/automation/workflows/${targetId}` : `/automation/workflows/${targetId}`;
      navigate(editorUrl);
    } catch (err) {
      setCreateError(err?.response?.data?.message || err.message || 'Failed to create workflow.');
    } finally {
      setCreating(false);
    }
  };

  const handleDelete = async (id, name, e) => {
    e.stopPropagation();
    const confirmed = await confirmDialog({
      title: 'Delete Automation Workflow?',
      message: `Are you sure you want to delete "${name}"?`,
      details: 'All draft and version history metadata for this workflow will be removed.',
      confirmLabel: 'Yes, Delete',
      cancelLabel: 'Cancel',
      isDestructive: true,
    });
    if (!confirmed) return;

    try {
      await automationApi.deleteWorkflow(id, { companyId });
      setWorkflows((prev) => prev.filter((w) => w.id !== id));
      dispatch(addAlert({ type: 'success', message: `Workflow "${name}" deleted successfully.` }));
    } catch (err) {
      const errMsg = err?.response?.data?.message || err.message || 'Unknown error';
      dispatch(addAlert({ type: 'error', message: `Delete failed: ${errMsg}` }));
    }
  };

  const handleToggleActive = async (wf, e) => {
    e.stopPropagation();
    try {
      const res = await automationApi.toggleWorkflowActive(wf.id, { companyId });
      const updated = res?.data || res;
      if (updated?.id) {
        setWorkflows((prev) => prev.map((item) => (item.id === wf.id ? { ...item, ...updated } : item)));
        dispatch(addAlert({
          type: 'success',
          message: `Workflow "${wf.name}" is now ${updated.status}.`,
        }));
      }
    } catch (err) {
      const errMsg = err?.response?.data?.message || err.message || 'Failed to update workflow status';
      dispatch(addAlert({ type: 'error', message: errMsg }));
    }
  };

  const getTriggerIcon = (type) => {
    switch (type) {
      case 'WEBHOOK':
        return <Webhook className="w-3.5 h-3.5 text-purple-500" />;
      case 'SCHEDULE':
        return <Clock className="w-3.5 h-3.5 text-sky-500" />;
      case 'MANUAL':
        return <Play className="w-3.5 h-3.5 text-slate-500" />;
      case 'ERP_EVENT':
      default:
        return <Zap className="w-3.5 h-3.5 text-amber-500" />;
    }
  };

  return (
    <div className="w-full min-h-screen bg-slate-50/60 dark:bg-slate-950 p-6 space-y-6">
      {/* Top Banner & Actions */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 mb-1">
            <span className="text-xs font-semibold px-2 py-0.5 rounded bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 border border-indigo-500/20">
              Automation Studio
            </span>
          </div>
          <h1 className="text-xl font-bold text-slate-900 dark:text-slate-100 flex items-center gap-2.5">
            <span className="p-2 bg-indigo-600 text-white rounded-xl shadow-xs">⚡</span>
            Automation Studio
          </h1>
          <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">
            Build, publish, and inspect automated workflows across Mark2 CloudERP modules and external APIs.
          </p>
        </div>

        <div className="flex items-center gap-2 self-start md:self-auto">
          <button
            onClick={() => {
              const target = companyId ? `/company/${companyId}/automation/executions` : '/automation/executions';
              navigate(target);
            }}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 text-slate-700 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-slate-800 text-xs font-semibold rounded-xl shadow-xs transition-all"
          >
            <Clock className="w-4 h-4 text-indigo-500" /> Execution Logs
          </button>
          <button
            onClick={() => setIsCreateOpen(true)}
            className="inline-flex items-center gap-2 px-4 py-2 bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-semibold rounded-xl shadow-xs transition-all"
          >
            <Plus className="w-4 h-4" /> New Workflow
          </button>
        </div>
      </div>

      {/* Filter and Search Bar */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3 bg-white dark:bg-slate-900 p-3 rounded-2xl border border-slate-200/80 dark:border-slate-800 shadow-xs">
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
          <input
            type="text"
            placeholder="Search by workflow name..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            className="w-full pl-9 pr-3 py-1.5 text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 placeholder:text-slate-400 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
        </div>

        {/* Status Tabs */}
        <div className="flex items-center gap-1 bg-slate-100 dark:bg-slate-800 p-1 rounded-xl self-start sm:self-auto">
          {['ALL', 'ACTIVE', 'DRAFT', 'INACTIVE'].map((st) => (
            <button
              key={st}
              onClick={() => setSelectedStatus(st)}
              className={`px-3 py-1 text-xs font-medium rounded-lg transition-all ${
                selectedStatus === st
                  ? 'bg-white dark:bg-slate-900 text-indigo-600 dark:text-indigo-400 shadow-xs'
                  : 'text-slate-500 hover:text-slate-700 dark:text-slate-400'
              }`}
            >
              {st}
            </button>
          ))}
        </div>
      </div>

      {/* Workflow Grid */}
      {loading ? (
        <LoadingState message="Loading automation workflows..." />
      ) : error ? (
        <ErrorState title="Failed to load workflows" message={error} onRetry={fetchWorkflows} />
      ) : workflows.length === 0 ? (
        <EmptyWorkflowsState onCreateNew={() => setIsCreateOpen(true)} />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {workflows.map((wf) => {
            const editorPath = companyId ? `/company/${companyId}/automation/workflows/${wf.id}` : `/automation/workflows/${wf.id}`;
            return (
              <div
                key={wf.id}
                onClick={() => navigate(editorPath)}
                className="group p-5 bg-white dark:bg-slate-900 border border-slate-200/80 dark:border-slate-800 rounded-2xl shadow-xs hover:shadow-md hover:border-indigo-400 dark:hover:border-indigo-500 transition-all cursor-pointer flex flex-col justify-between"
              >
                <div className="space-y-3">
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <div className="p-1.5 rounded-lg bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700">
                        {getTriggerIcon(wf.triggerType)}
                      </div>
                      <h3 className="font-semibold text-sm text-slate-800 dark:text-slate-100 group-hover:text-indigo-600 dark:group-hover:text-indigo-400 transition-colors truncate max-w-[200px]">
                        {wf.name}
                      </h3>
                    </div>
                    <div className="flex items-center gap-1.5 shrink-0">
                      {(wf.systemDefault || wf.sourceTemplateId || wf.templateKey) && (
                        <span
                          className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-semibold bg-indigo-50 text-indigo-700 dark:bg-indigo-950/60 dark:text-indigo-300 border border-indigo-200/70 dark:border-indigo-800/50"
                          title="Cloned from SystemAdmin Default Workflow Template — you can customize or toggle it for your company without changing the global master."
                        >
                          <Shield className="w-2.5 h-2.5" />
                          System Default
                        </span>
                      )}
                      <WorkflowStatusBadge status={wf.status} size="xs" />
                    </div>
                  </div>

                  <p className="text-xs text-slate-500 dark:text-slate-400 line-clamp-2 min-h-[32px]">
                    {wf.description || 'No description provided.'}
                  </p>

                  <div className="flex items-center gap-2 pt-1 text-[11px] text-slate-400">
                    <span className="font-mono bg-slate-100 dark:bg-slate-800 px-1.5 py-0.5 rounded text-slate-600 dark:text-slate-300">
                      {wf.triggerType}
                    </span>
                    <span>•</span>
                    <span>
                      {wf.publishedVersion ? `Version ${wf.publishedVersion}` : 'Unpublished Draft'}
                    </span>
                  </div>
                </div>

                <div className="pt-4 mt-4 border-t border-slate-100 dark:border-slate-800/80 flex items-center justify-between text-xs text-slate-400">
                  <span>Updated {new Date(wf.updatedAt || wf.createdAt).toLocaleDateString()}</span>
                  <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity">
                    {wf.publishedVersion != null && wf.status !== WORKFLOW_STATUSES.ARCHIVED && (
                      <button
                        type="button"
                        onClick={(e) => handleToggleActive(wf, e)}
                        className="p-1.5 hover:text-indigo-600 rounded-lg hover:bg-indigo-50 dark:hover:bg-indigo-950/40 transition-colors"
                        title={wf.status === WORKFLOW_STATUSES.ACTIVE ? 'Pause Workflow' : 'Activate Workflow'}
                      >
                        <Power className="w-3.5 h-3.5" />
                      </button>
                    )}
                    <button
                      onClick={(e) => handleDelete(wf.id, wf.name, e)}
                      className="p-1.5 hover:text-rose-600 rounded-lg hover:bg-rose-50 dark:hover:bg-rose-950/40 transition-colors"
                      title="Delete Workflow"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                    <span className="text-indigo-600 dark:text-indigo-400 flex items-center font-medium pl-1">
                      Open <ArrowRight className="w-3 h-3 ml-0.5" />
                    </span>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Create Workflow Modal */}
      {isCreateOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-xs">
          <div className="w-full max-w-md bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-2xl shadow-xl flex flex-col p-6 space-y-4 animate-in fade-in zoom-in-95 duration-150">
            <div>
              <h3 className="text-base font-bold text-slate-800 dark:text-slate-100">
                Create Automation Workflow
              </h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Define basic metadata and choose an entry trigger.
              </p>
            </div>

            {createError && (
              <div className="p-3 bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 rounded-xl text-xs text-rose-600 dark:text-rose-400">
                {createError}
              </div>
            )}

            <form onSubmit={handleCreate} className="space-y-3.5">
              <div className="space-y-1">
                <label className="text-xs font-medium text-slate-700 dark:text-slate-300">
                  Workflow Name <span className="text-rose-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g., High-Value Sales Order Approval"
                  value={createName}
                  onChange={(e) => setCreateName(e.target.value)}
                  className="w-full px-3 py-1.5 text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                />
              </div>

              <div className="space-y-1">
                <label className="text-xs font-medium text-slate-700 dark:text-slate-300">
                  Description
                </label>
                <textarea
                  rows={3}
                  placeholder="Describe when and why this workflow runs..."
                  value={createDesc}
                  onChange={(e) => setCreateDesc(e.target.value)}
                  className="w-full p-2.5 text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-indigo-500 font-sans"
                />
              </div>

              <div className="space-y-1">
                <label className="text-xs font-medium text-slate-700 dark:text-slate-300">
                  Entry Trigger Type
                </label>
                <select
                  value={createTriggerType}
                  onChange={(e) => setCreateTriggerType(e.target.value)}
                  className="w-full px-3 py-1.5 text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                >
                  <option value="ERP_EVENT">ERP Domain Event (e.g. Sales, Inventory)</option>
                  <option value="WEBHOOK">Inbound Webhook</option>
                  <option value="SCHEDULE">Periodic Schedule (Cron)</option>
                  <option value="MANUAL">Manual Trigger Only</option>
                </select>
              </div>

              <div className="pt-3 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsCreateOpen(false)}
                  className="px-3.5 py-1.5 text-xs font-medium text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 rounded-lg"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={creating}
                  className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-lg shadow-sm disabled:opacity-50"
                >
                  {creating ? 'Creating...' : 'Create & Open Canvas'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}

export default AutomationListPage;
