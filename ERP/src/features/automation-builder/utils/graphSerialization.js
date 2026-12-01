/**
 * @fileoverview Deterministic graph serialization and client-side DAG validation.
 * Converts between React Flow visual state and backend AutomationGraphDefinition JSON schema.
 */

/**
 * Deterministically serializes canvas nodes and edges to backend graph schema.
 */
export function serializeGraph(nodes = [], edges = [], settings = {}) {
  // 1. Clean and normalize nodes
  const cleanNodes = nodes.map((node) => {
    const { id, type, data, position } = node;
    const config = data?.configuration || {};
    const label = data?.label || config?.label || id;
    const nodeType = data?.nodeType || type;

    return {
      id: String(id).trim(),
      type: nodeType,
      version: data?.version || 1,
      label,
      configuration: config,
      position: {
        x: Math.round(position?.x || 0),
        y: Math.round(position?.y || 0),
      },
    };
  });

  // Sort nodes by ID for deterministic output
  cleanNodes.sort((a, b) => a.id.localeCompare(b.id));

  // 2. Clean and normalize edges
  const cleanEdges = edges.map((edge) => {
    return {
      id: edge.id || `e-${edge.source}-${edge.target}`,
      source: String(edge.source).trim(),
      target: String(edge.target).trim(),
      sourcePort: edge.sourceHandle || edge.sourcePort || 'default',
      targetPort: edge.targetHandle || edge.targetPort || 'default',
    };
  });

  // Sort edges by source then target
  cleanEdges.sort((a, b) => {
    const srcComp = a.source.localeCompare(b.source);
    if (srcComp !== 0) return srcComp;
    return a.target.localeCompare(b.target);
  });

  return {
    schemaVersion: '1.0',
    settings: {
      executionTimeoutSeconds: settings.executionTimeoutSeconds || 300,
      maxRetries: settings.maxRetries || 3,
      errorHandlingPolicy: settings.errorHandlingPolicy || 'STOP_ON_ERROR',
      ...settings,
    },
    nodes: cleanNodes,
    edges: cleanEdges,
  };
}

/**
 * Deserializes backend graph JSON into React Flow compatible nodes and edges.
 */
export function deserializeGraph(graphData) {
  let parsed = graphData;
  if (typeof graphData === 'string') {
    try {
      parsed = JSON.parse(graphData);
    } catch {
      parsed = { nodes: [], edges: [] };
    }
  }

  const rawNodes = parsed?.nodes || [];
  const rawEdges = parsed?.edges || [];
  const settings = parsed?.settings || {};

  const nodes = rawNodes.map((n) => {
    const resolvedNodeType = n.data?.nodeType || n.nodeType || n.type;
    const resolvedLabel = n.data?.label || n.label || n.id;
    const resolvedVersion = n.data?.version || n.version || 1;
    const resolvedConfig = n.data?.configuration || n.configuration || {};

    return {
      id: n.id,
      type: 'automationNode', // Uniform React Flow custom node type
      position: {
        x: n.position?.x ?? 100,
        y: n.position?.y ?? 100,
      },
      data: {
        id: n.id,
        nodeType: resolvedNodeType,
        label: resolvedLabel,
        version: resolvedVersion,
        configuration: resolvedConfig,
      },
    };
  });

  const edges = rawEdges.map((e) => {
    const sourcePort = e.sourcePort || e.sourceHandle || 'default';
    const targetPort = e.targetPort || e.targetHandle || 'default';

    return {
      id: e.id || `e-${e.source}-${e.target}-${sourcePort}`,
      source: e.source,
      target: e.target,
      sourceHandle: sourcePort,
      targetHandle: targetPort,
      type: 'customEdge',
      markerEnd: { type: 'arrowclosed', width: 16, height: 16 },
      data: {
        sourcePort,
      },
    };
  });

  return { nodes, edges, settings };
}

/**
 * Performs client-side DAG validation providing immediate visual feedback.
 */
