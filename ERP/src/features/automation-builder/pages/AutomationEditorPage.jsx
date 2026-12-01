import React, { useState, useEffect, useCallback, useRef } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { ReactFlowProvider, useNodesState, useEdgesState } from '@xyflow/react';
import {
  ArrowLeft,
  Save,
  Upload,
  Play,
  History,
  Terminal,
  CheckCircle2,
  AlertCircle,
  AlertTriangle,
  Loader2,
  RotateCcw,
  Sparkles,
  LayoutGrid,
} from 'lucide-react';

import automationApi, { normalizeValidationResult } from '../api/automationApi.js';
import AutomationCanvas from '../components/canvas/AutomationCanvas.jsx';
import NodeCatalogSidebar from '../components/catalog/NodeCatalogSidebar.jsx';
import NodeInspector from '../components/inspector/NodeInspector.jsx';
import ExecutionDebugger from '../components/debugger/ExecutionDebugger.jsx';
import VersionHistoryModal from '../components/versions/VersionHistoryModal.jsx';
import PublishWorkflowModal from '../components/versions/PublishWorkflowModal.jsx';
import TestRunModal from '../components/execution/TestRunModal.jsx';
import WorkflowStatusBadge from '../components/common/WorkflowStatusBadge.jsx';
import { LoadingState, ErrorState } from '../components/common/EmptyState.jsx';
import { useAppDispatch } from '../../../app/hooks.js';
import { addAlert } from '../../notifications/notificationSlice.js';
import { confirmDialog } from '../../../utils/confirmDialog.jsx';
import { serializeGraph, deserializeGraph, validateClientGraph, extractTriggerMetadata } from '../utils/graphSerialization.js';
import {
  saveLocalDraftBackup,
  readLocalDraftBackup,
  clearLocalDraftBackup,
  shouldOfferDraftRestore,
  shouldPreserveUnsavedEditsOnReload,
  isMeaningfulGraphChange,
} from '../utils/draftStorage.js';
import { getLayoutedElements } from '../utils/layoutHelper.js';
import { getNodeMetadata } from '../registry/nodeRegistry.js';

