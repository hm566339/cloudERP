import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Plus,
  RefreshCw,
  Edit2,
  Trash2,
  Power,
  Shield,
  Zap,
  Clock,
  Webhook,
  Play,
  X,
  CheckCircle2,
  AlertTriangle,
  Code2,
  ArrowRight,
  ArrowLeft,
  ChevronRight,
  FolderOpen,
  FolderPlus,
} from 'lucide-react';
import automationApi from '../../automation-builder/api/automationApi.js';
import { getNodeMetadata } from '../../automation-builder/registry/nodeRegistry.js';
import { serializeGraph, extractTriggerMetadata } from '../../automation-builder/utils/graphSerialization.js';
import {
  DEFAULT_WORKFLOW_FOLDERS,
  groupWorkflowsByFolder,
  inferWorkflowFolder,
} from '../../automation-builder/utils/workflowFolders.js';
import { ExplorerFolderIcon } from '../../automation-builder/components/studio/WorkflowFolderGrid.jsx';
import { useAppDispatch } from '../../../app/hooks.js';
import { addAlert } from '../../notifications/notificationSlice.js';
import { confirmDialog } from '../../../utils/confirmDialog.jsx';

const TRIGGER_NODE_MAP = {
  ERP_EVENT: 'trigger:event',
  WEBHOOK: 'trigger:webhook',
  SCHEDULE: 'trigger:schedule',
  MANUAL: 'trigger:manual',
};

const buildStarterTemplateGraph = (triggerTypeValue) => {
  const nodeType = TRIGGER_NODE_MAP[triggerTypeValue] || 'trigger:event';
  const meta = getNodeMetadata(nodeType);
  const starterNode = {
    id: 'trigger_1',
    type: 'automationNode',
    position: { x: 360, y: 80 },
    data: {
      id: 'trigger_1',
      nodeType: meta?.type || nodeType,
      label: meta?.label || 'Workflow Trigger',
      version: 1,
      configuration: { ...(meta?.defaultConfig || {}) },
    },
  };
  const { triggerType, triggerConfig } = extractTriggerMetadata([starterNode], triggerTypeValue);
  return {
    triggerType,
    triggerConfig: triggerConfig || '{"eventName":"QUOTATION_CREATED"}',
    draftGraph: JSON.stringify(serializeGraph([starterNode], [], {}), null, 2),
  };
};

const STARTER_GRAPH = JSON.stringify(
  {
    nodes: [
      {
        id: 'trigger_1',
        type: 'automationNode',
        position: { x: 320, y: 40 },
        data: {
          nodeType: 'trigger:event',
          label: 'ERP Domain Event',
          configuration: { eventType: 'QUOTATION_CREATED', filterExpression: '' },
        },
      },
      {
        id: 'notify_1',
        type: 'automationNode',
        position: { x: 320, y: 220 },
        data: {
          nodeType: 'connector:email',
          label: 'Send Email Notification',
          configuration: {
            channelName: 'Quotations & Sales',
            recipient: '{{ $trigger.customerEmail }}',
            subject: 'Quotation {{ $trigger.documentNumber }} Update',
            content:
              'Quotation {{ $trigger.documentNumber }} created by {{ $trigger.createdByName }}.',
          },
        },
      },
    ],
    edges: [
      {
        id: 'e1',
        source: 'trigger_1',
        target: 'notify_1',
        sourceHandle: 'default',
        targetHandle: 'default',
      },
    ],
  },
  null,
  2
);

const getTriggerIcon = (type) => {
  switch (type) {
    case 'WEBHOOK':
      return <Webhook className="w-3.5 h-3.5 text-[var(--color-primary)]" />;
    case 'SCHEDULE':
      return <Clock className="w-3.5 h-3.5 text-sky-500" />;
    case 'MANUAL':
      return <Play className="w-3.5 h-3.5 text-zinc-500" />;
    case 'ERP_EVENT':
    default:
      return <Zap className="w-3.5 h-3.5 text-amber-500" />;
  }
};

const safeParseGraphSummary = (draftGraph) => {
  try {
    const parsed = typeof draftGraph === 'string' ? JSON.parse(draftGraph) : draftGraph;
    const nodes = Array.isArray(parsed?.nodes) ? parsed.nodes.length : 0;
    const edges = Array.isArray(parsed?.edges) ? parsed.edges.length : 0;
    return { nodes, edges };
  } catch {
    return { nodes: 0, edges: 0 };
  }
};

const formatJsonPretty = (raw, fallback) => {
  if (!raw) return fallback;
  try {
    const parsed = typeof raw === 'string' ? JSON.parse(raw) : raw;
    return JSON.stringify(parsed, null, 2);
  } catch {
    return typeof raw === 'string' ? raw : fallback;
  }
};

