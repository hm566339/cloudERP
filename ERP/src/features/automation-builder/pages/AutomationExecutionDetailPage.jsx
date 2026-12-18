import React, { useState, useEffect } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Clock,
  CheckCircle2,
  XCircle,
  AlertCircle,
  RefreshCw,
  Copy,
  Check,
  Terminal,
  ExternalLink,
  ChevronDown,
  ChevronRight,
  Code2,
  Zap,
} from 'lucide-react';
import automationApi from '../api/automationApi.js';
import { EXECUTION_STATUSES } from '../constants/nodeTypes.js';

export function AutomationExecutionDetailPage() {
  const navigate = useNavigate();
  const { executionId, companyId } = useParams();

  const [execution, setExecution] = useState(null);
  const [steps, setSteps] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [copiedId, setCopiedId] = useState(false);
  const [expandedSteps, setExpandedSteps] = useState({});
  const [activeTab, setActiveTab] = useState('steps'); // 'steps' | 'raw'

  const fetchData = async () => {
    if (!executionId) return;
    setLoading(true);
    setError(null);
    try {
      const [execRes, stepsRes] = await Promise.all([
        automationApi.getExecutionById(executionId, { companyId }),
        automationApi.getExecutionSteps(executionId, { companyId }),
      ]);
      const execData = execRes?.data || execRes;
      const stepsData = stepsRes?.data || stepsRes || [];

      setExecution(execData);
      const stepsList = Array.isArray(stepsData) ? stepsData : [];
      setSteps(stepsList);

      // Auto-expand all steps by default
      const initialExpanded = {};
      stepsList.forEach((s, idx) => {
        initialExpanded[s.id || s.stepId || idx] = true;
      });
      setExpandedSteps(initialExpanded);
    } catch (err) {
      console.error('Failed to load execution detail:', err);
      setError(err?.response?.data?.message || err.message || 'Failed to load execution details.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchData();
  }, [executionId, companyId]);

  const toggleStep = (stepKey) => {
    setExpandedSteps((prev) => ({
      ...prev,
      [stepKey]: !prev[stepKey],
    }));
  };

  const copyToClipboard = (text) => {
    navigator.clipboard.writeText(text);
    setCopiedId(true);
    setTimeout(() => setCopiedId(false), 2000);
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case EXECUTION_STATUSES.COMPLETED:
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
            <CheckCircle2 className="w-3.5 h-3.5" />
            COMPLETED
          </span>
        );
      case EXECUTION_STATUSES.RUNNING:
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20 animate-pulse">
            <Clock className="w-3.5 h-3.5" />
            RUNNING
          </span>
        );
      case EXECUTION_STATUSES.FAILED:
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20">
            <XCircle className="w-3.5 h-3.5" />
            FAILED
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-slate-500/10 text-slate-500 dark:text-slate-400 border border-slate-500/20">
            {status || 'UNKNOWN'}
          </span>
        );
    }
  };

  const formatDuration = (ms) => {
    if (ms == null) return '-';
    if (ms < 1000) return `${ms}ms`;
    return `${(ms / 1000).toFixed(2)}s`;
  };

  return (
    <div className="min-h-screen bg-slate-50 dark:bg-slate-950 p-6 md:p-8 text-slate-900 dark:text-slate-100">
      <div className="max-w-6xl mx-auto space-y-6">
        {/* Back navigation & actions */}
        <div className="flex items-center justify-between gap-4">
          <button
            onClick={() => {
              const target = companyId ? `/company/${companyId}/automation/executions` : '/automation/executions';
              navigate(target);
            }}
            className="inline-flex items-center gap-2 text-sm font-medium text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white transition-colors"
          >
            <ArrowLeft className="w-4 h-4" />
            Back to Executions
          </button>

          <div className="flex items-center gap-3">
            {execution?.workflowId && (
              <button
                onClick={() => {
                  const target = companyId
                    ? `/company/${companyId}/automation/workflows/${execution.workflowId}`
                    : `/automation/workflows/${execution.workflowId}`;
                  navigate(target);
                }}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 text-slate-700 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors shadow-sm"
              >
                <ExternalLink className="w-3.5 h-3.5" />
                Open Workflow Editor
              </button>
            )}
            <button
              onClick={fetchData}
              disabled={loading}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 text-slate-700 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors shadow-sm disabled:opacity-50"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
          </div>
        </div>

        {error && (
          <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-600 dark:text-rose-400 text-sm flex items-center justify-between">
            <span>{error}</span>
            <button onClick={fetchData} className="text-xs font-semibold underline hover:no-underline">
              Retry
            </button>
          </div>
        )}

        {loading && !execution ? (
          <div className="p-16 text-center text-slate-500 dark:text-slate-400">
            <RefreshCw className="w-6 h-6 animate-spin mx-auto mb-2 text-indigo-500" />
            <p className="text-sm">Loading execution trace...</p>
          </div>
        ) : execution ? (
          <>
            {/* Execution Overview Card */}
            <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 p-6 shadow-sm space-y-4">
              <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 pb-4 border-b border-slate-100 dark:border-slate-800">
                <div>
                  <div className="flex items-center gap-2 mb-1">
                    <span className="text-xs font-mono px-2 py-0.5 rounded bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-400">
                      ID: {executionId}
                    </span>
                    <button
                      onClick={() => copyToClipboard(executionId)}
                      className="p-1 hover:bg-slate-100 dark:hover:bg-slate-800 rounded transition-colors text-slate-400 hover:text-slate-600 dark:hover:text-slate-300"
                      title="Copy Execution ID"
                    >
                      {copiedId ? <Check className="w-3.5 h-3.5 text-emerald-500" /> : <Copy className="w-3.5 h-3.5" />}
                    </button>
                  </div>
                  <h1 className="text-xl font-bold text-slate-900 dark:text-white">
                    {execution.workflowName || 'Workflow Execution'}
                  </h1>
                </div>
                <div>{getStatusBadge(execution.status)}</div>
              </div>

              {/* Metrics Grid */}
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4 pt-2">
                <div>
                  <span className="text-xs text-slate-400 block mb-0.5">Trigger Source</span>
                  <span className="text-sm font-semibold text-slate-800 dark:text-slate-200">
                    {execution.triggerSource || 'MANUAL_TEST'}
                  </span>
                </div>
                <div>
                  <span className="text-xs text-slate-400 block mb-0.5">Total Duration</span>
                  <span className="text-sm font-mono font-semibold text-slate-800 dark:text-slate-200">
                    {formatDuration(execution.durationMs)}
                  </span>
                </div>
                <div>
                  <span className="text-xs text-slate-400 block mb-0.5">Started At</span>
                  <span className="text-sm text-slate-800 dark:text-slate-200">
                    {execution.startedAt ? new Date(execution.startedAt).toLocaleString() : '-'}
                  </span>
                </div>
                <div>
                  <span className="text-xs text-slate-400 block mb-0.5">Completed At</span>
                  <span className="text-sm text-slate-800 dark:text-slate-200">
                    {execution.completedAt ? new Date(execution.completedAt).toLocaleString() : '-'}
                  </span>
                </div>
              </div>

              {execution.errorMessage && (
                <div className="p-3.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-600 dark:text-rose-400 text-xs font-mono">
                  <strong>Execution Error:</strong> {execution.errorMessage}
                </div>
              )}
            </div>

            {/* View Tabs */}
            <div className="flex items-center gap-2 border-b border-slate-200 dark:border-slate-800">
              <button
                onClick={() => setActiveTab('steps')}
                className={`px-4 py-2 text-sm font-semibold border-b-2 transition-colors ${
                  activeTab === 'steps'
                    ? 'border-indigo-600 text-indigo-600 dark:text-indigo-400'
                    : 'border-transparent text-slate-500 hover:text-slate-800 dark:hover:text-slate-200'
                }`}
              >
                Step-by-Step Execution Trace ({steps.length})
              </button>
              <button
                onClick={() => setActiveTab('raw')}
                className={`px-4 py-2 text-sm font-semibold border-b-2 transition-colors ${
                  activeTab === 'raw'
                    ? 'border-indigo-600 text-indigo-600 dark:text-indigo-400'
                    : 'border-transparent text-slate-500 hover:text-slate-800 dark:hover:text-slate-200'
                }`}
              >
                Raw Execution State (JSON)
              </button>
            </div>

            {/* Tab: Steps Trace */}
            {activeTab === 'steps' && (
              <div className="space-y-4">
                {steps.length === 0 ? (
                  <div className="text-center py-12 bg-white dark:bg-slate-900 rounded-xl border border-dashed border-slate-200 dark:border-slate-800">
                    <p className="text-sm text-slate-500 dark:text-slate-400">No individual step traces recorded.</p>
                  </div>
                ) : (
                  steps.map((step, idx) => {
                    const stepKey = step.id || step.stepId || idx;
                    const isExpanded = expandedSteps[stepKey];
                    const isSuccess = step.status === 'COMPLETED' || step.status === 'SUCCESS';
                    const isFail = step.status === 'FAILED';

                    return (
                      <div
                        key={stepKey}
                        className="bg-white dark:bg-slate-900 rounded-xl border border-slate-200 dark:border-slate-800 overflow-hidden shadow-sm transition-colors"
                      >
                        <div
                          onClick={() => toggleStep(stepKey)}
                          className="focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-primary)]/40 p-4 flex items-center justify-between cursor-pointer hover:bg-slate-50/75 dark:hover:bg-slate-800/40 select-none"
                         role="button" tabIndex={0} onKeyDown={(e) => { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); (() => toggleStep(stepKey))(e); } }}>
                          <div className="flex items-center gap-3">
                            <span className="flex items-center justify-center w-6 h-6 rounded-full text-xs font-bold bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300">
                              {idx + 1}
                            </span>
                            {isSuccess ? (
                              <CheckCircle2 className="w-5 h-5 text-emerald-500" />
                            ) : isFail ? (
                              <XCircle className="w-5 h-5 text-rose-500" />
                            ) : (
                              <Clock className="w-5 h-5 text-amber-500" />
                            )}
                            <div>
                              <div className="flex items-center gap-2">
                                <span className="font-semibold text-sm text-slate-900 dark:text-white">
                                  {step.nodeName || step.nodeId || `Node ${idx + 1}`}
                                </span>
                                <span className="text-xs font-mono px-2 py-0.5 rounded bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400">
                                  {step.nodeType || 'step'}
                                </span>
                              </div>
                            </div>
                          </div>

                          <div className="flex items-center gap-4">
                            <span className="font-mono text-xs text-slate-500 dark:text-slate-400">
                              {formatDuration(step.durationMs)}
                            </span>
                            {isExpanded ? (
                              <ChevronDown className="w-4 h-4 text-slate-400" />
                            ) : (
                              <ChevronRight className="w-4 h-4 text-slate-400" />
                            )}
                          </div>
                        </div>

                        {/* Collapsible Step Body */}
                        {isExpanded && (
                          <div className="p-4 bg-slate-50/50 dark:bg-slate-950/40 border-t border-slate-100 dark:border-slate-800 space-y-4">
                            {step.errorMessage && (
                              <div className="p-3 rounded-lg bg-rose-500/10 border border-rose-500/20 text-rose-600 dark:text-rose-400 text-xs font-mono">
                                <strong>Error:</strong> {step.errorMessage}
                              </div>
                            )}

                            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                              {/* Input Data */}
                              <div>
                                <div className="flex items-center justify-between mb-1.5">
                                  <span className="text-xs font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wider">
                                    Input Payload
                                  </span>
                                  <button
                                    onClick={() => copyToClipboard(JSON.stringify(step.inputData || {}, null, 2))}
                                    className="text-xs text-indigo-600 dark:text-indigo-400 hover:underline inline-flex items-center gap-1"
                                  >
                                    <Copy className="w-3 h-3" /> Copy
                                  </button>
                                </div>
                                <pre className="p-3 bg-white dark:bg-slate-900 rounded-lg border border-slate-200 dark:border-slate-800 text-xs font-mono text-slate-800 dark:text-slate-200 overflow-x-auto max-h-60">
                                  {JSON.stringify(step.inputData || {}, null, 2)}
                                </pre>
                              </div>

                              {/* Output Data */}
                              <div>
                                <div className="flex items-center justify-between mb-1.5">
                                  <span className="text-xs font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wider">
                                    Output Payload
                                  </span>
                                  <button
                                    onClick={() => copyToClipboard(JSON.stringify(step.outputData || {}, null, 2))}
                                    className="text-xs text-indigo-600 dark:text-indigo-400 hover:underline inline-flex items-center gap-1"
                                  >
                                    <Copy className="w-3 h-3" /> Copy
                                  </button>
                                </div>
                                <pre className="p-3 bg-white dark:bg-slate-900 rounded-lg border border-slate-200 dark:border-slate-800 text-xs font-mono text-slate-800 dark:text-slate-200 overflow-x-auto max-h-60">
                                  {JSON.stringify(step.outputData || {}, null, 2)}
                                </pre>
                              </div>
                            </div>
                          </div>
                        )}
                      </div>
                    );
                  })
                )}
              </div>
            )}

            {/* Tab: Raw JSON */}
            {activeTab === 'raw' && (
              <div className="bg-white dark:bg-slate-900 rounded-xl border border-slate-200 dark:border-slate-800 p-4 shadow-sm space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
                    Full Execution Snapshot
                  </span>
                  <button
                    onClick={() => copyToClipboard(JSON.stringify(execution, null, 2))}
                    className="text-xs text-indigo-600 dark:text-indigo-400 hover:underline inline-flex items-center gap-1"
                  >
                    <Copy className="w-3 h-3" /> Copy JSON
                  </button>
                </div>
                <pre className="p-4 bg-slate-50 dark:bg-slate-950 rounded-lg text-xs font-mono text-slate-800 dark:text-slate-200 overflow-x-auto max-h-[600px]">
                  {JSON.stringify(execution, null, 2)}
                </pre>
              </div>
            )}
          </>
        ) : null}
      </div>
    </div>
  );
}

export default AutomationExecutionDetailPage;
