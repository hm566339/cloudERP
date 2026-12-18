import React, { useState, useEffect } from 'react';
import {
  X,
  Play,
  CheckCircle2,
  AlertCircle,
  Clock,
  Terminal,
  RefreshCw,
  Copy,
  Check,
} from 'lucide-react';
import WorkflowStatusBadge from '../common/WorkflowStatusBadge.jsx';
import automationApi from '../../api/automationApi.js';

export function ExecutionDebugger({
  executionId,
  workflowId,
  companyId,
  isOpen,
  onClose,
}) {
  const [execution, setExecution] = useState(null);
  const [steps, setSteps] = useState([]);
  const [selectedStep, setSelectedStep] = useState(null);
  const [loading, setLoading] = useState(false);
  const [copiedPayload, setCopiedPayload] = useState(false);

  const loadExecutionData = async () => {
    if (!executionId) return;
    setLoading(true);
    try {
      const execRes = await automationApi.getExecutionById(executionId, { companyId });
      const execData = execRes?.data || execRes;
      setExecution(execData);

      const stepsRes = await automationApi.getExecutionSteps(executionId, { companyId });
      const stepsData = stepsRes?.data || stepsRes || [];
      setSteps(stepsData);

      if (stepsData.length > 0 && !selectedStep) {
        setSelectedStep(stepsData[0]);
      }
    } catch (err) {
      console.error('Failed to load execution debugger trace:', err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen && executionId) {
      loadExecutionData();
    }
  }, [isOpen, executionId]);

  useEffect(() => {
    if (!isOpen || !executionId) return undefined;
    const isPending = execution?.status === 'QUEUED' || execution?.status === 'RUNNING';
    if (!isPending) return undefined;

    const timer = setInterval(() => {
      loadExecutionData();
    }, 2000);
    return () => clearInterval(timer);
  }, [isOpen, executionId, execution?.status]);

  if (!isOpen) return null;

  const copyPayload = (payload) => {
    navigator.clipboard.writeText(typeof payload === 'string' ? payload : JSON.stringify(payload, null, 2));
    setCopiedPayload(true);
    setTimeout(() => setCopiedPayload(false), 2000);
  };

  return (
    <div className="fixed inset-x-0 bottom-0 z-30 h-80 bg-white dark:bg-slate-900 border-t border-slate-200 dark:border-slate-800 shadow-2xl flex flex-col animate-in slide-in-from-bottom duration-200">
      {/* Drawer Header */}
      <div className="px-4 py-2.5 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between bg-slate-50/80 dark:bg-slate-850">
        <div className="flex items-center gap-3">
          <div className="flex items-center gap-1.5 font-semibold text-xs text-slate-800 dark:text-slate-100">
            <Terminal className="w-4 h-4 text-indigo-500" />
            Execution Debugger
          </div>
          {execution && (
            <>
              <span className="text-slate-300 dark:text-slate-700">|</span>
              <WorkflowStatusBadge status={execution.status} size="xs" />
              <span className="text-[11px] text-slate-400 font-mono">
                ID: {execution.id?.substring(0, 8)}...
              </span>
              <span className="text-[11px] text-slate-400">
                Duration: {execution.durationMs ? `${execution.durationMs}ms` : 'In progress...'}
              </span>
            </>
          )}
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={loadExecutionData}
            disabled={loading}
            className="p-1.5 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
            title="Refresh Trace"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          </button>
          <button
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
            title="Close Debugger"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      </div>

      {/* Main Debugger Body */}
      <div className="flex-1 flex overflow-hidden">
        {/* Left: Step Sequence Timeline */}
        <div className="w-80 border-r border-slate-100 dark:border-slate-800 overflow-y-auto p-2 space-y-1">
          <p className="px-2 py-1 text-[10px] font-semibold text-slate-400 uppercase tracking-wider">
            Executed Steps ({steps.length})
          </p>

          {steps.map((step) => {
            const isSelected = selectedStep?.id === step.id;
            return (
              <button
                key={step.id || step.nodeId}
                onClick={() => setSelectedStep(step)}
                className={`w-full text-left p-2 rounded-lg flex items-center justify-between text-xs transition-colors ${
                  isSelected
                    ? 'bg-indigo-50 dark:bg-indigo-950/60 border border-indigo-200 dark:border-indigo-800'
                    : 'hover:bg-slate-50 dark:hover:bg-slate-800/60 border border-transparent'
                }`}
              >
                <div className="min-w-0 pr-2">
                  <p className="font-medium text-slate-800 dark:text-slate-200 truncate">
                    {step.nodeName || step.nodeId}
                  </p>
                  <p className="text-[10px] font-mono text-slate-400 truncate">
                    {step.nodeType}
                  </p>
                </div>
                <div className="text-right shrink-0">
                  <WorkflowStatusBadge status={step.status} size="xs" />
                  <p className="text-[10px] text-slate-400 mt-0.5">
                    {step.durationMs ? `${step.durationMs}ms` : ''}
                  </p>
                </div>
              </button>
            );
          })}

          {steps.length === 0 && !loading && (
            <p className="p-4 text-center text-xs text-slate-400 italic">No executed steps recorded.</p>
          )}
        </div>

        {/* Right: Step Payloads & Error Inspection */}
        <div className="flex-1 flex flex-col overflow-hidden bg-slate-50/50 dark:bg-slate-950/50">
          {selectedStep ? (
            <div className="flex-1 flex overflow-hidden">
              {/* Input Payload */}
              <div className="flex-1 p-3 border-r border-slate-200 dark:border-slate-800 flex flex-col min-w-0">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                    Input Payload
                  </span>
                  <button
                    onClick={() => copyPayload(selectedStep.inputPayload)}
                    className="text-[11px] text-slate-400 hover:text-slate-600 flex items-center gap-1"
                  >
                    {copiedPayload ? <Check className="w-3 h-3 text-emerald-500" /> : <Copy className="w-3 h-3" />}
                    Copy
                  </button>
                </div>
                <pre className="flex-1 overflow-auto p-2.5 font-mono text-[11px] bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-lg text-slate-800 dark:text-slate-200">
                  {formatJson(selectedStep.inputPayload)}
                </pre>
              </div>

              {/* Output Payload / Error Details */}
              <div className="flex-1 p-3 flex flex-col min-w-0">
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                    Output Result
                  </span>
                  <button
                    onClick={() => copyPayload(selectedStep.outputPayload)}
                    className="text-[11px] text-slate-400 hover:text-slate-600 flex items-center gap-1"
                  >
                    {copiedPayload ? <Check className="w-3 h-3 text-emerald-500" /> : <Copy className="w-3 h-3" />}
                    Copy
                  </button>
                </div>

                {selectedStep.errorDetails ? (
                  <div className="p-3 bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 rounded-lg text-xs text-rose-600 dark:text-rose-400 font-mono overflow-auto mb-2">
                    <p className="font-semibold mb-1">Execution Error:</p>
                    {selectedStep.errorDetails}
                  </div>
                ) : null}

                <pre className="flex-1 overflow-auto p-2.5 font-mono text-[11px] bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-lg text-slate-800 dark:text-slate-200">
                  {formatJson(selectedStep.outputPayload)}
                </pre>
              </div>
            </div>
          ) : (
            <div className="flex-1 flex items-center justify-center text-xs text-slate-400 italic">
              Select a step from the execution trace to inspect payloads.
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

function formatJson(data) {
  if (!data) return 'null';
  if (typeof data === 'object') {
    return JSON.stringify(data, null, 2);
  }
  try {
    const parsed = JSON.parse(data);
    return JSON.stringify(parsed, null, 2);
  } catch {
    return String(data);
  }
}

export default ExecutionDebugger;