export default function DefaultAutomationTemplatesPanel() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();

  const [templates, setTemplates] = useState([]);
  const [folders, setFolders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [syncing, setSyncing] = useState(false);
  const [syncSummary, setSyncSummary] = useState(null);
  const [openedFolderId, setOpenedFolderId] = useState(null);

  const [folderModalMode, setFolderModalMode] = useState(null); // 'create' | 'rename' | null
  const [editingFolder, setEditingFolder] = useState(null);
  const [folderFormName, setFolderFormName] = useState('');
  const [folderFormParentId, setFolderFormParentId] = useState('');
  const [folderFormError, setFolderFormError] = useState(null);
  const [savingFolder, setSavingFolder] = useState(false);

  const folderGroups = useMemo(() => groupWorkflowsByFolder(templates), [templates]);

  const effectiveFolders = useMemo(() => {
    if (Array.isArray(folders) && folders.length > 0) {
      const existingNames = new Set(folders.map((f) => String(f.name || '').trim().toLowerCase()));
      const missingVirtual = folderGroups
        .filter((g) => !existingNames.has(String(g.folder || '').trim().toLowerCase()))
        .map((g, idx) => ({
          id: `virtual:${g.folder}`,
          name: g.folder,
          parentFolderId: null,
          fullPath: g.folder,
          displayOrder: (folders.length + idx + 1) * 10,
          isSystemFolder: DEFAULT_WORKFLOW_FOLDERS.some((d) => d.toLowerCase() === g.folder.toLowerCase()),
          isVirtual: true,
        }));
      return missingVirtual.length > 0 ? [...folders, ...missingVirtual] : folders;
    }
    return folderGroups.map((g, idx) => ({
      id: `virtual:${g.folder}`,
      name: g.folder,
      parentFolderId: null,
      fullPath: g.folder,
      displayOrder: (idx + 1) * 10,
      isSystemFolder: DEFAULT_WORKFLOW_FOLDERS.some((d) => d.toLowerCase() === g.folder.toLowerCase()),
      isVirtual: true,
    }));
  }, [folders, folderGroups]);

  const folderById = useMemo(() => {
    const map = new Map();
    effectiveFolders.forEach((f) => map.set(f.id, f));
    return map;
  }, [effectiveFolders]);

  const openedFolder = useMemo(
    () => (openedFolderId ? folderById.get(openedFolderId) || null : null),
    [openedFolderId, folderById]
  );

  const breadcrumbTrail = useMemo(() => {
    if (!openedFolder) return [];
    const trail = [];
    const seen = new Set();
    let cursor = openedFolder;
    while (cursor && !seen.has(cursor.id)) {
      seen.add(cursor.id);
      trail.unshift(cursor);
      cursor = cursor.parentFolderId ? folderById.get(cursor.parentFolderId) || null : null;
    }
    return trail;
  }, [openedFolder, folderById]);

  const visibleSubfolders = useMemo(() => {
    const targetParentId = openedFolder ? openedFolder.id : null;
    return effectiveFolders.filter((f) => (f.parentFolderId || null) === targetParentId);
  }, [effectiveFolders, openedFolder]);

  const getTemplatesInFolder = useCallback(
    (folder) => {
      if (!folder) return [];
      return templates.filter((tpl) => {
        if (tpl.folderId && !folder.isVirtual) {
          return tpl.folderId === folder.id;
        }
        return !folder.parentFolderId && inferWorkflowFolder(tpl).toLowerCase() === folder.name.toLowerCase();
      });
    },
    [templates]
  );

  const openedFolderTemplates = useMemo(
    () => getTemplatesInFolder(openedFolder),
    [getTemplatesInFolder, openedFolder]
  );

  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingTemplate, setEditingTemplate] = useState(null);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState(null);

  const [name, setName] = useState('');
  const [templateKey, setTemplateKey] = useState('');
  const [description, setDescription] = useState('');
  const [triggerType, setTriggerType] = useState('ERP_EVENT');
  const [folderName, setFolderName] = useState('General');
  const [folderId, setFolderId] = useState('');
  const [movingTemplateId, setMovingTemplateId] = useState(null);
  const [triggerConfig, setTriggerConfig] = useState('{"eventName":"QUOTATION_CREATED"}');
  const [draftGraph, setDraftGraph] = useState(STARTER_GRAPH);
  const [isActive, setIsActive] = useState(true);

  const openBuilder = (templateId) => {
    if (!templateId) return;
    navigate(`/super-admin/workflow-templates/${templateId}`);
  };

  const fetchTemplates = useCallback(async () => {
    setLoading(true);
    try {
      const [templatesRes, foldersRes] = await Promise.all([
        automationApi.getAdminTemplates(),
        automationApi.getAdminTemplateFolders().catch(() => null),
      ]);
      const list = templatesRes?.data || templatesRes || [];
      setTemplates(Array.isArray(list) ? list : []);
      const folderList = foldersRes?.data || foldersRes;
      if (Array.isArray(folderList)) {
        setFolders(folderList);
      }
    } catch (err) {
      dispatch(
        addAlert({
          type: 'error',
          message:
            err?.response?.data?.message || err?.message || 'Failed to load default workflow templates.',
        })
      );
    } finally {
      setLoading(false);
    }
  }, [dispatch]);

  useEffect(() => {
    fetchTemplates();
  }, [fetchTemplates]);

  const resolveSelectedFolder = (targetFolderId, targetFolderName) => {
    if (targetFolderId) {
      const match = folderById.get(targetFolderId);
      if (match) return match;
    }
    const fallbackName = targetFolderName || 'General';
    return (
      effectiveFolders.find((f) => f.name.toLowerCase() === fallbackName.toLowerCase()) || {
        id: '',
        name: fallbackName,
        isVirtual: true,
      }
    );
  };

  const openCreateModal = () => {
    const initialFolder = openedFolder || resolveSelectedFolder(null, 'General');
    setEditingTemplate(null);
    setName('');
    setTemplateKey('');
    setDescription('');
    setTriggerType('ERP_EVENT');
    setFolderName(initialFolder.name || 'General');
    setFolderId(!initialFolder.isVirtual ? initialFolder.id : '');
    setTriggerConfig('{\n  "eventName": "QUOTATION_CREATED"\n}');
    setDraftGraph(STARTER_GRAPH);
    setIsActive(true);
    setFormError(null);
    setIsModalOpen(true);
  };

  const openJsonModal = (tpl, e) => {
    e?.stopPropagation?.();
    const resolved = resolveSelectedFolder(tpl.folderId, inferWorkflowFolder(tpl));
    setEditingTemplate(tpl);
    setName(tpl.name || '');
    setTemplateKey(tpl.templateKey || '');
    setDescription(tpl.description || '');
    setTriggerType(tpl.triggerType || 'ERP_EVENT');
    setFolderName(resolved.name || inferWorkflowFolder(tpl));
    setFolderId(!resolved.isVirtual ? resolved.id : '');
    setTriggerConfig(formatJsonPretty(tpl.triggerConfig, '{"eventName":"QUOTATION_CREATED"}'));
    setDraftGraph(formatJsonPretty(tpl.draftGraph, STARTER_GRAPH));
    setIsActive(tpl.status === 'ACTIVE');
    setFormError(null);
    setIsModalOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (!name.trim()) {
      setFormError('Template name is required.');
      return;
    }

    if (editingTemplate?.id) {
      try {
        if (triggerConfig.trim()) JSON.parse(triggerConfig);
      } catch {
        setFormError('Trigger Config must be valid JSON.');
        return;
      }

      try {
        JSON.parse(draftGraph);
      } catch {
        setFormError('Draft Graph must be valid JSON.');
        return;
      }
    }

    setSaving(true);
    setFormError(null);
    try {
      const selectedFolderObj = folderId ? folderById.get(folderId) : null;
      const resolvedFolderName = (selectedFolderObj?.name || folderName || 'General').trim();
      const resolvedFolderId = selectedFolderObj && !selectedFolderObj.isVirtual ? selectedFolderObj.id : undefined;

      if (editingTemplate?.id) {
        const payload = {
          name: name.trim(),
          templateKey: templateKey.trim() || undefined,
          description: description.trim(),
          folderName: resolvedFolderName,
          ...(resolvedFolderId ? { folderId: resolvedFolderId } : {}),
          triggerType,
          triggerConfig: triggerConfig.trim(),
          draftGraph: draftGraph.trim(),
          isActive,
        };
        await automationApi.updateAdminTemplate(editingTemplate.id, payload);
        dispatch(addAlert({ type: 'success', message: `Updated default template "${payload.name}".` }));
        setIsModalOpen(false);
        fetchTemplates();
      } else {
        const starter = buildStarterTemplateGraph(triggerType);
        const payload = {
          name: name.trim(),
          templateKey: templateKey.trim() || undefined,
          description: description.trim(),
          folderName: resolvedFolderName,
          ...(resolvedFolderId ? { folderId: resolvedFolderId } : {}),
          triggerType: starter.triggerType,
          triggerConfig: starter.triggerConfig,
          draftGraph: starter.draftGraph,
          isActive,
        };
        const res = await automationApi.createAdminTemplate(payload);
        const created = res?.data || res;
        dispatch(addAlert({ type: 'success', message: `Created default template "${payload.name}". Opening visual builder...` }));
        setIsModalOpen(false);
        if (created?.id) {
          openBuilder(created.id);
        } else {
          fetchTemplates();
        }
      }
    } catch (err) {
      setFormError(err?.response?.data?.message || err?.message || 'Failed to save template.');
    } finally {
      setSaving(false);
    }
  };

  const handleMoveToFolder = async (tpl, targetValue) => {
    const targetObj = folderById.get(targetValue) || resolveSelectedFolder(null, targetValue);
    const nextFolderName = String(targetObj?.name || targetValue || '').trim();
    const nextFolderId = targetObj && !targetObj.isVirtual ? targetObj.id : undefined;
    if (!tpl?.id || !nextFolderName) return;
    if (nextFolderId && tpl.folderId === nextFolderId) return;
    if (!nextFolderId && nextFolderName === inferWorkflowFolder(tpl)) return;

    setMovingTemplateId(tpl.id);
    try {
      const res = await automationApi.updateAdminTemplate(tpl.id, {
        folderName: nextFolderName,
        ...(nextFolderId ? { folderId: nextFolderId } : {}),
      });
      const updated = res?.data || res;
      setTemplates((prev) =>
        prev.map((item) =>
          item.id === tpl.id
            ? { ...item, ...(updated || {}), folderName: nextFolderName, folderId: nextFolderId || item.folderId }
            : item
        )
      );
      dispatch(addAlert({ type: 'success', message: `Moved "${tpl.name}" to ${targetObj?.fullPath || nextFolderName}.` }));
    } catch (err) {
      dispatch(
        addAlert({
          type: 'error',
          message: err?.response?.data?.message || err?.message || 'Failed to move template folder.',
        })
      );
    } finally {
      setMovingTemplateId(null);
    }
  };

  const openCreateFolderModal = (defaultParentId = null) => {
    setFolderModalMode('create');
    setEditingFolder(null);
    setFolderFormName('');
    setFolderFormParentId(
      defaultParentId && !String(defaultParentId).startsWith('virtual:') ? defaultParentId : ''
    );
    setFolderFormError(null);
  };

  const openRenameFolderModal = (folder, e) => {
    e?.stopPropagation?.();
    if (!folder || folder.isVirtual) return;
    setFolderModalMode('rename');
    setEditingFolder(folder);
    setFolderFormName(folder.name || '');
    setFolderFormParentId(folder.parentFolderId || '');
    setFolderFormError(null);
  };

  const handleSaveFolder = async (e) => {
    e.preventDefault();
    const trimmed = folderFormName.trim();
    if (!trimmed) {
      setFolderFormError('Folder name is required.');
      return;
    }
    setSavingFolder(true);
    setFolderFormError(null);
    try {
      const payload = {
        name: trimmed,
        parentFolderId: folderFormParentId || null,
      };
      if (folderModalMode === 'rename' && editingFolder?.id) {
        await automationApi.updateAdminTemplateFolder(editingFolder.id, payload);
        dispatch(addAlert({ type: 'success', message: `Updated folder "${trimmed}".` }));
      } else {
        await automationApi.createAdminTemplateFolder(payload);
        dispatch(addAlert({ type: 'success', message: `Created folder "${trimmed}".` }));
      }
      setFolderModalMode(null);
      await fetchTemplates();
    } catch (err) {
      setFolderFormError(err?.response?.data?.message || err?.message || 'Failed to save folder.');
    } finally {
      setSavingFolder(false);
    }
  };

  const handleDeleteFolder = async (folder, e) => {
    e?.stopPropagation?.();
    if (!folder || folder.isVirtual || folder.isSystemFolder) return;
    const confirmed = await confirmDialog({
      title: 'Delete Folder?',
      message: `Delete folder "${folder.name}"?`,
      details:
        'Any workflows inside this folder will be safely reassigned to its parent folder (or General), and subfolders will move up one level.',
      confirmLabel: 'Delete Folder',
      cancelLabel: 'Cancel',
      isDestructive: true,
    });
    if (!confirmed) return;

    try {
      await automationApi.deleteAdminTemplateFolder(folder.id);
      if (openedFolderId === folder.id) {
        setOpenedFolderId(folder.parentFolderId || null);
      }
      dispatch(addAlert({ type: 'success', message: `Deleted folder "${folder.name}".` }));
      await fetchTemplates();
    } catch (err) {
      dispatch(
        addAlert({
          type: 'error',
          message: err?.response?.data?.message || err?.message || 'Failed to delete folder.',
        })
      );
    }
  };

  const handleToggleActive = async (tpl) => {
    try {
      const res = await automationApi.toggleAdminTemplateActive(tpl.id);
      const updated = res?.data || res;
      if (updated?.id) {
        setTemplates((prev) => prev.map((item) => (item.id === tpl.id ? updated : item)));
        dispatch(
          addAlert({
            type: 'success',
            message: `Template "${tpl.name}" is now ${updated.status}.`,
          })
        );
      }
    } catch (err) {
      dispatch(
        addAlert({
          type: 'error',
          message: err?.response?.data?.message || err?.message || 'Failed to toggle template status.',
        })
      );
    }
  };

  const handleDelete = async (tpl) => {
    const confirmed = await confirmDialog({
      title: 'Delete Global Default Workflow?',
      message: `Delete "${tpl.name}" (${tpl.templateKey || ''})?`,
      details: 'Existing cloned workflows in companies will not be deleted, only new provisioning stops.',
      confirmLabel: 'Delete Template',
      cancelLabel: 'Cancel',
      isDestructive: true,
    });
    if (!confirmed) return;

    try {
      await automationApi.deleteAdminTemplate(tpl.id);
      setTemplates((prev) => prev.filter((item) => item.id !== tpl.id));
      dispatch(addAlert({ type: 'success', message: `Deleted template "${tpl.name}".` }));
    } catch (err) {
      dispatch(
        addAlert({
          type: 'error',
          message: err?.response?.data?.message || err?.message || 'Failed to delete template.',
        })
      );
    }
  };

  const handleSyncAll = async () => {
    setSyncing(true);
    try {
      const res = await automationApi.syncAllAdminTemplates();
      const summary = res?.data || res;
      setSyncSummary(summary);
      dispatch(
        addAlert({
          type: 'success',
          message: `Sync complete: provisioned ${summary?.workflowsProvisioned ?? 0} workflow(s) across ${summary?.companiesTargeted ?? 0} company/companies.`,
        })
      );
    } catch (err) {
      dispatch(
        addAlert({
          type: 'error',
          message: err?.response?.data?.message || err?.message || 'Sync to all companies failed.',
        })
      );
    } finally {
      setSyncing(false);
    }
  };

  return (
    <div className="flex-1 flex flex-col space-y-4">
      {/* Toolbar */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 bg-white dark:bg-[#161922] border border-zinc-200/80 dark:border-[#2A2F3D] rounded-2xl p-4">
        <div className="flex items-start gap-3">
          <div className="p-2 rounded-xl bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:text-[var(--color-primary)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 shrink-0">
            <Shield className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">
              SystemAdmin Global Default Workflows
            </h2>
            <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] mt-0.5">
              Active templates here are automatically cloned in ACTIVE state whenever a new organization or company is created.
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <button
            type="button"
            disabled={syncing}
            onClick={handleSyncAll}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 bg-[var(--color-primary-light)]/70 dark:bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:text-[var(--color-primary)] hover:bg-[var(--color-primary-light)] dark:hover:bg-[var(--color-primary-light)] transition-colors disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${syncing ? 'animate-spin' : ''}`} />
            <span>{syncing ? 'Syncing Companies...' : 'Sync to All Companies'}</span>
          </button>

          <button
            type="button"
            onClick={() => openCreateFolderModal(openedFolder?.id || null)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#1D212C] text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-50 dark:hover:bg-[#222736] transition-colors"
          >
            <FolderPlus size={15} />
            <span>New Folder</span>
          </button>

          <button
            type="button"
            onClick={openCreateModal}
            className="btn-primary inline-flex items-center gap-1.5 text-xs"
          >
            <Plus size={15} />
            <span>New Default Workflow</span>
          </button>
        </div>
      </div>

      {/* Sync Result Banner */}
      {syncSummary && (
        <div className="flex items-center justify-between gap-3 px-4 py-3 rounded-xl bg-emerald-50/80 dark:bg-emerald-950/30 border border-emerald-200 dark:border-emerald-800/50 text-xs text-emerald-800 dark:text-emerald-200">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
            <span>
              Evaluated <strong>{syncSummary.templatesEvaluated}</strong> active template(s) across{' '}
              <strong>{syncSummary.companiesTargeted}</strong> company/companies — Provisioned:{' '}
              <strong>{syncSummary.workflowsProvisioned}</strong>, Skipped (already present):{' '}
              <strong>{syncSummary.skippedExisting}</strong>
              {syncSummary.failedCompanies > 0 && (
                <span className="text-rose-600 dark:text-rose-400">
                  {' '}
                  , Failed: <strong>{syncSummary.failedCompanies}</strong>
                </span>
              )}
              .
            </span>
          </div>
          <button
            type="button"
            onClick={() => setSyncSummary(null)}
            className="text-emerald-600 dark:text-emerald-400 hover:underline"
          >
            Dismiss
          </button>
        </div>
      )}

      {/* Templates Explorer / Folder Grid */}
      {loading ? (
        <div className="flex-1 p-8 text-center text-xs text-zinc-500 dark:text-[#A0A6B5] bg-white dark:bg-[#161922] rounded-2xl border border-zinc-200/80 dark:border-[#2A2F3D]">
          Loading SystemAdmin default workflow templates...
        </div>
      ) : effectiveFolders.length === 0 && templates.length === 0 ? (
        <div className="flex-1 p-10 text-center bg-white dark:bg-[#161922] rounded-2xl border border-zinc-200/80 dark:border-[#2A2F3D]">
          <AlertTriangle className="w-8 h-8 text-amber-500 mx-auto mb-2" />
          <p className="text-sm font-semibold text-zinc-800 dark:text-[#E6E8EE]">
            No global default automation templates configured yet
          </p>
          <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] mt-1">
            Create a global template to automatically provision it into every company&apos;s Automation Studio.
          </p>
        </div>
      ) : !openedFolder ? (
        <div
          aria-label="Default workflow folders explorer grid"
          className="flex-1 flex flex-col bg-white dark:bg-[#161922] border border-zinc-200/80 dark:border-[#2A2F3D] rounded-2xl p-5"
        >
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6 gap-3">
            {visibleSubfolders.map((folderObj) => {
              const folderTemplates = getTemplatesInFolder(folderObj);
              const count = folderTemplates.length;
              const childCount = effectiveFolders.filter((f) => f.parentFolderId === folderObj.id).length;
              return (
                <div
                  key={folderObj.id}
                  role="button"
                  tabIndex={0}
                  onClick={() => setOpenedFolderId(folderObj.id)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault();
                      setOpenedFolderId(folderObj.id);
                    }
                  }}
                  aria-label={`Open ${folderObj.name} folder (${count} ${count === 1 ? 'template' : 'templates'})`}
                  className="group relative flex flex-col items-center p-4 rounded-xl border border-transparent hover:border-zinc-200 dark:hover:border-[#2A2F3D] hover:bg-zinc-50/90 dark:hover:bg-[#1D212C] hover:shadow-xs transition-colors cursor-pointer select-none focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/30"
                >
                  {!folderObj.isVirtual && (
                    <div className="absolute top-2 right-2 flex items-center gap-1 opacity-0 group-hover:opacity-100 focus-within:opacity-100 transition-opacity">
                      <button
                        type="button"
                        onClick={(e) => openRenameFolderModal(folderObj, e)}
                        title={`Rename or move ${folderObj.name}`}
                        aria-label={`Rename ${folderObj.name} folder`}
                        className="p-1 rounded-md bg-white/90 dark:bg-[#161922]/90 border border-zinc-200 dark:border-[#2A2F3D] text-zinc-500 hover:text-[var(--color-primary)] dark:text-zinc-400 dark:hover:text-[var(--color-primary)]"
                      >
                        <Edit2 className="w-3 h-3" />
                      </button>
                      {!folderObj.isSystemFolder && (
                        <button
                          type="button"
                          onClick={(e) => handleDeleteFolder(folderObj, e)}
                          title={`Delete ${folderObj.name}`}
                          aria-label={`Delete ${folderObj.name} folder`}
                          className="p-1 rounded-md bg-white/90 dark:bg-[#161922]/90 border border-zinc-200 dark:border-[#2A2F3D] text-zinc-500 hover:text-rose-600 dark:text-zinc-400 dark:hover:text-rose-400"
                        >
                          <Trash2 className="w-3 h-3" />
                        </button>
                      )}
                    </div>
                  )}
                  <ExplorerFolderIcon isEmpty={count === 0 && childCount === 0} />
                  <span className="mt-2.5 text-xs font-semibold text-zinc-900 dark:text-[#E6E8EE] text-center leading-snug line-clamp-2 break-words w-full">
                    {folderObj.name}
                  </span>
                  <span className="mt-0.5 text-[11px] font-medium text-zinc-500 dark:text-[#A0A6B5] text-center">
                    {childCount > 0 ? `${childCount} sub • ` : ''}
                    {count} {count === 1 ? 'workflow' : 'workflows'}
                  </span>
                </div>
              );
            })}
          </div>
        </div>
      ) : (
        <section
          aria-label={`${openedFolder.name} default workflow folder contents`}
          className="flex-1 flex flex-col bg-white dark:bg-[#161922] border border-zinc-200/80 dark:border-[#2A2F3D] rounded-2xl overflow-hidden"
        >
          <div className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 bg-zinc-50/90 dark:bg-[#1D212C]/90 border-b border-zinc-200 dark:border-[#2A2F3D]">
            <div className="flex items-center gap-2 min-w-0">
              <button
                type="button"
                onClick={() => setOpenedFolderId(openedFolder.parentFolderId || null)}
                className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-medium text-zinc-700 dark:text-[#E6E8EE] bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors cursor-pointer shrink-0"
              >
                <ArrowLeft className="w-3.5 h-3.5" />
                <span>Back</span>
              </button>

              <nav aria-label="Folder breadcrumb" className="flex flex-wrap items-center gap-1.5 text-xs min-w-0">
                <button
                  type="button"
                  onClick={() => setOpenedFolderId(null)}
                  className="text-zinc-500 dark:text-[#A0A6B5] hover:text-zinc-900 dark:hover:text-white font-medium cursor-pointer truncate"
                >
                  All Folders
                </button>
                {breadcrumbTrail.map((crumb, idx) => {
                  const isLast = idx === breadcrumbTrail.length - 1;
                  return (
                    <React.Fragment key={crumb.id}>
                      <ChevronRight className="w-3.5 h-3.5 text-zinc-400 dark:text-[#6B7184] shrink-0" />
                      {isLast ? (
                        <span className="inline-flex items-center gap-1.5 font-semibold text-zinc-900 dark:text-[#E6E8EE] truncate">
                          <FolderOpen className="w-4 h-4 text-amber-500 shrink-0" />
                          <span className="truncate">{crumb.name}</span>
                        </span>
                      ) : (
                        <button
                          type="button"
                          onClick={() => setOpenedFolderId(crumb.id)}
                          className="text-zinc-500 dark:text-[#A0A6B5] hover:text-zinc-900 dark:hover:text-white font-medium cursor-pointer truncate"
                        >
                          {crumb.name}
                        </button>
                      )}
                    </React.Fragment>
                  );
                })}
                <span className="inline-flex items-center justify-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-zinc-200/70 text-zinc-700 dark:bg-[#2A2F3D] dark:text-[#E6E8EE] shrink-0">
                  {openedFolderTemplates.length}
                </span>
              </nav>
            </div>

            {!openedFolder.isVirtual && (
              <div className="flex items-center gap-1.5 shrink-0">
                <button
                  type="button"
                  onClick={() => openCreateFolderModal(openedFolder.id)}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-medium border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-100 dark:hover:bg-[#222736]"
                >
                  <FolderPlus className="w-3.5 h-3.5" />
                  <span>New Subfolder</span>
                </button>
                <button
                  type="button"
                  onClick={(e) => openRenameFolderModal(openedFolder, e)}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-medium border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-100 dark:hover:bg-[#222736]"
                >
                  <Edit2 className="w-3.5 h-3.5" />
                  <span>Rename</span>
                </button>
                {!openedFolder.isSystemFolder && (
                  <button
                    type="button"
                    onClick={(e) => handleDeleteFolder(openedFolder, e)}
                    className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg text-xs font-medium border border-rose-200 dark:border-rose-900/50 bg-white dark:bg-[#161922] text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/30"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    <span>Delete</span>
                  </button>
                )}
              </div>
            )}
          </div>

          {visibleSubfolders.length > 0 && (
            <div className="px-4 pt-4 pb-2 border-b border-zinc-100 dark:border-[#2A2F3D]">
              <p className="text-[11px] font-semibold uppercase tracking-wider text-zinc-400 dark:text-[#6B7184] mb-2">
                Subfolders ({visibleSubfolders.length})
              </p>
              <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6 gap-2.5">
                {visibleSubfolders.map((sub) => {
                  const subCount = getTemplatesInFolder(sub).length;
                  return (
                    <div
                      key={sub.id}
                      role="button"
                      tabIndex={0}
                      onClick={() => setOpenedFolderId(sub.id)}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter' || e.key === ' ') {
                          e.preventDefault();
                          setOpenedFolderId(sub.id);
                        }
                      }}
                      className="group relative flex flex-col items-center p-3 rounded-xl border border-zinc-100 dark:border-[#2A2F3D] hover:border-[var(--color-primary)]/40 dark:hover:border-[var(--color-primary)]/40 hover:bg-zinc-50 dark:hover:bg-[#1D212C] transition-colors cursor-pointer select-none"
                    >
                      <div className="absolute top-1.5 right-1.5 flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity">
                        <button
                          type="button"
                          onClick={(e) => openRenameFolderModal(sub, e)}
                          className="p-1 rounded bg-white/90 dark:bg-[#161922]/90 border border-zinc-200 dark:border-[#2A2F3D] text-zinc-500 hover:text-[var(--color-primary)]"
                          title={`Rename ${sub.name}`}
                        >
                          <Edit2 className="w-2.5 h-2.5" />
                        </button>
                        {!sub.isSystemFolder && (
                          <button
                            type="button"
                            onClick={(e) => handleDeleteFolder(sub, e)}
                            className="p-1 rounded bg-white/90 dark:bg-[#161922]/90 border border-zinc-200 dark:border-[#2A2F3D] text-zinc-500 hover:text-rose-600"
                            title={`Delete ${sub.name}`}
                          >
                            <Trash2 className="w-2.5 h-2.5" />
                          </button>
                        )}
                      </div>
                      <ExplorerFolderIcon isEmpty={subCount === 0} />
                      <span className="mt-1.5 text-xs font-semibold text-zinc-900 dark:text-[#E6E8EE] text-center line-clamp-1">
                        {sub.name}
                      </span>
                      <span className="text-[10px] text-zinc-500 dark:text-[#A0A6B5]">
                        {subCount} {subCount === 1 ? 'workflow' : 'workflows'}
                      </span>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {openedFolderTemplates.length === 0 ? (
            <div className="p-8 text-center text-xs text-zinc-500 dark:text-[#A0A6B5]">
              No workflows directly in <strong>{openedFolder.name}</strong> yet. Move a workflow here or create a new one.
            </div>
          ) : (
            <div className="p-4 grid grid-cols-1 md:grid-cols-2 gap-4">
            {openedFolderTemplates.map((tpl) => {
            const summary = safeParseGraphSummary(tpl.draftGraph);
            const active = tpl.status === 'ACTIVE';
            return (
              <div
                key={tpl.id}
                onClick={() => openBuilder(tpl.id)}
                className="focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-primary)]/40 group p-5 bg-white dark:bg-[#161922] border border-zinc-200/80 dark:border-[#2A2F3D] hover:border-[var(--color-primary)]/40 dark:hover:border-[var(--color-primary)]/40 rounded-2xl shadow-xs hover:shadow-md transition-colors cursor-pointer flex flex-col justify-between gap-4"
               role="button" tabIndex={0} onKeyDown={(e) => { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); (() => openBuilder(tpl.id))(e); } }}>
                <div className="space-y-2.5">
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-2 min-w-0">
                      <div className="p-1.5 rounded-lg bg-zinc-50 dark:bg-zinc-800 border border-zinc-200 dark:border-zinc-700 shrink-0">
                        {getTriggerIcon(tpl.triggerType)}
                      </div>
                      <div className="min-w-0">
                        <h3 className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE] group-hover:text-[var(--color-primary)] dark:group-hover:text-[var(--color-primary)] transition-colors truncate">
                          {tpl.name}
                        </h3>
                        <span className="inline-block mt-0.5 font-mono text-[10px] px-1.5 py-0.5 rounded bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:text-[var(--color-primary)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40">
                          {tpl.templateKey || 'SYSTEM_TEMPLATE'}
                        </span>
                      </div>
                    </div>

                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        handleToggleActive(tpl);
                      }}
                      className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[11px] font-semibold border transition-colors shrink-0 ${
                        active
                          ? 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/50'
                          : 'bg-zinc-100 text-zinc-600 border-zinc-200 dark:bg-zinc-800 dark:text-zinc-400 dark:border-zinc-700'
                      }`}
                      title="Click to toggle Active / Inactive"
                    >
                      <Power className="w-3 h-3" />
                      {tpl.status}
                    </button>
                  </div>

                  <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] line-clamp-2 min-h-[32px]">
                    {tpl.description || 'No description provided.'}
                  </p>

                  <div className="flex flex-wrap items-center gap-2 text-[11px] text-zinc-500 dark:text-zinc-400">
                    <span className="font-mono px-1.5 py-0.5 rounded bg-zinc-100 dark:bg-zinc-800 text-zinc-700 dark:text-zinc-300">
                      {tpl.triggerType}
                    </span>
                    <span>•</span>
                    <span>
                      {summary.nodes} nodes, {summary.edges} edges
                    </span>
                    <span>•</span>
                    <span>v{tpl.publishedVersion || 1}</span>
                  </div>
                </div>

                <div className="pt-3 border-t border-zinc-100 dark:border-[#2A2F3D] flex flex-wrap items-center justify-between gap-2 text-xs">
                  <div
                    className="flex items-center gap-1.5"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <label
                      htmlFor={`move-folder-${tpl.id}`}
                      className="text-[11px] text-zinc-400 shrink-0"
                    >
                      Folder:
                    </label>
                    <select
                      id={`move-folder-${tpl.id}`}
                      aria-label={`Move ${tpl.name} to folder`}
                      disabled={movingTemplateId === tpl.id}
                      value={
                        tpl.folderId && folderById.has(tpl.folderId)
                          ? tpl.folderId
                          : resolveSelectedFolder(null, inferWorkflowFolder(tpl)).id || inferWorkflowFolder(tpl)
                      }
                      onChange={(e) => handleMoveToFolder(tpl, e.target.value)}
                      className="px-2 py-1 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-800 text-[11px] font-medium text-zinc-700 dark:text-zinc-200 cursor-pointer disabled:opacity-50"
                    >
                      {effectiveFolders.map((f) => (
                        <option key={f.id} value={f.isVirtual ? f.name : f.id}>
                          {f.fullPath || f.name}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={(e) => openJsonModal(tpl, e)}
                      className="inline-flex items-center gap-1 px-2 py-1 rounded-lg border border-zinc-200 dark:border-zinc-700 text-zinc-500 dark:text-zinc-400 hover:bg-zinc-50 dark:hover:bg-zinc-800"
                      title="Inspect or edit raw JSON"
                    >
                      <Code2 className="w-3 h-3" />
                      JSON
                    </button>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        openBuilder(tpl.id);
                      }}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 bg-[var(--color-primary-light)]/70 dark:bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:text-[var(--color-primary)] hover:bg-[var(--color-primary-light)] dark:hover:bg-[var(--color-primary-light)] font-medium"
                    >
                      <Edit2 className="w-3 h-3" />
                      Edit Flow
                      <ArrowRight className="w-3 h-3" />
                    </button>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        handleDelete(tpl);
                      }}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg border border-rose-200 dark:border-rose-900/50 text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/30"
                    >
                      <Trash2 className="w-3 h-3" />
                      Delete
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
            </div>
          )}
        </section>
      )}

      {/* Create (Metadata -> Visual Canvas) / Edit Raw JSON Modal */}
      {isModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs">
          <div className={`w-full ${editingTemplate ? 'max-w-2xl' : 'max-w-lg'} bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-2xl shadow-sm overflow-hidden flex flex-col max-h-[90vh]`}>
            <div className="px-5 py-4 border-b border-zinc-100 dark:border-[#2A2F3D] flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">
                  {editingTemplate ? 'Edit Default Workflow Template (JSON)' : 'New Default Workflow Template'}
                </h3>
                {!editingTemplate && (
                  <p className="text-[11px] text-zinc-500 dark:text-[#A0A6B5] mt-0.5">
                    Set the workflow details and pick a trigger — then design the flow visually on the canvas.
                  </p>
                )}
              </div>
              <button
                type="button"
                onClick={() => setIsModalOpen(false)}
                className="p-1 text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSave} className="p-5 space-y-3.5 overflow-y-auto text-xs">
              {formError && (
                <div className="p-2.5 rounded-lg bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-800 text-rose-700 dark:text-rose-300">
                  {formError}
                </div>
              )}

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                    Workflow Name <span className="text-rose-500">*</span>
                  </label>
                  <input
                    type="text"
                    required
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="ERP Quotation Approval & PI Flow"
                    className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 text-zinc-900 dark:text-white"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                    Template Key (Unique)
                  </label>
                  <input
                    type="text"
                    value={templateKey}
                    onChange={(e) => setTemplateKey(e.target.value.toUpperCase())}
                    placeholder="AUTO_GENERATED_FROM_NAME"
                    className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 font-mono text-zinc-900 dark:text-white"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                    Entry Trigger Type
                  </label>
                  <select
                    value={triggerType}
                    onChange={(e) => setTriggerType(e.target.value)}
                    className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 text-zinc-900 dark:text-white"
                  >
                    <option value="ERP_EVENT">ERP Domain Event (ERP_EVENT)</option>
                    <option value="WEBHOOK">Inbound Webhook (WEBHOOK)</option>
                    <option value="SCHEDULE">Periodic Schedule (SCHEDULE)</option>
                    <option value="MANUAL">Manual Trigger (MANUAL)</option>
                  </select>
                </div>

                <div>
                  <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                    Folder
                  </label>
                  <select
                    value={folderId || folderName}
                    onChange={(e) => {
                      const val = e.target.value;
                      const match = folderById.get(val);
                      if (match && !match.isVirtual) {
                        setFolderId(match.id);
                        setFolderName(match.name);
                      } else {
                        setFolderId('');
                        setFolderName(match?.name || val);
                      }
                    }}
                    className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 text-zinc-900 dark:text-white"
                  >
                    {effectiveFolders.map((f) => (
                      <option key={f.id} value={f.isVirtual ? f.name : f.id}>
                        {f.fullPath || f.name}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="flex items-end pb-1.5">
                  <label className="inline-flex items-center gap-2 cursor-pointer font-semibold text-zinc-700 dark:text-zinc-300">
                    <input
                      type="checkbox"
                      checked={isActive}
                      onChange={(e) => setIsActive(e.target.checked)}
                      className="rounded border-zinc-300 text-[var(--color-primary)] focus:ring-[var(--color-primary)]/25"
                    />
                    Active (Auto-provision to new companies)
                  </label>
                </div>
              </div>

              <div>
                <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                  Description
                </label>
                <textarea
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Describe what this global workflow automates..."
                  className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 text-zinc-900 dark:text-white"
                />
              </div>

              {editingTemplate && (
                <>
                  <div>
                    <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                      Trigger Config (JSON)
                    </label>
                    <textarea
                      rows={2}
                      value={triggerConfig}
                      onChange={(e) => setTriggerConfig(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 font-mono text-[11px] text-zinc-900 dark:text-white"
                    />
                  </div>

                  <div>
                    <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                      Workflow Graph Definition (Nodes &amp; Edges JSON)
                    </label>
                    <textarea
                      rows={9}
                      required
                      value={draftGraph}
                      onChange={(e) => setDraftGraph(e.target.value)}
                      className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 font-mono text-[11px] text-zinc-900 dark:text-white"
                    />
                  </div>
                </>
              )}

              <div className="pt-2 flex justify-end gap-2 border-t border-zinc-100 dark:border-[#2A2F3D]">
                <button
                  type="button"
                  onClick={() => setIsModalOpen(false)}
                  className="px-4 py-2 rounded-xl border border-zinc-200 dark:border-zinc-700 text-zinc-700 dark:text-zinc-300 hover:bg-zinc-50 dark:hover:bg-zinc-800"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="btn-primary px-4 py-2 text-xs disabled:opacity-50"
                >
                  {saving
                    ? 'Saving...'
                    : editingTemplate
                      ? 'Save JSON Changes'
                      : 'Create & Open Canvas'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Create / Rename / Move Folder Modal */}
      {folderModalMode && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs">
          <div className="w-full max-w-md bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-2xl shadow-sm overflow-hidden">
            <div className="px-5 py-4 border-b border-zinc-100 dark:border-[#2A2F3D] flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-zinc-900 dark:text-white">
                  {folderModalMode === 'rename' ? 'Rename / Move Folder' : 'New Workflow Folder'}
                </h3>
                <p className="text-[11px] text-zinc-500 dark:text-[#A0A6B5] mt-0.5">
                  Organize default automation templates into folders and nested subfolders.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setFolderModalMode(null)}
                className="p-1 text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveFolder} className="p-5 space-y-3.5 text-xs">
              {folderFormError && (
                <div className="p-2.5 rounded-lg bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-800 text-rose-700 dark:text-rose-300">
                  {folderFormError}
                </div>
              )}

              <div>
                <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                  Folder Name <span className="text-rose-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  maxLength={100}
                  value={folderFormName}
                  onChange={(e) => setFolderFormName(e.target.value)}
                  placeholder="e.g. Approvals & Controls"
                  className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 text-zinc-900 dark:text-white"
                />
              </div>

              <div>
                <label className="block font-semibold text-zinc-700 dark:text-zinc-300 mb-1">
                  Parent Folder (Optional)
                </label>
                <select
                  value={folderFormParentId}
                  onChange={(e) => setFolderFormParentId(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-zinc-50 dark:bg-zinc-900 text-zinc-900 dark:text-white"
                >
                  <option value="">None (Top-level Root Folder)</option>
                  {effectiveFolders
                    .filter((f) => !f.isVirtual && f.id !== editingFolder?.id)
                    .map((f) => (
                      <option key={f.id} value={f.id}>
                        {f.fullPath || f.name}
                      </option>
                    ))}
                </select>
              </div>

              <div className="pt-2 flex justify-end gap-2 border-t border-zinc-100 dark:border-[#2A2F3D]">
                <button
                  type="button"
                  onClick={() => setFolderModalMode(null)}
                  className="px-4 py-2 rounded-xl border border-zinc-200 dark:border-zinc-700 text-zinc-700 dark:text-zinc-300 hover:bg-zinc-50 dark:hover:bg-zinc-800"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingFolder}
                  className="btn-primary px-4 py-2 text-xs disabled:opacity-50"
                >
                  {savingFolder
                    ? 'Saving...'
                    : folderModalMode === 'rename'
                      ? 'Save Folder'
                      : 'Create Folder'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