export function AutomationEditorPage() {
  const params = useParams();
  const workflowId = params.workflowId || params.id;
  const companyId = params.companyId;
  const navigate = useNavigate();
  const dispatch = useAppDispatch();

  // Workflow Record State
  const [workflow, setWorkflow] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Graph State (React Flow)
  const [nodes, setNodes, onNodesChange] = useNodesState([]);
  const [edges, setEdges, onEdgesChange] = useEdgesState([]);
  const [settings, setSettings] = useState({});

  // UI Panels State
  const [selectedNode, setSelectedNode] = useState(null);
  const [isCatalogOpen, setIsCatalogOpen] = useState(true);
  const [hasUnsavedChanges, setHasUnsavedChanges] = useState(false);

  // Modal / Drawer States
  const [isHistoryOpen, setIsHistoryOpen] = useState(false);
  const [isPublishModalOpen, setIsPublishModalOpen] = useState(false);
  const [publishModalError, setPublishModalError] = useState(null);
  const [isTestRunOpen, setIsTestRunOpen] = useState(false);
  const [isDebuggerOpen, setIsDebuggerOpen] = useState(false);
  const [activeExecutionId, setActiveExecutionId] = useState(null);

  // Validation & Save Indicators
  const [saving, setSaving] = useState(false);
  const [publishing, setPublishing] = useState(false);
  const [validationResult, setValidationResult] = useState(null);
  const [feedbackMessage, setFeedbackMessage] = useState(null);
  const [pendingDraftRecovery, setPendingDraftRecovery] = useState(null);

  // Refs to prevent stale overwrites and flush unsaved edits safely
  const loadedWorkflowIdRef = useRef(null);
  const hasUnsavedChangesRef = useRef(false);
  const latestSnapshotRef = useRef(null);

  useEffect(() => {
    hasUnsavedChangesRef.current = hasUnsavedChanges;
  }, [hasUnsavedChanges]);

  useEffect(() => {
    if (!workflowId || !workflow) return;
    const { triggerType, triggerConfig } = extractTriggerMetadata(nodes, workflow.triggerType);
    latestSnapshotRef.current = {
      workflowId,
      companyId,
      graph: serializeGraph(nodes, edges, settings),
      triggerType,
      triggerConfig,
      serverUpdatedAt: workflow.updatedAt || null,
    };
  }, [workflowId, companyId, workflow, nodes, edges, settings]);

  const markDirty = useCallback(() => {
    hasUnsavedChangesRef.current = true;
    setHasUnsavedChanges(true);
    setValidationResult(null);
  }, []);

  const buildInitialTriggerNode = useCallback((triggerTypeValue) => {
    const triggerTypeMap = {
      ERP_EVENT: 'trigger:event',
      WEBHOOK: 'trigger:webhook',
      SCHEDULE: 'trigger:schedule',
      MANUAL: 'trigger:manual',
    };
    const defaultTriggerType = triggerTypeMap[triggerTypeValue] || 'trigger:manual';
    const meta = getNodeMetadata(defaultTriggerType);
    return {
      id: 'trigger_1',
      type: 'automationNode',
      position: { x: 360, y: 80 },
      data: {
        id: 'trigger_1',
        nodeType: defaultTriggerType,
        label: meta?.label || 'Workflow Trigger',
        version: 1,
        configuration: { ...(meta?.defaultConfig || {}) },
      },
    };
  }, []);

  // Load Workflow on Mount (preserving unsaved edits for the same workflow)
  const loadWorkflow = async ({ force = false } = {}) => {
    if (
      !force &&
      shouldPreserveUnsavedEditsOnReload({
        loadedWorkflowId: loadedWorkflowIdRef.current,
        nextWorkflowId: workflowId,
        hasUnsavedChanges: hasUnsavedChangesRef.current,
      })
    ) {
      return;
    }

    setLoading(true);
    setError(null);
    try {
      const res = await automationApi.getWorkflowById(workflowId, { companyId });
      const wf = res?.data || res;
      setWorkflow(wf);
      loadedWorkflowIdRef.current = workflowId;

      // Deserialize server draft graph
      const initialGraph = wf.draftGraph || { nodes: [], edges: [] };
      const { nodes: flowNodes, edges: flowEdges, settings: flowSettings } = deserializeGraph(initialGraph);

      const localBackup = readLocalDraftBackup(workflowId, companyId);
      const canRestoreLocal = shouldOfferDraftRestore({
        serverGraph: wf.draftGraph,
        localBackup,
      });

      if (flowNodes.length === 0 && canRestoreLocal) {
        // Server had an empty draft: auto-restore recovered local nodes/edges immediately
        const recovered = deserializeGraph(localBackup.draftGraph);
        setNodes(recovered.nodes);
        setEdges(recovered.edges);
        setSettings(recovered.settings || {});
        hasUnsavedChangesRef.current = true;
        setHasUnsavedChanges(true);
        setPendingDraftRecovery({
          autoRestored: true,
          savedAt: localBackup.savedAt,
          backup: localBackup,
        });
      } else {
        if (flowNodes.length === 0) {
          setNodes([buildInitialTriggerNode(wf.triggerType)]);
          setEdges([]);
        } else {
          setNodes(flowNodes);
          setEdges(flowEdges);
        }
        setSettings(flowSettings);
        hasUnsavedChangesRef.current = false;
        setHasUnsavedChanges(false);

        if (canRestoreLocal) {
          setPendingDraftRecovery({
            autoRestored: false,
            savedAt: localBackup.savedAt,
            backup: localBackup,
          });
        } else {
          setPendingDraftRecovery(null);
        }
      }
    } catch (err) {
      console.error('Failed to load workflow:', err);
      setError(err?.response?.data?.message || err.message || 'Workflow could not be loaded.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (workflowId) {
      loadWorkflow();
    }
  }, [workflowId, companyId]);

  // Debounced per-workflow localStorage backup while unsaved edits exist
  useEffect(() => {
    if (!hasUnsavedChanges || !workflowId || loading || !latestSnapshotRef.current) {
      return undefined;
    }
    const timer = setTimeout(() => {
      if (latestSnapshotRef.current) {
        saveLocalDraftBackup(latestSnapshotRef.current);
      }
    }, 350);
    return () => clearTimeout(timer);
  }, [hasUnsavedChanges, workflowId, loading, nodes, edges, settings]);

  // Flush unsaved draft to localStorage synchronously on unmount
  useEffect(() => {
    return () => {
      if (hasUnsavedChangesRef.current && latestSnapshotRef.current) {
        saveLocalDraftBackup(latestSnapshotRef.current);
      }
    };
  }, []);

  // Track Unsaved Changes (ignore pure selection / React Flow initial dimension measurements)
  const handleNodesChange = useCallback(
    (changes) => {
      onNodesChange(changes);
      if (selectedNode && changes.some((c) => c.type === 'remove' && c.id === selectedNode.id)) {
        setSelectedNode(null);
      }
      if (isMeaningfulGraphChange(changes)) {
        markDirty();
      }
    },
    [onNodesChange, markDirty, selectedNode]
  );

  const handleEdgesChange = useCallback(
    (changes) => {
      onEdgesChange(changes);
      if (isMeaningfulGraphChange(changes)) {
        markDirty();
      }
    },
    [onEdgesChange, markDirty]
  );

  // Browser Exit Warning + In-App Link Navigation Guard (BrowserRouter-safe)
  useEffect(() => {
    const handleBeforeUnload = (e) => {
      if (hasUnsavedChangesRef.current) {
        if (latestSnapshotRef.current) {
          saveLocalDraftBackup(latestSnapshotRef.current);
        }
        e.preventDefault();
        e.returnValue = '';
      }
    };

    const handleDocumentLinkClick = (e) => {
      if (!hasUnsavedChangesRef.current) return;
      if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
      const anchor = e.target?.closest?.('a[href]');
      if (!anchor) return;
      const href = anchor.getAttribute('href');
      if (!href || href.startsWith('#') || anchor.target === '_blank') return;

      const currentFullPath = `${window.location.pathname}${window.location.search}`;
      if (href === currentFullPath) return;

      e.preventDefault();
      e.stopPropagation();

      if (latestSnapshotRef.current) {
        saveLocalDraftBackup(latestSnapshotRef.current);
      }

      confirmDialog({
        title: 'Unsaved Workflow Changes',
        message: 'You have unsaved workflow changes. Leave this page without saving to the server?',
        details: 'A local backup has been kept in your browser so you can restore it later.',
        confirmLabel: 'Leave Page',
        cancelLabel: 'Stay Here',
        isDestructive: false,
      }).then((confirmed) => {
        if (!confirmed) return;
        hasUnsavedChangesRef.current = false;
        setHasUnsavedChanges(false);
        if (href.startsWith('http://') || href.startsWith('https://')) {
          window.location.assign(href);
          return;
        }
        const routeTarget = href.startsWith('/erp/')
          ? href.slice(4)
          : href === '/erp'
            ? '/'
            : href;
        navigate(routeTarget);
      });
    };

    window.addEventListener('beforeunload', handleBeforeUnload);
    document.addEventListener('click', handleDocumentLinkClick, true);
    return () => {
      window.removeEventListener('beforeunload', handleBeforeUnload);
      document.removeEventListener('click', handleDocumentLinkClick, true);
    };
  }, []);

  // Node Selection
  const handleNodeSelect = useCallback((node) => {
    setSelectedNode(node);
  }, []);

  const handlePaneClick = useCallback(() => {
    setSelectedNode(null);
  }, []);

  // Update Node Data from Inspector
  const handleUpdateNode = useCallback(
    (nodeId, updatedData) => {
      setNodes((nds) =>
        nds.map((n) => (n.id === nodeId ? { ...n, data: { ...n.data, ...updatedData } } : n))
      );
      setSelectedNode((prev) => (prev?.id === nodeId ? { ...prev, data: { ...prev.data, ...updatedData } } : prev));
      markDirty();
    },
    [setNodes, markDirty]
  );

  // Delete Node
  const handleDeleteNode = useCallback(
    (nodeId) => {
      setNodes((nds) => nds.filter((n) => n.id !== nodeId));
      setEdges((eds) => eds.filter((e) => e.source !== nodeId && e.target !== nodeId));
      if (selectedNode?.id === nodeId) {
        setSelectedNode(null);
      }
      markDirty();
    },
    [setNodes, setEdges, selectedNode, markDirty]
  );

  // Add Node from Catalog Click (Intelligent Flowchart Insertion & Alignment)
  const handleAddNode = useCallback(
    (nodeType) => {
      const meta = getNodeMetadata(nodeType);
      if (!meta) return;

      const newNodeId = `node_${Date.now().toString(36)}`;
      let newX = 360;
      let newY = 80;
      let parentNodeToConnect = null;

      if (nodes.length > 0) {
        if (selectedNode) {
          parentNodeToConnect = selectedNode;
        } else {
          // Find lowest node in current flowchart
          parentNodeToConnect = nodes.reduce((lowest, curr) =>
            (curr.position?.y ?? 0) > (lowest.position?.y ?? 0) ? curr : lowest, nodes[0]
          );
        }

        if (parentNodeToConnect) {
          const isParentCondition = parentNodeToConnect.data?.nodeType === 'condition:if';
          if (isParentCondition) {
            const existingBranches = edges.filter((e) => e.source === parentNodeToConnect.id);
            const hasTrue = existingBranches.some((e) => e.sourceHandle === 'true' || e.data?.sourcePort === 'true');
            if (!hasTrue) {
              newX = parentNodeToConnect.position.x + 380;
            } else {
              newX = parentNodeToConnect.position.x - 380;
            }
          } else {
            // Sequential step: align directly along parent's X (0 jog)
            newX = parentNodeToConnect.position.x;
          }
          newY = parentNodeToConnect.position.y + 140;
        }
      }

      const newNode = {
        id: newNodeId,
        type: 'automationNode',
        position: {
          x: Math.round(newX / 20) * 20,
          y: Math.round(newY / 20) * 20,
        },
        data: {
          id: newNodeId,
          nodeType: meta.type,
          label: meta.label,
          version: 1,
          configuration: { ...(meta.defaultConfig || {}) },
        },
      };

      setNodes((nds) => nds.concat(newNode));
      setSelectedNode(newNode);

      // Auto-connect from parent if not a trigger
      if (parentNodeToConnect && !meta.isTrigger) {
        const isParentCondition = parentNodeToConnect.data?.nodeType === 'condition:if';
        let sourcePort = 'default';
        if (isParentCondition) {
          const existingBranches = edges.filter((e) => e.source === parentNodeToConnect.id);
          const hasTrue = existingBranches.some((e) => e.sourceHandle === 'true' || e.data?.sourcePort === 'true');
          sourcePort = hasTrue ? 'false' : 'true';
        }
        const autoEdge = {
          id: `e-${parentNodeToConnect.id}-${newNodeId}-${sourcePort}`,
          source: parentNodeToConnect.id,
          target: newNodeId,
          sourceHandle: sourcePort,
          type: 'customEdge',
          data: { sourcePort },
        };
        setEdges((eds) => eds.concat(autoEdge));
      }

      markDirty();
    },
    [nodes, edges, selectedNode, setNodes, setEdges, markDirty]
  );

  // Flowchart Auto-Layout (Orthogonal Tree / DAG)
  const handleAutoLayout = useCallback(() => {
    if (!nodes || nodes.length === 0) return;
    const { nodes: layoutedNodes, edges: layoutedEdges } = getLayoutedElements(nodes, edges);
    setNodes(layoutedNodes);
    setEdges(layoutedEdges);
    markDirty();
  }, [nodes, edges, setNodes, setEdges, markDirty]);

  // Graph Validation (Client + Backend)
  const handleValidate = async () => {
    // 1. Client-Side Quick Check
    const clientValidation = validateClientGraph(nodes, edges);
    if (!clientValidation.isValid) {
      setValidationResult(clientValidation);
      return false;
    }

    // 2. Backend Strict Compilation Check
    try {
      const graphPayload = JSON.stringify(serializeGraph(nodes, edges, settings));
      const res = await automationApi.validateWorkflow(workflowId, { draftGraph: graphPayload }, { companyId });
      const normalized = normalizeValidationResult(res, clientValidation.warnings);

      setValidationResult(normalized);
      return normalized.isValid;
    } catch (err) {
      const errorMsg = err?.response?.data?.message || err?.data?.message || err.message || 'Validation failed.';
      setValidationResult({
        isValid: false,
        errors: [errorMsg],
        warnings: [],
      });
      return false;
    }
  };

  // Save Draft
  const handleSaveDraft = async () => {
    setSaving(true);
    setFeedbackMessage(null);
    try {
      const graphPayload = JSON.stringify(serializeGraph(nodes, edges, settings));
      const { triggerType, triggerConfig } = extractTriggerMetadata(nodes, workflow.triggerType);
      await automationApi.saveDraft(
        workflowId,
        {
          name: workflow.name,
          description: workflow.description,
          triggerType,
          triggerConfig,
          draftGraph: graphPayload,
        },
        { companyId }
      );

      setWorkflow((prev) => ({
        ...prev,
        triggerType,
        triggerConfig,
      }));
      clearLocalDraftBackup(workflowId, companyId);
      setPendingDraftRecovery(null);
      hasUnsavedChangesRef.current = false;
      setHasUnsavedChanges(false);
      setFeedbackMessage({ type: 'success', text: 'Draft saved successfully.' });
      setTimeout(() => setFeedbackMessage(null), 3000);
    } catch (err) {
      setFeedbackMessage({
        type: 'error',
        text: `Save failed: ${err?.response?.data?.message || err.message}`,
      });
    } finally {
      setSaving(false);
    }
  };

  // Open Mark2-themed Publish Modal after client graph pre-check
  const handleOpenPublishModal = () => {
    const clientValidation = validateClientGraph(nodes, edges);
    if (!clientValidation.isValid) {
      setValidationResult(clientValidation);
      const errText = 'Cannot publish invalid workflow. Please fix graph errors highlighted below.';
      setFeedbackMessage({ type: 'error', text: errText });
      dispatch(addAlert({ type: 'error', message: errText }));
      return;
    }
    setPublishModalError(null);
    setIsPublishModalOpen(true);
  };

  // Publish Workflow after user confirms summary in modal
  const handleConfirmPublish = async (summary) => {
    setPublishing(true);
    setPublishModalError(null);
    try {
      // Save draft first so backend validation and published snapshot use the latest canvas graph
      const graphPayload = JSON.stringify(serializeGraph(nodes, edges, settings));
      const { triggerType, triggerConfig } = extractTriggerMetadata(nodes, workflow.triggerType);
      await automationApi.saveDraft(
        workflowId,
        {
          name: workflow.name,
          description: workflow.description,
          triggerType,
          triggerConfig,
          draftGraph: graphPayload,
        },
        { companyId }
      );

      const isValid = await handleValidate();
      if (!isValid) {
        const validationMsg = 'Cannot publish invalid workflow. Please fix graph errors highlighted below.';
        setPublishModalError(validationMsg);
        dispatch(addAlert({ type: 'error', message: validationMsg }));
        return;
      }

      const res = await automationApi.publishWorkflow(
        workflowId,
        { changeSummary: summary || 'Published via Automation Builder' },
        { companyId }
      );
      const versionData = res?.data || res;

      setWorkflow((prev) => ({
        ...prev,
        status: 'ACTIVE',
        triggerType,
        triggerConfig,
        publishedVersion: versionData.versionNumber || (prev.publishedVersion || 0) + 1,
      }));

      clearLocalDraftBackup(workflowId, companyId);
      setPendingDraftRecovery(null);
      hasUnsavedChangesRef.current = false;
      setHasUnsavedChanges(false);
      setIsPublishModalOpen(false);
      const successMsg = `Published successfully as Version ${versionData.versionNumber}!`;
      setFeedbackMessage({
        type: 'success',
        text: successMsg,
      });
      dispatch(addAlert({ type: 'success', message: successMsg }));
      setTimeout(() => setFeedbackMessage(null), 4000);
    } catch (err) {
      const publishErrMsg = err?.response?.data?.message || err?.data?.message || err.message || 'Unknown publish error.';
      setValidationResult({
        isValid: false,
        errors: [publishErrMsg],
        warnings: [],
      });
      setPublishModalError(`Publish failed: ${publishErrMsg}`);
      setFeedbackMessage({ type: 'error', text: `Publish failed: ${publishErrMsg}` });
      dispatch(addAlert({ type: 'error', message: `Publish failed: ${publishErrMsg}` }));
    } finally {
      setPublishing(false);
    }
  };

  if (loading) {
    return <LoadingState message="Loading workflow canvas..." />;
  }

  if (error || !workflow) {
    return (
      <ErrorState
        title="Workflow Not Found"
        message={error || 'Unable to load workflow.'}
        onRetry={loadWorkflow}
      />
    );
  }

  const backUrl = companyId ? `/company/${companyId}/automation` : '/automation';

  return (
    <ReactFlowProvider>
      <div className="w-full h-screen flex flex-col overflow-hidden bg-slate-50 dark:bg-slate-950">
        {/* Top Navigation & Controls Bar */}
        <header className="h-14 px-4 bg-white dark:bg-slate-900 border-b border-slate-200 dark:border-slate-800 flex items-center justify-between shrink-0 z-20 shadow-xs">
          <div className="flex items-center gap-3">
            <button
              onClick={async () => {
                if (hasUnsavedChanges) {
                  const confirmed = await confirmDialog({
                    title: 'Discard Unsaved Changes?',
                    message: 'You have unsaved changes. Discard them and return to the workflows list?',
                    details: 'Any local draft backup for this workflow will be cleared.',
                    confirmLabel: 'Discard & Leave',
                    cancelLabel: 'Stay Here',
                    isDestructive: true,
                  });
                  if (!confirmed) return;
                }
                clearLocalDraftBackup(workflowId, companyId);
                hasUnsavedChangesRef.current = false;
                navigate(backUrl);
              }}
              className="p-1.5 text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
              title="Return to Workflows"
            >
              <ArrowLeft className="w-4 h-4" />
            </button>

            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-sm font-bold text-slate-800 dark:text-slate-100">
                  {workflow.name}
                </h2>
                <WorkflowStatusBadge status={workflow.status} size="xs" />
                {workflow.publishedVersion && (
                  <span className="text-[10px] font-semibold font-mono text-indigo-600 bg-indigo-50 dark:bg-indigo-950/60 border border-indigo-200 dark:border-indigo-800 px-1.5 py-0.5 rounded-full">
                    v{workflow.publishedVersion}
                  </span>
                )}
                {hasUnsavedChanges && (
                  <span className="flex items-center gap-1 text-[11px] text-amber-600 dark:text-amber-400 font-medium">
                    <span className="w-1.5 h-1.5 rounded-full bg-amber-500 animate-ping" />
                    Unsaved
                  </span>
                )}
              </div>
            </div>
          </div>

          {/* Validation & Feedback Toast */}
          {feedbackMessage && (
            <div
              className={`px-3 py-1 text-xs rounded-lg flex items-center gap-1.5 font-medium animate-in fade-in ${feedbackMessage.type === 'success'
                  ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950 dark:text-emerald-300'
                  : 'bg-rose-50 text-rose-700 dark:bg-rose-950 dark:text-rose-300'
                }`}
            >
              {feedbackMessage.type === 'success' ? (
                <CheckCircle2 className="w-3.5 h-3.5" />
              ) : (
                <AlertCircle className="w-3.5 h-3.5" />
              )}
              {feedbackMessage.text}
            </div>
          )}

          {/* Action Buttons */}
          <div className="flex items-center gap-2">
            <button
              onClick={handleAutoLayout}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-700 dark:text-slate-300 bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 dark:hover:bg-slate-700 rounded-lg transition-colors"
              title="Auto-organize flowchart layout (orthogonal tree structure)"
            >
              <LayoutGrid className="w-3.5 h-3.5 text-indigo-500" /> Auto-Layout
            </button>

            <button
              onClick={handleValidate}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-700 dark:text-slate-300 bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 rounded-lg transition-colors"
              title="Verify Graph Connectivity and DAG Constraints"
            >
              <Sparkles className="w-3.5 h-3.5 text-indigo-500" /> Validate
            </button>

            <button
              onClick={() => setIsHistoryOpen(true)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-700 dark:text-slate-300 bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 rounded-lg transition-colors"
              title="View Published Version History"
            >
              <History className="w-3.5 h-3.5" /> Versions
            </button>

            <button
              onClick={() => setIsDebuggerOpen(!isDebuggerOpen)}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-lg transition-colors ${isDebuggerOpen
                  ? 'bg-indigo-100 text-indigo-700 dark:bg-indigo-950 dark:text-indigo-300'
                  : 'text-slate-700 dark:text-slate-300 bg-slate-100 dark:bg-slate-800 hover:bg-slate-200'
                }`}
              title="Toggle Execution Debugger"
            >
              <Terminal className="w-3.5 h-3.5" /> Debugger
            </button>

            <button
              onClick={() => setIsTestRunOpen(true)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-emerald-700 bg-emerald-50 hover:bg-emerald-100 dark:bg-emerald-950/60 dark:text-emerald-300 border border-emerald-200 dark:border-emerald-800 rounded-lg transition-colors"
            >
              <Play className="w-3.5 h-3.5" /> Test Run
            </button>

            <button
              onClick={handleSaveDraft}
              disabled={saving}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-800 dark:text-slate-100 bg-white dark:bg-slate-850 border border-slate-300 dark:border-slate-700 hover:bg-slate-50 rounded-lg shadow-2xs transition-all disabled:opacity-50"
            >
              <Save className="w-3.5 h-3.5" /> {saving ? 'Saving...' : 'Save Draft'}
            </button>

            <button
              onClick={handleOpenPublishModal}
              disabled={publishing}
              className="inline-flex items-center gap-1.5 px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-lg shadow-xs transition-all disabled:opacity-50"
            >
              {publishing ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Upload className="w-3.5 h-3.5" />}
              {publishing ? 'Publishing...' : 'Publish'}
            </button>
          </div>
        </header>

        {/* Local Draft Recovery Banner */}
        {pendingDraftRecovery && (
          <div className="px-4 py-2 text-xs flex items-center justify-between border-b bg-amber-50 text-amber-900 border-amber-200 dark:bg-amber-950/40 dark:text-amber-200 dark:border-amber-900">
            <div className="flex items-center gap-2">
              <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0" />
              <span>
                {pendingDraftRecovery.autoRestored
                  ? `Restored unsaved local draft from ${new Date(pendingDraftRecovery.savedAt).toLocaleString()}. Click "Save Draft" to persist on server.`
                  : `Found an unsaved local draft from ${new Date(pendingDraftRecovery.savedAt).toLocaleString()} that differs from the saved server version.`}
              </span>
            </div>
            <div className="flex items-center gap-2">
              {!pendingDraftRecovery.autoRestored && (
                <button
                  onClick={() => {
                    const recovered = deserializeGraph(pendingDraftRecovery.backup.draftGraph);
                    setNodes(recovered.nodes);
                    setEdges(recovered.edges);
                    setSettings(recovered.settings || {});
                    markDirty();
                    setPendingDraftRecovery((prev) => (prev ? { ...prev, autoRestored: true } : null));
                  }}
                  className="px-2.5 py-1 text-[11px] font-semibold bg-amber-600 hover:bg-amber-700 text-white rounded-md transition-colors"
                >
                  Restore Local Draft
                </button>
              )}
              <button
                onClick={() => {
                  clearLocalDraftBackup(workflowId, companyId);
                  setPendingDraftRecovery(null);
                  if (pendingDraftRecovery.autoRestored) {
                    hasUnsavedChangesRef.current = false;
                    setHasUnsavedChanges(false);
                    loadWorkflow({ force: true });
                  }
                }}
                className="inline-flex items-center gap-1 px-2.5 py-1 text-[11px] font-medium text-amber-800 dark:text-amber-200 hover:bg-amber-100 dark:hover:bg-amber-900/50 rounded-md transition-colors"
              >
                <RotateCcw className="w-3 h-3" /> Discard Local Draft
              </button>
            </div>
          </div>
        )}

        {/* Validation Errors / Warnings Banner */}
        {validationResult && (
          <div
            className={`px-4 py-2 text-xs flex items-center justify-between border-b ${validationResult.isValid
                ? 'bg-emerald-50 text-emerald-800 border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-900'
                : 'bg-rose-50 text-rose-800 border-rose-200 dark:bg-rose-950/40 dark:text-rose-300 dark:border-rose-900'
              }`}
          >
            <div className="flex items-center gap-2">
              {validationResult.isValid ? (
                <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              ) : (
                <AlertCircle className="w-4 h-4 text-rose-600 shrink-0" />
              )}
              <span>
                {validationResult.isValid
                ? `DAG validation passed! Workflow structure is acyclic, connected, and ready to publish${
                  validationResult.nodeCount != null ? ` (${validationResult.nodeCount} nodes, ${validationResult.edgeCount ?? 0} edges)` : ''
                }.`
                : `Graph validation failed: ${
                  validationResult.errors?.length > 0
                    ? validationResult.errors.join('; ')
                    : 'Validation check returned valid=false without error details.'
                }`}
              </span>
            </div>
            <button
              onClick={() => setValidationResult(null)}
              className="text-slate-400 hover:text-slate-600 dark:hover:text-slate-200"
            >
              &times;
            </button>
          </div>
        )}

        {/* Builder Workspace Layout */}
        <div className="flex-1 flex overflow-hidden relative">
          {/* Left: Searchable Node Catalog */}
          <NodeCatalogSidebar
            isOpen={isCatalogOpen}
            onToggle={() => setIsCatalogOpen(!isCatalogOpen)}
            onAddNode={handleAddNode}
          />

          {/* Center: React Flow Canvas */}
          <div className="flex-1 h-full relative">
            <AutomationCanvas
              nodes={nodes}
              edges={edges}
              onNodesChange={handleNodesChange}
              onEdgesChange={handleEdgesChange}
              setNodes={setNodes}
              setEdges={setEdges}
              onNodeSelect={handleNodeSelect}
              onPaneClick={handlePaneClick}
              onGraphMutate={markDirty}
            />
          </div>

          {/* Right: Selected Node Property Inspector */}
          {selectedNode && (
            <NodeInspector
              selectedNode={selectedNode}
              nodes={nodes}
              edges={edges}
              onUpdateNode={handleUpdateNode}
              onDeleteNode={handleDeleteNode}
              onClose={() => setSelectedNode(null)}
            />
          )}
        </div>

        {/* Execution Debugger Drawer */}
        <ExecutionDebugger
          executionId={activeExecutionId}
          workflowId={workflowId}
          companyId={companyId}
          isOpen={isDebuggerOpen}
          onClose={() => setIsDebuggerOpen(false)}
        />

        {/* Version History Modal */}
        <VersionHistoryModal
          workflowId={workflowId}
          currentPublishedVersion={workflow.publishedVersion}
          companyId={companyId}
          isOpen={isHistoryOpen}
          onClose={() => setIsHistoryOpen(false)}
          onRollbackSuccess={(versionNum) => {
            clearLocalDraftBackup(workflowId, companyId);
            hasUnsavedChangesRef.current = false;
            setHasUnsavedChanges(false);
            setFeedbackMessage({
              type: 'success',
              text: `Rolled back to Version ${versionNum}. Reloading graph...`,
            });
            loadWorkflow({ force: true });
          }}
        />

        {/* Publish Workflow Modal */}
        <PublishWorkflowModal
          isOpen={isPublishModalOpen}
          onClose={() => {
            if (!publishing) {
              setPublishModalError(null);
              setIsPublishModalOpen(false);
            }
          }}
          onConfirm={handleConfirmPublish}
          publishing={publishing}
          workflowName={workflow.name}
          currentVersion={workflow.publishedVersion}
          nodeCount={nodes.length}
          edgeCount={edges.length}
          error={publishModalError}
        />

        {/* Test Run Execution Modal */}
        <TestRunModal
          workflowId={workflowId}
          companyId={companyId}
          isOpen={isTestRunOpen}
          onClose={() => setIsTestRunOpen(false)}
          onExecutionStarted={(execId) => {
            setActiveExecutionId(execId);
            setIsDebuggerOpen(true);
            setFeedbackMessage({
              type: 'success',
              text: 'Test run dispatched! Inspecting execution in debugger below.',
            });
            setTimeout(() => setFeedbackMessage(null), 3000);
          }}
        />
      </div>
    </ReactFlowProvider>
  );
}

export default AutomationEditorPage;
