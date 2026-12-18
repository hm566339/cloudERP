import React, { useState, useEffect } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import {
  Play,
  Clock,
  CheckCircle2,
  XCircle,
  AlertCircle,
  RefreshCw,
  Eye,
  Filter,
  Search,
  Terminal,
  ArrowRight,
  Shield,
  Layers,
} from 'lucide-react';
import automationApi from '../api/automationApi.js';
import { EXECUTION_STATUSES } from '../constants/nodeTypes.js';

export function AutomationExecutionsPage() {
  const navigate = useNavigate();
  const { companyId } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();

  const [executions, setExecutions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const selectedStatus = searchParams.get('status') || 'ALL';
  const workflowIdFilter = searchParams.get('workflowId') || '';

  const fetchExecutions = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await automationApi.listExecutions({
        workflowId: workflowIdFilter || undefined,
        status: selectedStatus !== 'ALL' ? selectedStatus : undefined,
        companyId,
      });
      const list = res?.data?.content || res?.data || res?.content || res || [];
      setExecutions(Array.isArray(list) ? list : []);
    } catch (err) {
      console.error('Failed to load executions:', err);
      setError(err?.response?.data?.message || err.message || 'Failed to load execution logs.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchExecutions();
  }, [selectedStatus, workflowIdFilter, companyId]);

  const handleStatusChange = (status) => {
    const next = new URLSearchParams(searchParams);
    if (status === 'ALL') {
      next.delete('status');
    } else {
      next.set('status', status);
    }
    setSearchParams(next);
  };

  const getStatusBadge = (status) => {
    switch (status) {
      case EXECUTION_STATUSES.COMPLETED:
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/20">
            <CheckCircle2 className="w-3.5 h-3.5" />
            Completed
          </span>
        );
      case EXECUTION_STATUSES.RUNNING:
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/20 animate-pulse">
            <Clock className="w-3.5 h-3.5" />
            Running
          </span>
        );
      case EXECUTION_STATUSES.FAILED:
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20">
            <XCircle className="w-3.5 h-3.5" />
            Failed
          </span>
        );
      case EXECUTION_STATUSES.CANCELLED:
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-slate-500/10 text-slate-600 dark:text-slate-400 border border-slate-500/20">
            <AlertCircle className="w-3.5 h-3.5" />
            Cancelled
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-slate-500/10 text-slate-500 dark:text-slate-400 border border-slate-500/20">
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
      {/* Header */}
      <div className="max-w-7xl mx-auto space-y-6">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <div className="flex items-center gap-2 mb-1">
              <span className="text-xs font-semibold px-2 py-0.5 rounded bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 border border-indigo-500/20">
                Automation Studio
              </span>
              <span className="text-xs text-slate-400 dark:text-slate-500">•</span>
              <span className="text-xs text-slate-500 dark:text-slate-400">Execution Runs</span>
            </div>
            <h1 className="text-2xl md:text-3xl font-bold tracking-tight text-slate-900 dark:text-white">
              Execution Logs & Telemetry
            </h1>
            <p className="text-sm text-slate-500 dark:text-slate-400 mt-1">
              Real-time audit log of automated workflow executions, duration, and node-level step traces.
            </p>
          </div>

          <div className="flex items-center gap-3">
            <button
              onClick={() => {
                const target = companyId ? `/company/${companyId}/automation/workflows` : '/automation/workflows';
                navigate(target);
              }}
              className="inline-flex items-center gap-2 px-3.5 py-2 text-sm font-medium rounded-lg border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 text-slate-700 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors shadow-sm"
            >
              <Layers className="w-4 h-4 text-indigo-500" />
              Workflows Catalog
            </button>
            <button
              onClick={fetchExecutions}
              disabled={loading}
              className="inline-flex items-center gap-2 px-3.5 py-2 text-sm font-medium rounded-lg border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 text-slate-700 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors shadow-sm disabled:opacity-50"
            >
              <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
          </div>
        </div>

        {/* Filter Toolbar */}
        <div className="flex flex-wrap items-center gap-2 bg-white dark:bg-slate-900 p-2 rounded-xl border border-slate-200 dark:border-slate-800 shadow-sm">
          {['ALL', 'COMPLETED', 'RUNNING', 'FAILED', 'CANCELLED'].map((st) => (
            <button
              key={st}
              onClick={() => handleStatusChange(st)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                selectedStatus === st
                  ? 'bg-indigo-600 text-white shadow-sm'
                  : 'text-slate-600 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800'
              }`}
            >
              {st}
            </button>
          ))}
        </div>

        {/* Main Content */}
        {error && (
          <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-600 dark:text-rose-400 text-sm flex items-center justify-between">
            <span>{error}</span>
            <button onClick={fetchExecutions} className="text-xs font-semibold underline hover:no-underline">
              Retry
            </button>
          </div>
        )}

        {loading ? (
          <div className="p-12 text-center text-slate-500 dark:text-slate-400">
            <RefreshCw className="w-6 h-6 animate-spin mx-auto mb-2 text-indigo-500" />
            <p className="text-sm">Loading execution logs...</p>
          </div>
        ) : executions.length === 0 ? (
          <div className="text-center py-16 px-4 bg-white dark:bg-slate-900 rounded-2xl border border-dashed border-slate-200 dark:border-slate-800">
            <Terminal className="w-12 h-12 mx-auto text-slate-400 mb-3" />
            <h3 className="text-base font-semibold text-slate-800 dark:text-slate-200">No executions found</h3>
            <p className="text-sm text-slate-500 dark:text-slate-400 max-w-sm mx-auto mt-1">
              Trigger a test run from the visual Automation Studio editor to generate live execution records.
            </p>
          </div>
        ) : (
          <div className="overflow-hidden rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm text-slate-600 dark:text-slate-300">
                <thead className="bg-slate-50/75 dark:bg-slate-950/50 text-xs font-semibold uppercase tracking-wider text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800">
                  <tr>
                    <th scope="col" className="px-6 py-4">Execution ID</th>
                    <th scope="col" className="px-6 py-4">Workflow</th>
                    <th scope="col" className="px-6 py-4">Trigger Source</th>
                    <th scope="col" className="px-6 py-4">Status</th>
                    <th scope="col" className="px-6 py-4">Duration</th>
                    <th scope="col" className="px-6 py-4">Started At</th>
                    <th scope="col" className="px-6 py-4 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800/60">
                  {executions.map((item) => {
                    const execId = item.id || item.executionId;
                    const wfName = item.workflowName || item.workflow?.name || 'Automation Workflow';
                    const wfId = item.workflowId || item.workflow?.id;
                    const started = item.startedAt ? new Date(item.startedAt).toLocaleString() : '-';

                    return (
                      <tr key={execId} className="hover:bg-slate-50/60 dark:hover:bg-slate-800/40 transition-colors">
                        <td className="px-6 py-4 font-mono text-xs text-indigo-600 dark:text-indigo-400">
                          {execId ? `${execId.substring(0, 8)}...` : '-'}
                        </td>
                        <td className="px-6 py-4 font-medium text-slate-900 dark:text-white">
                          {wfId ? (
                            <button
                              onClick={() => {
                                const target = companyId
                                  ? `/company/${companyId}/automation/workflows/${wfId}`
                                  : `/automation/workflows/${wfId}`;
                                navigate(target);
                              }}
                              className="hover:text-indigo-600 dark:hover:text-indigo-400 text-left transition-colors"
                            >
                              {wfName}
                            </button>
                          ) : (
                            wfName
                          )}
                        </td>
                        <td className="px-6 py-4">
                          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-xs bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300 font-mono">
                            {item.triggerSource || 'MANUAL_TEST'}
                          </span>
                        </td>
                        <td className="px-6 py-4">{getStatusBadge(item.status)}</td>
                        <td className="px-6 py-4 font-mono text-xs">{formatDuration(item.durationMs)}</td>
                        <td className="px-6 py-4 text-xs text-slate-500 dark:text-slate-400">{started}</td>
                        <td className="px-6 py-4 text-right">
                          <button
                            onClick={() => {
                              const target = companyId
                                ? `/company/${companyId}/automation/executions/${execId}`
                                : `/automation/executions/${execId}`;
                              navigate(target);
                            }}
                            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400 hover:bg-indigo-100 dark:hover:bg-indigo-900/60 transition-colors"
                          >
                            <Eye className="w-3.5 h-3.5" />
                            View Trace
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

export default AutomationExecutionsPage;
