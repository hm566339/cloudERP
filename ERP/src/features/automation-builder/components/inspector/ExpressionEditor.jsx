import React, { useState, useMemo } from 'react';
import { Check, AlertTriangle, Code, Variable, Plus } from 'lucide-react';
import { validateExpressionString, getAvailableVariables } from '../../utils/expressionHelper.js';

export function ExpressionEditor({
  value = '',
  onChange,
  nodes = [],
  edges = [],
  currentNodeId = null,
  placeholder = 'e.g., $trigger.amount > 50000',
  label = 'Expression',
  helpText = '',
}) {
  const [showVariablePicker, setShowVariablePicker] = useState(false);
  const [searchVar, setSearchVar] = useState('');

  const validation = useMemo(() => validateExpressionString(value), [value]);

  const availableVars = useMemo(
    () => getAvailableVariables(nodes, edges, currentNodeId),
    [nodes, edges, currentNodeId]
  );

  const filteredVars = useMemo(() => {
    if (!searchVar.trim()) return availableVars;
    const q = searchVar.toLowerCase();
    return availableVars.filter(
      (v) => v.label.toLowerCase().includes(q) || v.detail.toLowerCase().includes(q)
    );
  }, [availableVars, searchVar]);

  const insertVariable = (token) => {
    const updated = value ? `${value} ${token}` : token;
    onChange(updated);
    setShowVariablePicker(false);
  };

  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between">
        <label className="text-xs font-medium text-slate-700 dark:text-slate-300 flex items-center gap-1.5">
          <Code className="w-3.5 h-3.5 text-indigo-500" />
          {label}
        </label>
        <button
          type="button"
          onClick={() => setShowVariablePicker(!showVariablePicker)}
          className="text-[11px] text-indigo-600 dark:text-indigo-400 hover:text-indigo-700 flex items-center gap-1 font-medium hover:underline"
        >
          <Variable className="w-3 h-3" /> Insert Variable
        </button>
      </div>

      {/* Expression Input Area */}
      <div className="relative">
        <textarea
          rows={3}
          value={value}
          onChange={(e) => onChange(e.target.value)}
          placeholder={placeholder}
          className={`w-full p-2.5 font-mono text-xs bg-slate-50 dark:bg-slate-800/80 border rounded-lg focus:outline-none focus:ring-1 text-slate-800 dark:text-slate-200 placeholder:text-slate-400 ${
            validation.isValid
              ? 'border-slate-200 dark:border-slate-700 focus:ring-indigo-500'
              : 'border-rose-400 focus:ring-rose-500'
          }`}
        />

        {/* Live Syntax Validation Indicator */}
        <div className="absolute right-2 top-2">
          {value ? (
            validation.isValid ? (
              <span title="Valid Expression Syntax">
                <Check className="w-3.5 h-3.5 text-emerald-500" />
              </span>
            ) : (
              <span title={validation.error}>
                <AlertTriangle className="w-3.5 h-3.5 text-rose-500" />
              </span>
            )
          ) : null}
        </div>
      </div>

      {/* Validation Error Message */}
      {!validation.isValid && (
        <p className="text-[11px] text-rose-500 flex items-center gap-1">
          <AlertTriangle className="w-3 h-3 shrink-0" />
          {validation.error}
        </p>
      )}

      {/* Variable Autocomplete Picker Dropdown */}
      {showVariablePicker && (
        <div className="p-3 bg-white dark:bg-slate-850 border border-slate-200 dark:border-slate-700 rounded-xl shadow-lg space-y-2 animate-in fade-in duration-100">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-semibold text-slate-600 dark:text-slate-300">
              Available Upstream Variables
            </span>
            <input
              type="text"
              placeholder="Search variables..."
              value={searchVar}
              onChange={(e) => setSearchVar(e.target.value)}
              className="text-[11px] px-2 py-0.5 bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded text-slate-700 dark:text-slate-200"
            />
          </div>

          <div className="max-h-48 overflow-y-auto space-y-1 pr-1">
            {filteredVars.map((v) => (
              <button
                key={v.label}
                type="button"
                onClick={() => insertVariable(v.value || v.label)}
                className="w-full text-left p-1.5 rounded-lg hover:bg-indigo-50 dark:hover:bg-indigo-950/60 flex items-center justify-between text-xs group transition-colors"
              >
                <div>
                  <span className="font-mono text-indigo-600 dark:text-indigo-400 font-medium">
                    {v.label}
                  </span>
                  <p className="text-[10px] text-slate-400">{v.detail}</p>
                </div>
                <Plus className="w-3.5 h-3.5 text-slate-400 group-hover:text-indigo-600" />
              </button>
            ))}
          </div>
        </div>
      )}

      {helpText && <p className="text-[11px] text-slate-400">{helpText}</p>}
    </div>
  );
}

export default ExpressionEditor;
