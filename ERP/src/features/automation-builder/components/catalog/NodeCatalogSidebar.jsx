import React, { useState, useMemo } from 'react';
import {
  Search,
  ChevronDown,
  ChevronRight,
  Plus,
  GripVertical,
  PanelLeftClose,
  PanelLeftOpen,
} from 'lucide-react';
import {
  NODE_REGISTRY,
  getAllCategories,
  getNodesByCategory,
} from '../../registry/nodeRegistry.js';
import { CATEGORY_METADATA } from '../../constants/nodeTypes.js';

export function NodeCatalogSidebar({ onAddNode, isOpen, onToggle }) {
  const [searchQuery, setSearchQuery] = useState('');
  const [expandedCategories, setExpandedCategories] = useState(
    getAllCategories().reduce((acc, cat) => ({ ...acc, [cat]: true }), {})
  );

  const toggleCategory = (cat) => {
    setExpandedCategories((prev) => ({ ...prev, [cat]: !prev[cat] }));
  };

  const filteredNodes = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    if (!query) return null;

    return Object.values(NODE_REGISTRY).filter(
      (node) =>
        node.label.toLowerCase().includes(query) ||
        node.description.toLowerCase().includes(query) ||
        node.category.toLowerCase().includes(query)
    );
  }, [searchQuery]);

  const onDragStart = (event, nodeType) => {
    event.dataTransfer.setData('application/automation-node', nodeType);
    event.dataTransfer.effectAllowed = 'move';
  };

  if (!isOpen) {
    return (
      <button
        onClick={onToggle}
        className="absolute top-4 left-4 z-10 p-2.5 bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-xl shadow-md hover:bg-slate-50 dark:hover:bg-slate-850 text-slate-600 dark:text-slate-300 transition-colors"
        title="Open Node Catalog"
      >
        <PanelLeftOpen className="w-5 h-5" />
      </button>
    );
  }

  return (
    <aside className="w-72 h-full bg-white dark:bg-slate-900 border-r border-slate-200 dark:border-slate-800 flex flex-col shrink-0 shadow-sm z-10">
      {/* Header */}
      <div className="p-4 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between">
        <div>
          <h3 className="font-semibold text-sm text-slate-800 dark:text-slate-100">Node Catalog</h3>
          <p className="text-xs text-slate-400">Drag or click to add</p>
        </div>
        <button
          onClick={onToggle}
          className="p-1.5 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800"
          title="Collapse Palette"
        >
          <PanelLeftClose className="w-4 h-4" />
        </button>
      </div>

      {/* Search Input */}
      <div className="p-3 border-b border-slate-100 dark:border-slate-800">
        <div className="relative">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
          <input
            type="text"
            placeholder="Search triggers & actions..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            className="w-full pl-9 pr-3 py-1.5 text-xs bg-slate-50 dark:bg-slate-800/60 border border-slate-200 dark:border-slate-700 rounded-lg text-slate-800 dark:text-slate-200 placeholder:text-slate-400 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
        </div>
      </div>

      {/* Categories & Node Cards */}
      <div className="flex-1 overflow-y-auto p-3 space-y-4">
        {filteredNodes ? (
          <div className="space-y-2">
            <span className="text-[11px] font-medium text-slate-400 px-1">
              Search Results ({filteredNodes.length})
            </span>
            {filteredNodes.map((node) => (
              <NodeCard
                key={node.type}
                node={node}
                onDragStart={onDragStart}
                onAdd={() => onAddNode(node.type)}
              />
            ))}
          </div>
        ) : (
          getAllCategories().map((catKey) => {
            const catMeta = CATEGORY_METADATA[catKey] || {};
            const nodesInCat = getNodesByCategory(catKey);
            const isExpanded = expandedCategories[catKey] ?? true;

            return (
              <div key={catKey} className="space-y-1.5">
                <button
                  onClick={() => toggleCategory(catKey)}
                  className="w-full flex items-center justify-between px-2 py-1 text-xs font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wider hover:text-slate-700 dark:hover:text-slate-200"
                >
                  <span className="flex items-center gap-1.5">
                    {catMeta.label} ({nodesInCat.length})
                  </span>
                  {isExpanded ? (
                    <ChevronDown className="w-3.5 h-3.5" />
                  ) : (
                    <ChevronRight className="w-3.5 h-3.5" />
                  )}
                </button>

                {isExpanded && (
                  <div className="space-y-1.5 pt-0.5">
                    {nodesInCat.map((node) => (
                      <NodeCard
                        key={node.type}
                        node={node}
                        onDragStart={onDragStart}
                        onAdd={() => onAddNode(node.type)}
                      />
                    ))}
                  </div>
                )}
              </div>
            );
          })
        )}
      </div>
    </aside>
  );
}

function NodeCard({ node, onDragStart, onAdd }) {
  const IconComp = node.icon || Plus;
  const catMeta = CATEGORY_METADATA[node.category] || CATEGORY_METADATA.logic;

  return (
    <div
      draggable
      onDragStart={(e) => onDragStart(e, node.type)}
      className="group flex items-center justify-between p-2.5 bg-white dark:bg-slate-850 border border-slate-200/80 dark:border-slate-800 rounded-xl hover:border-indigo-400 dark:hover:border-indigo-500 shadow-xs hover:shadow-sm cursor-grab active:cursor-grabbing transition-colors"
    >
      <div className="flex items-center gap-2.5 min-w-0">
        <GripVertical className="w-3.5 h-3.5 text-slate-300 dark:text-slate-600 group-hover:text-slate-400 shrink-0" />
        <div className={`p-1.5 rounded-lg border ${catMeta.badgeClass} shrink-0`}>
          <IconComp className="w-3.5 h-3.5" />
        </div>
        <div className="min-w-0">
          <p className="text-xs font-medium text-slate-700 dark:text-slate-200 truncate">
            {node.label}
          </p>
          <p className="text-[10px] text-slate-400 truncate max-w-[140px]">
            {node.description}
          </p>
        </div>
      </div>
      <button
        onClick={onAdd}
        title="Add to Canvas"
        className="p-1 text-slate-400 hover:text-indigo-600 dark:hover:text-indigo-400 rounded-md hover:bg-indigo-50 dark:hover:bg-indigo-950/50 opacity-0 group-hover:opacity-100 transition-opacity"
      >
        <Plus className="w-3.5 h-3.5" />
      </button>
    </div>
  );
}

export default NodeCatalogSidebar;
