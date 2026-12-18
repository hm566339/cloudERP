import React, { useState } from 'react';
import { X, Play, AlertCircle, Code, Loader2 } from 'lucide-react';
import automationApi from '../../api/automationApi.js';
import CustomSelect from '../../../../components/common/CustomSelect.jsx';

export function TestRunModal({
  workflowId,
  companyId,
  isOpen,
  onClose,
  onExecutionStarted,
}) {
  const [triggerSource, setTriggerSource] = useState('MANUAL_TEST');
  const [payloadText, setPayloadText] = useState(
    '{\n  "orderId": "ORD-1001",\n  "amount": 75000.50,\n  "customerEmail": "acme@example.com",\n  "status": "APPROVED"\n}'
  );
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  if (!isOpen) return null;

  const handleRun = async (e) => {
    e.preventDefault();
    setError(null);

    let parsedPayload = {};
    try {
      if (payloadText.trim()) {
        parsedPayload = JSON.parse(payloadText);
      }
    } catch {
      setError('Invalid JSON payload. Please fix syntax errors before running.');
      return;
    }

    setLoading(true);
    try {
      const res = await automationApi.triggerExecution(
        workflowId,
        { triggerSource, payload: parsedPayload },
        { companyId }
      );
      const executionData = res?.data || res;
      onClose();
      if (onExecutionStarted) {
        onExecutionStarted(executionData.id || executionData.executionId);
      }
    } catch (err) {
      setError(err?.response?.data?.message || err.message || 'Execution failed to start');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-xs">
      <div className="w-full max-w-lg bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-2xl shadow-sm flex flex-col max-h-[85vh] animate-in fade-in zoom-in-95 duration-150">
        {/* Header */}
        <div className="p-4 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <div className="p-2 rounded-lg bg-emerald-50 dark:bg-emerald-950/60 text-emerald-600 dark:text-emerald-400">
              <Play className="w-4 h-4" />
            </div>
            <div>
              <h3 className="text-sm font-semibold text-slate-800 dark:text-slate-100">
                Execute Test Run
              </h3>
              <p className="text-xs text-slate-400">
                Simulate a live workflow run and inspect execution in the debugger.
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleRun} className="p-4 space-y-4 flex-1 overflow-y-auto">
          {error && (
            <div className="p-3 bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 rounded-xl text-xs text-rose-600 dark:text-rose-400 flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" />
              {error}
            </div>
          )}

          <div className="space-y-1">
            <label className="text-xs font-medium text-slate-700 dark:text-slate-300">
              Trigger Source Mode
            </label>
            <CustomSelect
              value={triggerSource}
              onChange={(e) => setTriggerSource(e.target.value)}
              options={[
                { value: 'MANUAL_TEST', label: 'Manual Canvas Test (MANUAL_TEST)' },
                { value: 'ERP_EVENT', label: 'ERP Domain Event Simulation (ERP_EVENT)' },
                { value: 'WEBHOOK', label: 'Inbound Webhook Simulation (WEBHOOK)' },
              ]}
              buttonClassName="w-full h-8 px-3 text-xs rounded-lg bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700"
              aria-label="Trigger Source Mode"
            />
          </div>

          <div className="space-y-1">
            <div className="flex items-center justify-between">
              <label className="text-xs font-medium text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
                <Code className="w-3.5 h-3.5 text-indigo-500" />
                Initial Trigger Payload (JSON)
              </label>
              <span className="text-[10px] text-slate-400">Available via $trigger</span>
            </div>
            <textarea
              rows={8}
              value={payloadText}
              onChange={(e) => setPayloadText(e.target.value)}
              className="w-full p-2.5 font-mono text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-indigo-500"
            />
          </div>

          <div className="p-3 bg-indigo-50/50 dark:bg-indigo-950/30 border border-indigo-200/60 dark:border-indigo-900/40 rounded-xl text-[11px] text-indigo-700 dark:text-indigo-300">
            This test run executes against the published version snapshot (or active draft if unpublished).
            Step-by-step payloads will be persisted and displayed in the Execution Debugger.
          </div>

          <div className="pt-2 flex justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-3.5 py-1.5 text-xs font-medium text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 rounded-lg transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={loading}
              className="inline-flex items-center gap-1.5 px-4 py-1.5 text-xs font-semibold text-white bg-emerald-600 hover:bg-emerald-700 rounded-lg shadow-sm transition-colors disabled:opacity-50"
            >
              {loading ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
              {loading ? 'Starting Run...' : 'Execute Run'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export default TestRunModal;
