import React, { memo } from 'react';
import { Handle, Position } from '@xyflow/react';
import { getNodeMetadata } from '../../registry/nodeRegistry.js';
import { CATEGORY_METADATA } from '../../constants/nodeTypes.js';
import { AlertCircle, CheckCircle2, Clock, XCircle } from 'lucide-react';

function CustomAutomationNode({ id, data, selected }) {
  const { nodeType, label, configuration, executionStatus } = data;
  const meta = getNodeMetadata(nodeType);

  const category = meta?.category || 'logic';
  const categoryMeta = CATEGORY_METADATA[category] || CATEGORY_METADATA.logic;
  const IconComponent = meta?.icon || AlertCircle;
  const isTrigger = meta?.isTrigger || false;
  const ports = meta?.ports || { inputs: [], outputs: [{ id: 'default', label: 'Out' }] };

  // Status icon during test runs
  const renderStatusBadge = () => {
    if (!executionStatus) return null;
    switch (executionStatus) {
      case 'RUNNING':
        return (
          <span className="flex items-center gap-1 text-xs font-medium text-amber-600 bg-amber-500/10 px-1.5 py-0.5 rounded-full border border-amber-500/30 animate-pulse">
            <Clock className="w-3 h-3 animate-spin" /> Running
          </span>
        );
      case 'COMPLETED':
        return (
          <span className="flex items-center gap-1 text-xs font-medium text-emerald-600 bg-emerald-500/10 px-1.5 py-0.5 rounded-full border border-emerald-500/30">
            <CheckCircle2 className="w-3 h-3" /> Done
          </span>
        );
      case 'FAILED':
        return (
          <span className="flex items-center gap-1 text-xs font-medium text-rose-600 bg-rose-500/10 px-1.5 py-0.5 rounded-full border border-rose-500/30">
            <XCircle className="w-3 h-3" /> Failed
          </span>
        );
      default:
        return null;
    }
  };

  return (
    <div
      className={`relative w-[280px] bg-white dark:bg-slate-900 border rounded-xl shadow-md transition-all duration-150 ${
        selected
          ? 'border-indigo-500 ring-2 ring-indigo-500/30 shadow-indigo-500/10'
          : 'border-slate-200 dark:border-slate-800 hover:border-slate-300 dark:hover:border-slate-700'
      }`}
    >
      {/* Input Handle (Centered Top, not on triggers) */}
      {!isTrigger && (
        <Handle
          type="target"
          position={Position.Top}
          id="default"
          className="!w-3.5 !h-3.5 !bg-slate-400 dark:!bg-slate-600 !border-2 !border-white dark:!border-slate-900 hover:!bg-indigo-500 hover:!scale-125 transition-all !top-0 !left-1/2 !-translate-x-1/2 !-translate-y-1/2"
        />
      )}

      {/* Node Header */}
      <div className="flex items-center justify-between p-3 border-b border-slate-100 dark:border-slate-800/80">
        <div className="flex items-center gap-2 min-w-0">
          <div className={`p-1.5 rounded-lg border shrink-0 ${categoryMeta.badgeClass}`}>
            <IconComponent className="w-4 h-4" />
          </div>
          <div className="min-w-0 flex-1">
            <h4 className="text-xs font-semibold text-slate-800 dark:text-slate-100 tracking-tight leading-snug truncate">
              {label || meta?.label || id}
            </h4>
            <span className="text-[10px] font-medium text-slate-400 uppercase tracking-wider truncate block">
              {meta?.label || nodeType}
            </span>
          </div>
        </div>
        <div className="shrink-0">{renderStatusBadge()}</div>
      </div>

      {/* Node Body / Summary Details */}
      <div className="p-3 text-xs text-slate-500 dark:text-slate-400 bg-slate-50/50 dark:bg-slate-900/40 rounded-b-xl">
        {isTrigger ? (
          <span className="italic text-[11px] text-emerald-600 dark:text-emerald-400 flex items-center gap-1 font-medium">
            Workflow Entry Point
          </span>
        ) : nodeType === 'condition:if' ? (
          <div className="truncate font-mono text-[11px] text-amber-600 dark:text-amber-400 bg-amber-500/5 px-1.5 py-0.5 rounded border border-amber-500/10">
            {configuration?.expression || 'No condition set'}
          </div>
        ) : (
          <span className="line-clamp-2 text-[11px]">
            {meta?.description || 'Configured automation step'}
          </span>
        )}
      </div>

      {/* If/Else Branch Node: Symmetrical Left (False) and Right (True) Handles */}
      {nodeType === 'condition:if' ? (
        <>
          {/* Left Branch Handle: False */}
          <div className="absolute -left-12 top-1/2 -translate-y-1/2 flex items-center pointer-events-none select-none z-10">
            <span className="px-1.5 py-0.5 text-[9px] font-bold uppercase rounded shadow-xs border bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/80 dark:text-rose-300 dark:border-rose-800">
              False
            </span>
          </div>
          <Handle
            type="source"
            position={Position.Left}
            id="false"
            className="!w-3.5 !h-3.5 !bg-rose-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-125 transition-all !left-0 !top-1/2 !-translate-y-1/2 !-translate-x-1/2"
          />

          {/* Right Branch Handle: True */}
          <Handle
            type="source"
            position={Position.Right}
            id="true"
            className="!w-3.5 !h-3.5 !bg-emerald-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-125 transition-all !right-0 !top-1/2 !-translate-y-1/2 !translate-x-1/2"
          />
          <div className="absolute -right-11 top-1/2 -translate-y-1/2 flex items-center pointer-events-none select-none z-10">
            <span className="px-1.5 py-0.5 text-[9px] font-bold uppercase rounded shadow-xs border bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/80 dark:text-emerald-300 dark:border-emerald-800">
              True
            </span>
          </div>
        </>
      ) : ports.outputs.length === 1 ? (
        /* Standard Single Output Handle (Centered Bottom) */
        <Handle
          type="source"
          position={Position.Bottom}
          id={ports.outputs[0]?.id || 'default'}
          className="!w-3.5 !h-3.5 !bg-indigo-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-125 transition-all !bottom-0 !left-1/2 !-translate-x-1/2 !translate-y-1/2"
        />
      ) : ports.outputs.length > 1 ? (
        /* Fallback for nodes with custom multi-outputs */
        <div className="absolute -bottom-3 left-0 right-0 flex justify-around px-4 pointer-events-none">
          {ports.outputs.map((outPort) => {
            const isTrue = outPort.id === 'true';
            return (
              <div key={outPort.id} className="relative flex flex-col items-center pointer-events-auto">
                <Handle
                  type="source"
                  position={Position.Bottom}
                  id={outPort.id}
                  className={`!relative !bottom-0 !w-3.5 !h-3.5 !border-2 !border-white dark:!border-slate-900 hover:!scale-125 transition-all ${
                    isTrue ? '!bg-emerald-500' : '!bg-rose-500'
                  }`}
                />
                <span
                  className={`text-[9px] font-bold uppercase mt-0.5 ${
                    isTrue ? 'text-emerald-600' : 'text-rose-600'
                  }`}
                >
                  {outPort.label}
                </span>
              </div>
            );
          })}
        </div>
      ) : null}
    </div>
  );
}

export default memo(CustomAutomationNode);
