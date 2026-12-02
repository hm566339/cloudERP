import React, { useState, useEffect, useRef } from 'react';
import {
  X,
  Trash2,
  Copy,
  Check,
  Sliders,
  AlertCircle,
  Plus,
} from 'lucide-react';
import { getNodeMetadata } from '../../registry/nodeRegistry.js';
import ExpressionEditor from './ExpressionEditor.jsx';
import CustomSelect from '../../../../components/common/CustomSelect.jsx';
import {
  objectToKeyValueRows,
  keyValueRowsToObject,
  updateKeyValueRow,
  removeKeyValueRow,
  addKeyValueRow,
} from '../../utils/keyValueRows.js';

export function NodeInspector({
  selectedNode,
  nodes = [],
  edges = [],
  onUpdateNode,
  onDeleteNode,
  onClose,
}) {
  const [copiedId, setCopiedId] = useState(false);

  if (!selectedNode) {
    return (
      <aside className="w-80 h-full bg-white dark:bg-slate-900 border-l border-slate-200 dark:border-slate-800 p-6 flex flex-col items-center justify-center text-center text-slate-400">
        <Sliders className="w-8 h-8 mb-2 text-slate-300 dark:text-slate-700" />
        <h4 className="text-sm font-medium text-slate-600 dark:text-slate-300">No Node Selected</h4>
        <p className="text-xs mt-1">Click a node on the canvas to configure its settings and parameters.</p>
      </aside>
    );
  }

  const { id, data } = selectedNode;
  const nodeType = data?.nodeType;
  const meta = getNodeMetadata(nodeType);
  const config = data?.configuration || {};
  const label = data?.label || meta?.label || id;

  const handleLabelChange = (newLabel) => {
    onUpdateNode(id, {
      ...data,
      label: newLabel,
    });
  };

  const handleConfigChange = (key, value) => {
    onUpdateNode(id, {
      ...data,
      configuration: {
        ...config,
        [key]: value,
      },
    });
  };

  const copyNodeId = () => {
    navigator.clipboard.writeText(id);
    setCopiedId(true);
    setTimeout(() => setCopiedId(false), 2000);
  };

  const IconComp = meta?.icon || AlertCircle;

  return (
    <aside className="w-84 h-full bg-white dark:bg-slate-900 border-l border-slate-200 dark:border-slate-800 flex flex-col shrink-0 shadow-sm z-10">
      {/* Header */}
      <div className="p-4 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between">
        <div className="flex items-center gap-2.5 min-w-0">
          <div className="p-2 rounded-lg bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400 border border-indigo-200 dark:border-indigo-800">
            <IconComp className="w-4 h-4" />
          </div>
          <div className="min-w-0">
            <input
              type="text"
              value={label}
              onChange={(e) => handleLabelChange(e.target.value)}
              className="text-xs font-semibold text-slate-800 dark:text-slate-100 bg-transparent border-b border-transparent hover:border-slate-300 focus:border-indigo-500 focus:outline-none w-full truncate"
              title="Click to rename node"
            />
            <div className="flex items-center gap-1.5 mt-0.5">
              <span className="text-[10px] font-mono text-slate-400 truncate max-w-[120px]">
                {id}
              </span>
              <button
                onClick={copyNodeId}
                className="text-slate-400 hover:text-slate-600 dark:hover:text-slate-300"
                title="Copy Node ID"
              >
                {copiedId ? <Check className="w-3 h-3 text-emerald-500" /> : <Copy className="w-3 h-3" />}
              </button>
            </div>
          </div>
        </div>

        <button
          onClick={onClose}
          className="p-1.5 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      {/* Schema-Driven Config Form */}
      <div className="flex-1 overflow-y-auto p-4 space-y-4">
        {meta?.description && (
          <p className="text-xs text-slate-500 dark:text-slate-400 bg-slate-50 dark:bg-slate-850 p-2.5 rounded-lg border border-slate-200/60 dark:border-slate-800">
            {meta.description}
          </p>
        )}

        {meta?.schema && meta.schema.length > 0 ? (
          meta.schema.map((field) => (
            <FormFieldRenderer
              key={field.name}
              field={field}
              value={config[field.name]}
              onChange={(val) => handleConfigChange(field.name, val)}
              nodes={nodes}
              edges={edges}
              currentNodeId={id}
            />
          ))
        ) : (
          <p className="text-xs text-slate-400 italic">No additional configuration required.</p>
        )}
      </div>

      {/* Footer Actions */}
      <div className="p-4 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between">
        <button
          onClick={() => onDeleteNode(id)}
          className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-rose-600 hover:text-rose-700 hover:bg-rose-50 dark:hover:bg-rose-950/40 rounded-lg transition-colors"
        >
          <Trash2 className="w-3.5 h-3.5" /> Delete Node
        </button>
      </div>
    </aside>
  );
}

