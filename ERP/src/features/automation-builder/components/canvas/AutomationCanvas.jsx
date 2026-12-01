import React, { useMemo, useCallback } from 'react';
import {
  ReactFlow,
  Background,
  Controls,
  MiniMap,
  addEdge,
  useReactFlow,
  MarkerType,
} from '@xyflow/react';
import '@xyflow/react/dist/style.css';

import CustomAutomationNode from './CustomAutomationNode.jsx';
import CustomEdge from './CustomEdge.jsx';
import { getNodeMetadata } from '../../registry/nodeRegistry.js';

export function AutomationCanvas({
  nodes,
  edges,
  onNodesChange,
  onEdgesChange,
  setEdges,
  setNodes,
  onNodeSelect,
  onPaneClick,
  onGraphMutate,
}) {
  const nodeTypes = useMemo(() => ({ automationNode: CustomAutomationNode }), []);
  const edgeTypes = useMemo(() => ({ customEdge: CustomEdge }), []);

  const defaultEdgeOptions = useMemo(
    () => ({
      type: 'customEdge',
      markerEnd: {
        type: MarkerType.ArrowClosed,
        width: 16,
        height: 16,
      },
    }),
    []
  );

  // Connection validation
  const isValidConnection = useCallback(
    (connection) => {
      // 1. Prevent self-connection
      if (connection.source === connection.target) return false;

      // 2. Prevent connecting TO a trigger node
      const targetNode = nodes.find((n) => n.id === connection.target);
      if (targetNode) {
        const meta = getNodeMetadata(targetNode.data?.nodeType);
        if (meta?.isTrigger) return false;
      }

      // 3. Prevent duplicate identical edge
      const duplicate = edges.some(
        (e) =>
          e.source === connection.source &&
          e.target === connection.target &&
          e.sourceHandle === connection.sourceHandle
      );
      if (duplicate) return false;

      return true;
    },
    [nodes, edges]
  );

  const onConnect = useCallback(
    (params) => {
      const sourcePort = params.sourceHandle || 'default';
      const newEdge = {
        ...params,
        id: `e-${params.source}-${params.target}-${sourcePort}`,
        type: 'customEdge',
        markerEnd: { type: MarkerType.ArrowClosed, width: 16, height: 16 },
        data: { sourcePort },
      };
      setEdges((eds) => addEdge(newEdge, eds));
      if (onGraphMutate) onGraphMutate();

      // Auto-Straighten: If connecting sequentially from a default bottom port,
      // and target node is roughly aligned (within 80px), snap target to source X for a clean vertical line.
      if (sourcePort === 'default') {
        const sourceNode = nodes.find((n) => n.id === params.source);
        const targetNode = nodes.find((n) => n.id === params.target);
        if (sourceNode && targetNode) {
          const diffX = Math.abs(sourceNode.position.x - targetNode.position.x);
          if (diffX > 0 && diffX <= 80) {
            setNodes((nds) =>
              nds.map((n) =>
                n.id === targetNode.id
                  ? { ...n, position: { ...n.position, x: sourceNode.position.x } }
                  : n
              )
            );
          }
        }
      }
    },
    [setEdges, nodes, setNodes, onGraphMutate]
  );

  // Drop node from catalog onto canvas
  const onDragOver = useCallback((event) => {
    event.preventDefault();
    event.dataTransfer.dropEffect = 'move';
  }, []);

  const { screenToFlowPosition } = useReactFlow();

  const onDrop = useCallback(
    (event) => {
      event.preventDefault();
      const nodeType = event.dataTransfer.getData('application/automation-node');
      if (!nodeType) return;

      const meta = getNodeMetadata(nodeType);
      if (!meta) return;

      const rawPosition = screenToFlowPosition({
        x: event.clientX,
        y: event.clientY,
      });

      // Snap drop position to 20px grid
      const position = {
        x: Math.round(rawPosition.x / 20) * 20,
        y: Math.round(rawPosition.y / 20) * 20,
      };

      const newNodeId = `node_${Date.now().toString(36)}`;
      const newNode = {
        id: newNodeId,
        type: 'automationNode',
        position,
        data: {
          id: newNodeId,
          nodeType: meta.type,
          label: meta.label,
          version: 1,
          configuration: { ...(meta.defaultConfig || {}) },
        },
      };

      setNodes((nds) => nds.concat(newNode));
      if (onGraphMutate) onGraphMutate();
      if (onNodeSelect) onNodeSelect(newNode);
    },
    [screenToFlowPosition, setNodes, onNodeSelect, onGraphMutate]
  );

  return (
    <div className="w-full h-full relative bg-slate-50 dark:bg-slate-950">
      <ReactFlow
        nodes={nodes}
        edges={edges}
        onNodesChange={onNodesChange}
        onEdgesChange={onEdgesChange}
        onConnect={onConnect}
        isValidConnection={isValidConnection}
        nodeTypes={nodeTypes}
        edgeTypes={edgeTypes}
        defaultEdgeOptions={defaultEdgeOptions}
        connectionLineType="smoothstep"
        snapToGrid={true}
        snapGrid={[20, 20]}
        onNodeClick={(_, node) => onNodeSelect && onNodeSelect(node)}
        onPaneClick={onPaneClick}
        onDragOver={onDragOver}
        onDrop={onDrop}
        fitView
        deleteKeyCode={['Backspace', 'Delete']}
        className="automation-react-flow [&_.react-flow__pane]:!bg-transparent [&_.react-flow]:!bg-transparent"
        style={{ width: '100%', height: '100%', backgroundColor: 'transparent' }}
      >
        <Background variant="dots" gap={20} size={1.2} color="#94a3b8" />
        <Controls
          className="!bg-white dark:!bg-slate-900 !border-slate-200 dark:!border-slate-800 !shadow-lg !rounded-lg"
        />
        <MiniMap
          nodeColor={(n) => {
            const meta = getNodeMetadata(n.data?.nodeType);
            if (meta?.isTrigger) return '#10b981';
            if (meta?.category === 'logic') return '#f59e0b';
            if (meta?.category === 'connector') return '#a855f7';
            return '#6366f1';
          }}
          className="!bg-white dark:!bg-slate-900 !border-slate-200 dark:!border-slate-800 !shadow-lg !rounded-lg"
          maskColor="rgba(241, 245, 249, 0.6)"
        />
      </ReactFlow>
    </div>
  );
}

export default AutomationCanvas;
