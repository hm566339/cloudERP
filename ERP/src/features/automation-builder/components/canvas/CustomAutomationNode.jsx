import React, { memo } from 'react';
import { Handle, Position } from '@xyflow/react';
import { getNodeMetadata } from '../../registry/nodeRegistry.js';
import { CATEGORY_METADATA } from '../../constants/nodeTypes.js';
import { AlertCircle, CheckCircle2, Clock, XCircle, Diamond, Play } from 'lucide-react';

function CustomAutomationNode({ id, data, selected }) {
  const { nodeType, label, configuration, executionStatus } = data;
  const meta = getNodeMetadata(nodeType);

  const category = meta?.category || 'logic';
  const categoryMeta = CATEGORY_METADATA[category] || CATEGORY_METADATA.logic;
  const IconComponent = meta?.icon || AlertCircle;
  const isTrigger = meta?.isTrigger || false;
  const isCondition = nodeType === 'condition:if';
  const ports = meta?.ports || { inputs: [], outputs: [{ id: 'default', label: 'Out' }] };

  // Status icon during test runs
  const renderStatusBadge = () => {
    if (!executionStatus) return null;
    switch (executionStatus) {
      case 'RUNNING':
        return (
          <span className="flex items-center gap-1 text-[10px] font-semibold text-amber-600 bg-amber-500/10 px-1.5 py-0.5 rounded-full border border-amber-500/30 animate-pulse">
            <Clock className="w-3 h-3 animate-spin" /> Running
          </span>
        );
      case 'COMPLETED':
        return (
          <span className="flex items-center gap-1 text-[10px] font-semibold text-emerald-600 bg-emerald-500/10 px-1.5 py-0.5 rounded-full border border-emerald-500/30">
            <CheckCircle2 className="w-3 h-3" /> Done
          </span>
        );
      case 'FAILED':
        return (
          <span className="flex items-center gap-1 text-[10px] font-semibold text-rose-600 bg-rose-500/10 px-1.5 py-0.5 rounded-full border border-rose-500/30">
            <XCircle className="w-3 h-3" /> Failed
          </span>
        );
      default:
        return null;
    }
  };

  /* ─────────────────────────────────────────────────────────────
     FLOWCHART SYMBOLOGY:
     1. Start / Trigger   -> Stadium / Capsule Pill (Flowchart Start Symbol)
     2. Decision (If/Else)-> Diamond Identity (Flowchart Rhombus Symbol)
     3. Process / Action  -> Crisp Rectangle (Flowchart Process Symbol)
     ───────────────────────────────────────────────────────────── */

  // 1. TRIGGER / START NODE (Stadium / Capsule shape)
  if (isTrigger) {
    return (
      <div
        className={`relative w-[280px] bg-white dark:bg-slate-900 border-2 rounded-2xl shadow-sm transition-all duration-150 ${
          selected
            ? 'border-emerald-500 ring-2 ring-emerald-500/30 shadow-emerald-500/10'
            : 'border-emerald-400 dark:border-emerald-700 hover:border-emerald-500 hover:shadow-md'
        }`}
      >
        <div className="p-3">
          <div className="flex items-center justify-between gap-2 mb-2">
            <span className="inline-flex items-center gap-1 px-2 py-0.5 text-[9px] font-extrabold uppercase tracking-wider rounded-full bg-emerald-100 text-emerald-800 dark:bg-emerald-950/80 dark:text-emerald-300 border border-emerald-300 dark:border-emerald-800">
              <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse" /> START TRIGGER
            </span>
            {renderStatusBadge()}
          </div>
          <div className="flex items-center gap-2.5">
            <div className="p-1.5 rounded-lg bg-emerald-50 dark:bg-emerald-950/60 border border-emerald-200 dark:border-emerald-800 text-emerald-600 dark:text-emerald-400 shrink-0">
              <IconComponent className="w-4 h-4" />
            </div>
            <div className="min-w-0 flex-1">
              <h4 className="text-xs font-bold text-slate-900 dark:text-slate-100 truncate">
                {label || meta?.label || id}
              </h4>
              <p className="text-[10px] text-slate-500 dark:text-slate-400 truncate">
                {meta?.label || 'Workflow Entry Event'}
              </p>
            </div>
          </div>
        </div>

        {/* Centered Flowchart Bottom Outlet */}
        <Handle
          type="source"
          position={Position.Bottom}
          id="default"
          className="!w-2.5 !h-2.5 !bg-emerald-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-150 transition-all !bottom-0 !left-1/2 !-translate-x-1/2 !translate-y-1/2 rounded-full z-10"
        />
      </div>
    );
  }

  // 2. DECISION / IF-ELSE BRANCH NODE (Flowchart Decision Diamond Symbology)
  if (isCondition) {
    return (
      <div
        className={`relative w-[280px] bg-white dark:bg-slate-900 border-2 rounded-xl shadow-sm transition-all duration-150 ${
          selected
            ? 'border-amber-500 ring-2 ring-amber-500/30 shadow-amber-500/10'
            : 'border-amber-400 dark:border-amber-600 hover:border-amber-500 hover:shadow-md'
        }`}
      >
        {/* Incoming Flowchart Target Handle (Top) */}
        <Handle
          type="target"
          position={Position.Top}
          id="default"
          className="!w-2.5 !h-2.5 !bg-slate-400 dark:!bg-slate-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-150 transition-all !top-0 !left-1/2 !-translate-x-1/2 !-translate-y-1/2 rounded-full z-10"
        />

        <div className="p-3">
          <div className="flex items-center justify-between gap-2 mb-2">
            <span className="inline-flex items-center gap-1 px-2 py-0.5 text-[9px] font-extrabold uppercase tracking-wider rounded-full bg-amber-100 text-amber-900 dark:bg-amber-950/80 dark:text-amber-300 border border-amber-300 dark:border-amber-700">
              <Diamond className="w-2.5 h-2.5 fill-amber-500 text-amber-600" /> DECISION
            </span>
            {renderStatusBadge()}
          </div>

          <div className="flex items-center gap-2 mb-2">
            <div className="p-1 rounded-md bg-amber-50 dark:bg-amber-950/60 border border-amber-200 dark:border-amber-800 text-amber-600 dark:text-amber-400 shrink-0">
              <IconComponent className="w-3.5 h-3.5" />
            </div>
            <h4 className="text-xs font-bold text-slate-900 dark:text-slate-100 truncate">
              {label || meta?.label || 'If / Else Branch'}
            </h4>
          </div>

          {/* Decision Question Box */}
          <div className="text-center font-mono text-[11px] font-semibold px-2 py-1.5 rounded-lg bg-amber-50/80 dark:bg-amber-950/40 border border-amber-200/80 dark:border-amber-800 text-amber-900 dark:text-amber-200 truncate">
            {configuration?.expression ? `? ${configuration.expression}` : '? Expression Required'}
          </div>
        </div>

        {/* Left Branch Outlet: FALSE */}
        <div className="absolute -left-16 top-1/2 -translate-y-1/2 flex items-center pointer-events-none select-none z-20">
          <span className="px-1.5 py-0.5 text-[9px] font-extrabold uppercase rounded shadow-xs border bg-rose-50 text-rose-700 border-rose-300 dark:bg-rose-950 dark:text-rose-300 dark:border-rose-800">
            ◀ FALSE
          </span>
        </div>
        <Handle
          type="source"
          position={Position.Left}
          id="false"
          className="!w-2.5 !h-2.5 !bg-rose-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-150 transition-all !left-0 !top-1/2 !-translate-y-1/2 !-translate-x-1/2 rounded-full z-10"
        />

        {/* Right Branch Outlet: TRUE */}
        <Handle
          type="source"
          position={Position.Right}
          id="true"
          className="!w-2.5 !h-2.5 !bg-emerald-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-150 transition-all !right-0 !top-1/2 !-translate-y-1/2 !translate-x-1/2 rounded-full z-10"
        />
        <div className="absolute -right-16 top-1/2 -translate-y-1/2 flex items-center pointer-events-none select-none z-20">
          <span className="px-1.5 py-0.5 text-[9px] font-extrabold uppercase rounded shadow-xs border bg-emerald-50 text-emerald-700 border-emerald-300 dark:bg-emerald-950 dark:text-emerald-300 dark:border-emerald-800">
            TRUE ▶
          </span>
        </div>
      </div>
    );
  }

  // 3. PROCESS / ACTION NODE (Crisp Flowchart Rectangle)
  return (
    <div
      className={`relative w-[280px] bg-white dark:bg-slate-900 border-2 rounded-lg shadow-sm transition-all duration-150 ${
        selected
          ? 'border-indigo-500 ring-2 ring-indigo-500/30 shadow-indigo-500/10'
          : 'border-slate-300 dark:border-slate-700 hover:border-slate-400 hover:shadow-md'
      }`}
    >
      {/* Incoming Flowchart Target Handle (Top) */}
      <Handle
        type="target"
        position={Position.Top}
        id="default"
        className="!w-2.5 !h-2.5 !bg-slate-400 dark:!bg-slate-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-150 transition-all !top-0 !left-1/2 !-translate-x-1/2 !-translate-y-1/2 rounded-full z-10"
      />

      <div className="p-3">
        <div className="flex items-center justify-between gap-2 mb-2">
          <span className={`inline-flex items-center gap-1 px-2 py-0.5 text-[9px] font-extrabold uppercase tracking-wider rounded-md border ${categoryMeta.badgeClass}`}>
            {meta?.category || 'action'}
          </span>
          {renderStatusBadge()}
        </div>

        <div className="flex items-center gap-2.5">
          <div className="p-1.5 rounded-lg bg-slate-100 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 text-indigo-600 dark:text-indigo-400 shrink-0">
            <IconComponent className="w-4 h-4" />
          </div>
          <div className="min-w-0 flex-1">
            <h4 className="text-xs font-bold text-slate-900 dark:text-slate-100 truncate">
              {label || meta?.label || id}
            </h4>
            <span className="text-[10px] text-slate-500 dark:text-slate-400 truncate block">
              {meta?.label || nodeType}
            </span>
          </div>
        </div>

        {/* Compact summary chip if configured */}
        {configuration && Object.keys(configuration).length > 0 && (
          <div className="mt-2 text-[10px] text-slate-600 dark:text-slate-300 bg-slate-50 dark:bg-slate-850 px-2 py-1 rounded border border-slate-200 dark:border-slate-800 font-mono truncate">
            {configuration.url || configuration.method || configuration.to || configuration.event || meta?.description || 'Configured'}
          </div>
        )}
      </div>

      {/* Outgoing Flowchart Source Handle (Centered Bottom) */}
      <Handle
        type="source"
        position={Position.Bottom}
        id={ports.outputs[0]?.id || 'default'}
        className="!w-2.5 !h-2.5 !bg-indigo-500 !border-2 !border-white dark:!border-slate-900 hover:!scale-150 transition-all !bottom-0 !left-1/2 !-translate-x-1/2 !translate-y-1/2 rounded-full z-10"
      />
    </div>
  );
}

export default memo(CustomAutomationNode);