/**
 * Renders individual input fields dynamically based on field.type
 */
function FormFieldRenderer({ field, value, onChange, nodes, edges, currentNodeId }) {
  const { name, label, type, placeholder, helpText, options, defaultValue, disabled, searchable } = field;
  const currentValue = value !== undefined ? value : defaultValue ?? '';

  switch (type) {
    case 'text':
      return (
        <div className="space-y-1">
          <label className="text-xs font-medium text-slate-700 dark:text-slate-300">{label}</label>
          <input
            type="text"
            value={currentValue}
            onChange={(e) => onChange(e.target.value)}
            placeholder={placeholder}
            className="w-full px-3 py-1.5 text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 placeholder:text-slate-400 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
          {helpText && <p className="text-[11px] text-slate-400">{helpText}</p>}
        </div>
      );

    case 'number':
      return (
        <div className="space-y-1">
          <label className="text-xs font-medium text-slate-700 dark:text-slate-300">{label}</label>
          <input
            type="number"
            value={currentValue}
            onChange={(e) => onChange(Number(e.target.value))}
            placeholder={placeholder}
            className="w-full px-3 py-1.5 text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 placeholder:text-slate-400 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
          {helpText && <p className="text-[11px] text-slate-400">{helpText}</p>}
        </div>
      );

    case 'select':
      return (
        <div className="space-y-1">
          <label className="text-xs font-medium text-slate-700 dark:text-slate-300">{label}</label>
          <CustomSelect
            value={currentValue}
            onChange={(e) => onChange(e.target.value)}
            options={options || []}
            placeholder={placeholder || 'Select an option'}
            disabled={Boolean(disabled)}
            searchable={searchable ?? ((options?.length || 0) > 8)}
            buttonClassName="w-full h-8 px-3 text-xs rounded-lg bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700"
            aria-label={label || name}
          />
          {helpText && <p className="text-[11px] text-slate-400">{helpText}</p>}
        </div>
      );

    case 'boolean':
      return (
        <div className="flex items-center justify-between py-1">
          <div>
            <label className="text-xs font-medium text-slate-700 dark:text-slate-300">{label}</label>
            {helpText && <p className="text-[11px] text-slate-400">{helpText}</p>}
          </div>
          <input
            type="checkbox"
            checked={Boolean(currentValue)}
            onChange={(e) => onChange(e.target.checked)}
            className="w-4 h-4 text-indigo-600 rounded border-slate-300 focus:ring-indigo-500 cursor-pointer"
          />
        </div>
      );

    case 'textarea':
      return (
        <div className="space-y-1">
          <label className="text-xs font-medium text-slate-700 dark:text-slate-300">{label}</label>
          <textarea
            rows={4}
            value={currentValue}
            onChange={(e) => onChange(e.target.value)}
            placeholder={placeholder}
            className="w-full p-2.5 text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 placeholder:text-slate-400 focus:outline-none focus:ring-1 focus:ring-indigo-500 font-sans"
          />
          {helpText && <p className="text-[11px] text-slate-400">{helpText}</p>}
        </div>
      );

    case 'expression':
      return (
        <ExpressionEditor
          label={label}
          value={currentValue}
          onChange={onChange}
          nodes={nodes}
          edges={edges}
          currentNodeId={currentNodeId}
          placeholder={placeholder}
          helpText={helpText}
        />
      );

    case 'keyvalue':
      return (
        <KeyValueEditor
          nodeId={currentNodeId}
          fieldName={name}
          label={label}
          value={currentValue}
          onChange={onChange}
          helpText={helpText}
        />
      );

    case 'json':
      return (
        <div className="space-y-1">
          <label className="text-xs font-medium text-slate-700 dark:text-slate-300">{label}</label>
          <textarea
            rows={5}
            value={typeof currentValue === 'object' ? JSON.stringify(currentValue, null, 2) : currentValue}
            onChange={(e) => {
              try {
                onChange(JSON.parse(e.target.value));
              } catch {
                onChange(e.target.value);
              }
            }}
            placeholder={placeholder || '{\n  "key": "value"\n}'}
            className="w-full p-2.5 font-mono text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
          {helpText && <p className="text-[11px] text-slate-400">{helpText}</p>}
        </div>
      );

    default:
      return null;
  }
}