export function validateClientGraph(nodes = [], edges = []) {
  const errors = [];
  const warnings = [];

  if (!nodes || nodes.length === 0) {
    errors.push('Workflow must contain at least one node.');
    return { isValid: false, errors, warnings };
  }

  const nodeMap = new Map();
  nodes.forEach((n) => nodeMap.set(n.id, n));

  // 1. Identify Triggers
  const triggers = nodes.filter((n) => {
    const type = (n.data?.nodeType || n.type || '').toLowerCase();
    return type.includes('trigger');
  });

  if (triggers.length === 0) {
    errors.push('Workflow must contain a Trigger node (e.g., Event, Webhook, Schedule).');
  } else if (triggers.length > 1) {
    errors.push(`Workflow has ${triggers.length} triggers. Only a single trigger entry point is supported.`);
  }

  // 2. Validate Edges
  const outgoing = new Map();
  const incoming = new Map();
  nodes.forEach((n) => {
    outgoing.set(n.id, []);
    incoming.set(n.id, []);
  });

  for (const edge of edges) {
    if (!nodeMap.has(edge.source)) {
      errors.push(`Edge references missing source node: "${edge.source}".`);
      continue;
    }
    if (!nodeMap.has(edge.target)) {
      errors.push(`Edge references missing target node: "${edge.target}".`);
      continue;
    }
    if (edge.source === edge.target) {
      errors.push(`Self-loop detected on node "${edge.source}". A node cannot connect to itself.`);
      continue;
    }

    outgoing.get(edge.source).push(edge);
    incoming.get(edge.target).push(edge);
  }

  // 3. Cycle Detection (DFS 3-color)
  // 0: Unvisited (White), 1: Visiting (Gray), 2: Visited (Black)
  const state = new Map();
  nodes.forEach((n) => state.set(n.id, 0));

  function hasCycle(nodeId, path) {
    state.set(nodeId, 1);
    path.push(nodeId);

    const neighbors = outgoing.get(nodeId) || [];
    for (const edge of neighbors) {
      const neighbor = edge.target;
      const neighborState = state.get(neighbor);

      if (neighborState === 1) {
        path.push(neighbor);
        return true;
      }
      if (neighborState === 0) {
        if (hasCycle(neighbor, path)) return true;
      }
    }

    state.set(nodeId, 2);
    path.pop();
    return false;
  }

  for (const node of nodes) {
    if (state.get(node.id) === 0) {
      const path = [];
      if (hasCycle(node.id, path)) {
        errors.push(`Directed cycle detected: ${path.join(' -> ')}. Graph must be strictly acyclic.`);
        break;
      }
    }
  }

  // 4. Reachability from Trigger
  if (triggers.length === 1) {
    const triggerId = triggers[0].id;
    const reachable = new Set();

    function traverse(current) {
      if (reachable.has(current)) return;
      reachable.add(current);
      const edgesFromNode = outgoing.get(current) || [];
      for (const e of edgesFromNode) {
        traverse(e.target);
      }
    }

    traverse(triggerId);

    nodes.forEach((n) => {
      if (!reachable.has(n.id)) {
        warnings.push(`Node "${n.data?.label || n.id}" is unreachable from trigger.`);
      }
    });
  }

  return {
    isValid: errors.length === 0,
    errors,
    warnings,
  };
}

const TRIGGER_NODE_TO_BACKEND_TYPE = {
  'trigger:event': 'ERP_EVENT',
  'trigger:webhook': 'WEBHOOK',
  'trigger:schedule': 'SCHEDULE',
  'trigger:manual': 'MANUAL',
};

/**
 * Extracts backend triggerType and serialized triggerConfig JSON from the canvas trigger node.
 */
export function extractTriggerMetadata(nodes = [], fallbackTriggerType = 'MANUAL') {
  const triggerNode = nodes.find((n) => {
    const type = String(n?.data?.nodeType || n?.type || '').toLowerCase();
    return type.startsWith('trigger');
  });

  if (!triggerNode) {
    return {
      triggerType: fallbackTriggerType || 'MANUAL',
      triggerConfig: null,
    };
  }

  const nodeType = String(triggerNode.data?.nodeType || triggerNode.type || '').toLowerCase();
  const triggerType = TRIGGER_NODE_TO_BACKEND_TYPE[nodeType] || fallbackTriggerType || 'MANUAL';
  const config = triggerNode.data?.configuration || {};

  return {
    triggerType,
    triggerConfig: JSON.stringify(config),
  };
}
