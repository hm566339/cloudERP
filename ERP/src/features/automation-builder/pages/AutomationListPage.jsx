import React, { useState, useEffect, useCallback } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import automationApi from '../api/automationApi.js';
import { LoadingState, ErrorState, EmptyWorkflowsState } from '../components/common/EmptyState.jsx';
import AutomationStudioHeader from '../components/studio/AutomationStudioHeader.jsx';
import AutomationFilterToolbar from '../components/studio/AutomationFilterToolbar.jsx';
import WorkflowTemplateCard from '../components/studio/WorkflowTemplateCard.jsx';
import CreateWorkflowModal from '../components/studio/CreateWorkflowModal.jsx';
import { useAppDispatch } from '../../../app/hooks.js';
import { useAuth } from '../../../hooks/useAuth.js';
import { addAlert } from '../../notifications/notificationSlice.js';
import { confirmDialog } from '../../../utils/confirmDialog.jsx';

export function AutomationListPage() {
  const navigate = useNavigate();
  const dispatch = useAppDispatch();
  const { companyId: routeCompanyId } = useParams();
  const { activeCompanyId } = useAuth();
  const [searchParams] = useSearchParams();

  const effectiveCompanyId = routeCompanyId || activeCompanyId || null;

  const [workflows, setWorkflows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [searchQuery, setSearchQuery] = useState('');
  const [selectedStatus, setSelectedStatus] = useState('ALL');

  // Create Modal State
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
      setCreateDesc(
        `Event automation pipeline triggered when a ${docType} is approved in Workflow & Approvals.`
      );
      setCreateTriggerType('ERP_EVENT');
      setIsCreateOpen(true);
    }
  }, [searchParams]);

  const fetchWorkflows = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await automationApi.getWorkflows({
        status: selectedStatus,
        search: searchQuery,
        companyId: effectiveCompanyId || undefined,
      });
      const list = res?.data?.content || res?.data || res?.content || res || [];
      setWorkflows(Array.isArray(list) ? list : []);
    } catch (err) {
      console.error('Error fetching workflows:', err);
      setError(err?.response?.data?.message || err.message || 'Failed to load workflows.');
    } finally {
      setLoading(false);
    }
  }, [selectedStatus, searchQuery, effectiveCompanyId]);

  useEffect(() => {
    const timer = setTimeout(() => {
      fetchWorkflows();
    }, 200);
    return () => clearTimeout(timer);
  }, [fetchWorkflows]);

  const buildAutomationUrl = (subPath) =>
    effectiveCompanyId ? `/company/${effectiveCompanyId}${subPath}` : subPath;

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

      const res = await automationApi.createWorkflow(payload, {
        companyId: effectiveCompanyId || undefined,
      });
      const newWf = res?.data || res;
      setIsCreateOpen(false);
      setCreateName('');
      setCreateDesc('');

      navigate(buildAutomationUrl(`/automation/workflows/${newWf.id}`));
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
      await automationApi.deleteWorkflow(id, { companyId: effectiveCompanyId || undefined });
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
      const res = await automationApi.toggleWorkflowActive(wf.id, {
        companyId: effectiveCompanyId || undefined,
      });
      const updated = res?.data || res;
      if (updated?.id) {
        setWorkflows((prev) =>
          prev.map((item) => (item.id === wf.id ? { ...item, ...updated } : item))
        );
        dispatch(
          addAlert({
            type: 'success',
            message: `Workflow "${wf.name}" is now ${updated.status}.`,
          })
        );
      }
    } catch (err) {
      const errMsg = err?.response?.data?.message || err.message || 'Failed to update workflow status';
      dispatch(addAlert({ type: 'error', message: errMsg }));
    }
  };

  const handleViewLogs = (wf, e) => {
    e.stopPropagation();
    navigate(buildAutomationUrl(`/automation/executions?workflowId=${wf.id}`));
  };

  return (
    <div className="flex flex-col min-h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <AutomationStudioHeader
        onOpenExecutions={() => navigate(buildAutomationUrl('/automation/executions'))}
        onCreateNew={() => setIsCreateOpen(true)}
      />

      <div className="flex-1 p-4 sm:p-6 space-y-5">
        <AutomationFilterToolbar
          searchQuery={searchQuery}
          onSearchChange={setSearchQuery}
          selectedStatus={selectedStatus}
          onStatusChange={setSelectedStatus}
        />

        {loading ? (
          <LoadingState message="Loading automation workflows..." />
        ) : error ? (
          <ErrorState title="Failed to load workflows" message={error} onRetry={fetchWorkflows} />
        ) : workflows.length === 0 ? (
          <EmptyWorkflowsState onCreateNew={() => setIsCreateOpen(true)} />
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
            {workflows.map((wf) => (
              <WorkflowTemplateCard
                key={wf.id}
                workflow={wf}
                onOpen={(item) => navigate(buildAutomationUrl(`/automation/workflows/${item.id}`))}
                onToggleActive={handleToggleActive}
                onDelete={handleDelete}
                onViewLogs={handleViewLogs}
              />
            ))}
          </div>
        )}
      </div>

      <CreateWorkflowModal
        isOpen={isCreateOpen}
        name={createName}
        description={createDesc}
        triggerType={createTriggerType}
        creating={creating}
        error={createError}
        onNameChange={setCreateName}
        onDescriptionChange={setCreateDesc}
        onTriggerTypeChange={setCreateTriggerType}
        onClose={() => setIsCreateOpen(false)}
        onSubmit={handleCreate}
      />
    </div>
  );
}

export default AutomationListPage;
