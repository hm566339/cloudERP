import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import automationApi from '../api/automationApi.js';
import { LoadingState, ErrorState, EmptyWorkflowsState } from '../components/common/EmptyState.jsx';
import AutomationStudioHeader from '../components/studio/AutomationStudioHeader.jsx';
import AutomationFilterToolbar from '../components/studio/AutomationFilterToolbar.jsx';
import WorkflowFolderSection from '../components/studio/WorkflowFolderSection.jsx';
import WorkflowFolderGrid from '../components/studio/WorkflowFolderGrid.jsx';
import CreateWorkflowModal from '../components/studio/CreateWorkflowModal.jsx';
import {
  DEFAULT_WORKFLOW_FOLDERS,
  getWorkflowFolderOverrides,
  setWorkflowFolderOverride,
  getCustomFolders,
  addCustomFolder,
  getCollapsedFolders,
  setFolderCollapsed,
  getFolderOptionsForCompany,
  groupWorkflowsByFolder,
  deleteCustomFolder,
} from '../utils/workflowFolders.js';
import { useAppDispatch } from '../../../app/hooks.js';
import { useAuth } from '../../../hooks/useAuth.js';
import { addAlert } from '../../notifications/notificationSlice.js';
import { confirmDialog } from '../../../utils/confirmDialog.jsx';
import { invalidateSalesNavigationCache } from '../../../components/module-tabs/salesWorkflowTabOrdering.js';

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
  const [openedFolder, setOpenedFolder] = useState(null);

  // Tenant-scoped folder state
  const [folderOverrides, setFolderOverrides] = useState(() =>
    getWorkflowFolderOverrides(effectiveCompanyId)
  );
  const [customFolders, setCustomFolders] = useState(() =>
    getCustomFolders(effectiveCompanyId)
  );
  const [collapsedFolders, setCollapsedFolders] = useState(() =>
    getCollapsedFolders(effectiveCompanyId)
  );

  useEffect(() => {
    setFolderOverrides(getWorkflowFolderOverrides(effectiveCompanyId));
    setCustomFolders(getCustomFolders(effectiveCompanyId));
    setCollapsedFolders(getCollapsedFolders(effectiveCompanyId));
    setOpenedFolder(null);
  }, [effectiveCompanyId]);

  const availableFolders = useMemo(
    () => getFolderOptionsForCompany(effectiveCompanyId),
    [effectiveCompanyId, customFolders]
  );

  // Create Modal State
  const [isCreateOpen, setIsCreateOpen] = useState(false);
  const [createName, setCreateName] = useState('');
  const [createDesc, setCreateDesc] = useState('');
  const [createTriggerType, setCreateTriggerType] = useState('ERP_EVENT');
  const [createFolder, setCreateFolder] = useState('General');
  const [customFolderInput, setCustomFolderInput] = useState('');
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
      setCreateFolder(DEFAULT_WORKFLOW_FOLDERS.includes('Sales') ? 'Sales' : 'General');
      setIsCreateOpen(true);
    }
  }, [searchParams]);

  const fetchWorkflows = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [wfRes, foldersRes] = await Promise.allSettled([
        automationApi.getWorkflows({
          size: 200,
          status: selectedStatus,
          search: searchQuery,
          companyId: effectiveCompanyId || undefined,
        }),
        automationApi.getFolders({
          companyId: effectiveCompanyId || undefined,
        }),
      ]);

      if (wfRes.status === 'fulfilled') {
        const res = wfRes.value;
        const list = res?.data?.content || res?.data || res?.content || res || [];
        setWorkflows(Array.isArray(list) ? list : []);
      } else {
        throw wfRes.reason;
      }

      if (foldersRes.status === 'fulfilled') {
        const backendFolders = foldersRes.value?.data || foldersRes.value || [];
        if (Array.isArray(backendFolders)) {
          let nextCustom = getCustomFolders(effectiveCompanyId);
          backendFolders.forEach((f) => {
            nextCustom = addCustomFolder(effectiveCompanyId, f);
          });
          setCustomFolders(nextCustom);
        }
      }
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

  const filteredWorkflows = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return workflows.filter((wf) => {
      const statusMatch =
        selectedStatus === 'ALL' ||
        String(wf.status || '').toUpperCase() === selectedStatus;
      const searchMatch =
        !q ||
        String(wf.name || '').toLowerCase().includes(q) ||
        String(wf.description || '').toLowerCase().includes(q);
      return statusMatch && searchMatch;
    });
  }, [workflows, searchQuery, selectedStatus]);

  const folderGroups = useMemo(
    () =>
      groupWorkflowsByFolder(filteredWorkflows, {
        folderOverrides,
        customFolders,
      }),
    [filteredWorkflows, folderOverrides, customFolders]
  );

  const buildAutomationUrl = (subPath) =>
    effectiveCompanyId ? `/company/${effectiveCompanyId}${subPath}` : subPath;

  const handleCreateFolder = async (folderName) => {
    const trimmed = String(folderName || '').trim();
    if (!trimmed) return;
    try {
      await automationApi.createFolder(trimmed, { companyId: effectiveCompanyId || undefined });
    } catch (err) {
      const msg = err?.response?.data?.message;
      if (msg && msg.toLowerCase().includes('already exists')) {
        dispatch(addAlert({ type: 'warning', message: msg }));
        return;
      }
    }
    const nextCustom = addCustomFolder(effectiveCompanyId, trimmed);
    setCustomFolders(nextCustom);
    dispatch(addAlert({ type: 'success', message: `Folder "${trimmed}" added.` }));
  };

  const handleMoveToFolder = async (workflowId, targetFolder) => {
    try {
      await automationApi.updateWorkflowFolder(workflowId, targetFolder, {
        companyId: effectiveCompanyId || undefined,
      });
      setWorkflows((prev) =>
        prev.map((w) => (w.id === workflowId ? { ...w, folderName: targetFolder } : w))
      );
    } catch (err) {
      const errMsg = err?.response?.data?.message || err.message || 'Failed to update folder';
      dispatch(addAlert({ type: 'error', message: errMsg }));
      return;
    }
    const nextOverrides = setWorkflowFolderOverride(effectiveCompanyId, workflowId, targetFolder);
    setFolderOverrides(nextOverrides);
    dispatch(addAlert({ type: 'success', message: `Moved workflow to "${targetFolder}".` }));
  };

  const handleToggleFolder = (folderName) => {
    const nextCollapsed = setFolderCollapsed(
      effectiveCompanyId,
      folderName,
      !collapsedFolders[folderName]
    );
    setCollapsedFolders(nextCollapsed);
  };

  const handleDeleteFolder = async (folderName) => {
    const confirmed = await confirmDialog({
      title: `Delete Folder "${folderName}"?`,
      message: `Are you sure you want to remove the "${folderName}" folder?`,
      details: 'Workflows inside this folder will NOT be deleted — they will be moved safely to General.',
      confirmLabel: 'Yes, Delete Folder',
      cancelLabel: 'Cancel',
      isDestructive: true,
    });
    if (!confirmed) return;

    try {
      await automationApi.deleteFolder(folderName, { companyId: effectiveCompanyId || undefined });
    } catch (err) {
      const errMsg = err?.response?.data?.message || err.message || 'Failed to delete folder';
      dispatch(addAlert({ type: 'error', message: errMsg }));
      return;
    }

    const result = deleteCustomFolder(effectiveCompanyId, folderName);
    setCustomFolders(result.customFolders);
    setFolderOverrides(result.folderOverrides);
    setCollapsedFolders(result.collapsedFolders);
    if (openedFolder === folderName) {
      setOpenedFolder(null);
    }
    setWorkflows((prev) =>
      prev.map((w) =>
        String(w.folderName || '').trim().toLowerCase() === folderName.trim().toLowerCase()
          ? { ...w, folderName: 'General' }
          : w
      )
    );
    dispatch(
      addAlert({
        type: 'success',
        message: `Folder "${folderName}" deleted. Workflows moved to General.`,
      })
    );
  };

  const handleCreate = async (e) => {
    e.preventDefault();
    if (!createName.trim()) {
      setCreateError('Workflow name is required.');
      return;
    }

    const resolvedFolder =
      createFolder === '__CUSTOM__' ? customFolderInput.trim() || 'General' : createFolder;

    setCreating(true);
    setCreateError(null);
    try {
      if (createFolder === '__CUSTOM__' && customFolderInput.trim()) {
        setCustomFolders(addCustomFolder(effectiveCompanyId, customFolderInput.trim()));
      }

      const payload = {
        name: createName.trim(),
        description: createDesc.trim(),
        triggerType: createTriggerType,
        folderName: resolvedFolder,
        triggerConfig: JSON.stringify({ folder: resolvedFolder }),
      };

      const res = await automationApi.createWorkflow(payload, {
        companyId: effectiveCompanyId || undefined,
      });
      const newWf = res?.data || res;
      if (newWf?.id && resolvedFolder) {
        setFolderOverrides(setWorkflowFolderOverride(effectiveCompanyId, newWf.id, resolvedFolder));
      }
      invalidateSalesNavigationCache(effectiveCompanyId);
      setIsCreateOpen(false);
      setCreateName('');
      setCreateDesc('');
      setCustomFolderInput('');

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
      invalidateSalesNavigationCache(effectiveCompanyId);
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
        invalidateSalesNavigationCache(effectiveCompanyId);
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
    <div className="flex flex-col flex-1 min-h-[calc(100vh-7.5rem)] bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
      <AutomationStudioHeader
        onOpenExecutions={() => navigate(buildAutomationUrl('/automation/executions'))}
        onCreateNew={() => setIsCreateOpen(true)}
      />

      <div className="flex-1 flex flex-col p-4 sm:p-6 space-y-4">
        <AutomationFilterToolbar
          searchQuery={searchQuery}
          onSearchChange={setSearchQuery}
          selectedStatus={selectedStatus}
          onStatusChange={setSelectedStatus}
          onCreateFolder={handleCreateFolder}
        />

        {loading ? (
          <LoadingState message="Loading automation workflows..." />
        ) : error ? (
          <ErrorState title="Failed to load workflows" message={error} onRetry={fetchWorkflows} />
        ) : folderGroups.length === 0 ? (
          workflows.length > 0 ? (
            <div className="w-full max-w-md mx-auto my-12 p-8 bg-white dark:bg-[#161922] border border-dashed border-zinc-300 dark:border-[#2A2F3D] rounded-xl text-center space-y-3">
              <h3 className="text-sm font-semibold text-zinc-900 dark:text-[#E6E8EE]">
                No Matching Workflows
              </h3>
              <p className="text-xs text-zinc-500 dark:text-[#A0A6B5]">
                No workflows match your current search query or status filter.
              </p>
              <button
                type="button"
                onClick={() => {
                  setSearchQuery('');
                  setSelectedStatus('ALL');
                }}
                className="inline-flex items-center px-3 py-1.5 text-xs font-medium text-zinc-700 dark:text-[#E6E8EE] bg-zinc-100 dark:bg-[#222736] hover:bg-zinc-200 dark:hover:bg-[#2A2F3D] rounded-lg transition-colors cursor-pointer"
              >
                Clear Filters
              </button>
            </div>
          ) : (
            <EmptyWorkflowsState onCreateNew={() => setIsCreateOpen(true)} />
          )
        ) : searchQuery.trim() && !openedFolder ? (
          <div className="space-y-4">
            {folderGroups.map(({ folder, workflows: groupWorkflows }) => (
              <WorkflowFolderSection
                key={folder}
                folder={folder}
                workflows={groupWorkflows}
                isCollapsed={Boolean(collapsedFolders[folder])}
                onToggleCollapse={handleToggleFolder}
                onDeleteFolder={handleDeleteFolder}
                availableFolders={availableFolders}
                onOpenWorkflow={(item) =>
                  navigate(buildAutomationUrl(`/automation/workflows/${item.id}`))
                }
                onToggleActive={handleToggleActive}
                onDeleteWorkflow={handleDelete}
                onViewLogs={handleViewLogs}
                onMoveToFolder={handleMoveToFolder}
              />
            ))}
          </div>
        ) : (
          <WorkflowFolderGrid
            folderGroups={folderGroups}
            openedFolder={openedFolder}
            availableFolders={availableFolders}
            onOpenFolder={(folderName) => setOpenedFolder(folderName)}
            onCloseFolder={() => setOpenedFolder(null)}
            onDeleteFolder={handleDeleteFolder}
            onCreateInFolder={(folderName) => {
              setCreateFolder(folderName);
              setIsCreateOpen(true);
            }}
            onOpenWorkflow={(item) =>
              navigate(buildAutomationUrl(`/automation/workflows/${item.id}`))
            }
            onToggleActive={handleToggleActive}
            onDeleteWorkflow={handleDelete}
            onViewLogs={handleViewLogs}
            onMoveToFolder={handleMoveToFolder}
          />
        )}
      </div>

      <CreateWorkflowModal
        isOpen={isCreateOpen}
        name={createName}
        description={createDesc}
        triggerType={createTriggerType}
        folder={createFolder}
        customFolderName={customFolderInput}
        availableFolders={availableFolders}
        creating={creating}
        error={createError}
        onNameChange={setCreateName}
        onDescriptionChange={setCreateDesc}
        onTriggerTypeChange={setCreateTriggerType}
        onFolderChange={setCreateFolder}
        onCustomFolderNameChange={setCustomFolderInput}
        onClose={() => setIsCreateOpen(false)}
        onSubmit={handleCreate}
      />
    </div>
  );
}

export default AutomationListPage;