/**
 * Key-Value editor component for headers, query params, and variables.
 * Maintains stable row IDs internally so clearing/editing a key does not unmount or remove the row.
 */
function KeyValueEditor({ nodeId, fieldName, label, value = {}, onChange, helpText }) {
  const [rows, setRows] = useState(() => objectToKeyValueRows(value));
  const lastEmittedJsonRef = useRef(JSON.stringify(value || {}));
  const contextKeyRef = useRef(`${nodeId || ''}:${fieldName || ''}`);

  useEffect(() => {
    const nextContextKey = `${nodeId || ''}:${fieldName || ''}`;
    const incomingJson = JSON.stringify(value || {});

    if (contextKeyRef.current !== nextContextKey || incomingJson !== lastEmittedJsonRef.current) {
      contextKeyRef.current = nextContextKey;
      lastEmittedJsonRef.current = incomingJson;
      setRows(objectToKeyValueRows(value));
    }
  }, [nodeId, fieldName, value]);

  const commitRows = (nextRows) => {
    setRows(nextRows);
    const nextObject = keyValueRowsToObject(nextRows);
    lastEmittedJsonRef.current = JSON.stringify(nextObject);
    onChange(nextObject);
  };

  const updateKey = (rowId, newKey) => {
    commitRows(updateKeyValueRow(rows, rowId, { key: newKey }));
  };

  const updateVal = (rowId, val) => {
    commitRows(updateKeyValueRow(rows, rowId, { value: val }));
  };

  const removeRow = (rowId) => {
    commitRows(removeKeyValueRow(rows, rowId));
  };

  const addRow = () => {
    const newKey = `var_${Date.now().toString(36)}`;
    commitRows(addKeyValueRow(rows, newKey));
  };

  return (
    <div className="space-y-2">
      <div className="flex items-center justify-between">
        <label className="text-xs font-medium text-slate-700 dark:text-slate-300">{label}</label>
        <button
          type="button"
          onClick={addRow}
          className="text-[11px] text-indigo-600 hover:text-indigo-700 flex items-center gap-1 font-medium"
        >
          <Plus className="w-3 h-3" /> Add Pair
        </button>
      </div>

      <div className="space-y-1.5">
        {rows.map((row) => (
          <div key={row.rowId} className="flex items-center gap-1.5">
            <input
              type="text"
              value={row.key}
              placeholder="Key (e.g. taxAmount)"
              onChange={(e) => updateKey(row.rowId, e.target.value)}
              className={`w-1/2 px-2 py-1 text-xs bg-slate-50 dark:bg-slate-800 border rounded font-mono text-slate-800 dark:text-slate-200 ${
                row.key.trim() === ''
                  ? 'border-amber-400 dark:border-amber-600 focus:outline-none focus:ring-1 focus:ring-amber-500'
                  : 'border-slate-200 dark:border-slate-700 focus:outline-none focus:ring-1 focus:ring-indigo-500'
              }`}
            />
            <input
              type="text"
              value={row.value}
              placeholder="Value / {{ token }}"
              onChange={(e) => updateVal(row.rowId, e.target.value)}
              className="w-1/2 px-2 py-1 text-xs bg-slate-50 dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded font-mono text-slate-800 dark:text-slate-200 focus:outline-none focus:ring-1 focus:ring-indigo-500"
            />
            <button
              type="button"
              onClick={() => removeRow(row.rowId)}
              title="Remove variable"
              aria-label="Remove variable"
              className="p-1 text-slate-400 hover:text-rose-500 rounded"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          </div>
        ))}
      </div>

      {helpText && <p className="text-[11px] text-slate-400">{helpText}</p>}
    </div>
  );
}

export default NodeInspector;
