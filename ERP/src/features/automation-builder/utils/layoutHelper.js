/**
 * Clean Flowchart & Tree Auto-Layout Utility for Automation Studio
 *
 * Implements deterministic top-to-bottom (TB) hierarchical auto-layout:
 * - Snap-to-grid alignment (20px standard grid)
 * - Condition nodes (If/Else) branch symmetrically: False to left (-X), True to right (+X)
 * - Sequential single-child nodes stay vertically aligned on the same X center (0 jog)
 * - Join nodes (merging branches) center between upstream branches
 * - Automatic overlap resolution between sibling nodes at the same vertical rank
 * - Zero external dependencies (runs entirely in browser or Node.js)
 */

export const LAYOUT_DEFAULTS = {
  NODE_WIDTH: 280,
  NODE_HEIGHT: 120,
  RANK_SEP: 100, // vertical distance between ranks
  NODE_SEP: 100, // horizontal distance between sibling nodes
  GRID_SIZE: 20,
  START_X: 360,
  START_Y: 80,
};

export function getLayoutedElements(nodes = [], edges = [], options = {}) {
  if (!nodes || nodes.length === 0) {
    return { nodes: [], edges: edges || [] };
  }

  const config = { ...LAYOUT_DEFAULTS, ...options };
  const { NODE_WIDTH, NODE_HEIGHT, RANK_SEP, NODE_SEP, GRID_SIZE, START_X, START_Y } = config;

  const snap = (val) => Math.round(val / GRID_SIZE) * GRID_SIZE;

  // Index nodes
  const nodeMap = new Map();
  nodes.forEach((n) => nodeMap.set(n.id, n));

  // Build adjacency
  const inEdges = new Map();
  const outEdges = new Map();

  nodes.forEach((n) => {
    inEdges.set(n.id, []);
    outEdges.set(n.id, []);
  });

  (edges || []).forEach((e) => {
    if (inEdges.has(e.target)) inEdges.get(e.target).push(e);
    if (outEdges.has(e.source)) outEdges.get(e.source).push(e);
  });

  // Calculate ranks (depth from roots using longest path to prevent edges pointing backwards)
  const ranks = new Map();
  const roots = nodes.filter((n) => (inEdges.get(n.id) || []).length === 0);

  // If no root found (e.g. cycle), fallback to first node
  const effectiveRoots = roots.length > 0 ? roots : [nodes[0]];

  effectiveRoots.forEach((root) => ranks.set(root.id, 0));

  // Relax ranks up to nodes.length times to establish DAG rank depth
  for (let iter = 0; iter < nodes.length; iter++) {
    let changed = false;
    (edges || []).forEach((e) => {
      const srcRank = ranks.get(e.source);
      if (srcRank !== undefined) {
        const currentTargetRank = ranks.get(e.target) ?? -1;
        if (srcRank + 1 > currentTargetRank) {
          ranks.set(e.target, srcRank + 1);
          changed = true;
        }
      }
    });
    if (!changed) break;
  }

  // Ensure every node has a rank
  nodes.forEach((n) => {
    if (!ranks.has(n.id)) {
      ranks.set(n.id, 0);
    }
  });

  // Step 1: Assign initial X coordinates hierarchically
  const xPositions = new Map();
  const visited = new Set();

  effectiveRoots.forEach((root, rootIdx) => {
    const rootX = START_X + rootIdx * (NODE_WIDTH + NODE_SEP * 3);
    xPositions.set(root.id, rootX);
  });

  // Traverse down and propagate X positions
  const queue = [...effectiveRoots.map((r) => r.id)];

  while (queue.length > 0) {
    const currentId = queue.shift();
    if (visited.has(currentId)) continue;
    visited.add(currentId);

    const currentNode = nodeMap.get(currentId);
    const currentX = xPositions.get(currentId) ?? START_X;
    const outgoing = outEdges.get(currentId) || [];
    const isConditionNode = currentNode?.data?.nodeType === 'condition:if';

    if (isConditionNode) {
      // Split branches: false to left, true to right
      const branchOffset = NODE_WIDTH + NODE_SEP;
      outgoing.forEach((e) => {
        const port = e.sourceHandle || e.data?.sourcePort;
        const targetId = e.target;
        if (!xPositions.has(targetId)) {
          if (port === 'false') {
            xPositions.set(targetId, currentX - branchOffset);
          } else if (port === 'true') {
            xPositions.set(targetId, currentX + branchOffset);
          } else {
            xPositions.set(targetId, currentX);
          }
        }
        if (!visited.has(targetId)) queue.push(targetId);
      });
    } else if (outgoing.length === 1) {
      // Single child -> align directly on the same vertical axis
      const targetId = outgoing[0].target;
      if (!xPositions.has(targetId)) {
        xPositions.set(targetId, currentX);
      }
      if (!visited.has(targetId)) queue.push(targetId);
    } else if (outgoing.length > 1) {
      // Multiple children -> spread horizontally centered around parent
      const totalWidth = (outgoing.length - 1) * (NODE_WIDTH + NODE_SEP);
      const startBranchX = currentX - totalWidth / 2;
      outgoing.forEach((e, idx) => {
        const targetId = e.target;
        if (!xPositions.has(targetId)) {
          xPositions.set(targetId, startBranchX + idx * (NODE_WIDTH + NODE_SEP));
        }
        if (!visited.has(targetId)) queue.push(targetId);
      });
    }
  }

  // Centering Join Nodes:
  // If a node has multiple incoming edges, center it between its parent positions
  nodes.forEach((n) => {
    const incoming = inEdges.get(n.id) || [];
    if (incoming.length > 1) {
      const parentXs = incoming
        .map((e) => xPositions.get(e.source))
        .filter((x) => x !== undefined);
      if (parentXs.length > 0) {
        const minX = Math.min(...parentXs);
        const maxX = Math.max(...parentXs);
        xPositions.set(n.id, (minX + maxX) / 2);
      }
    }
  });

  // Step 2: Group nodes by rank and resolve horizontal overlaps
  const rankGroups = new Map();
  nodes.forEach((n) => {
    const r = ranks.get(n.id) || 0;
    if (!rankGroups.has(r)) rankGroups.set(r, []);
    rankGroups.get(r).push(n);
  });

  const sortedRanks = Array.from(rankGroups.keys()).sort((a, b) => a - b);

  sortedRanks.forEach((r) => {
    const group = rankGroups.get(r);
    // Sort nodes by currently assigned X
    group.sort((a, b) => (xPositions.get(a.id) ?? 0) - (xPositions.get(b.id) ?? 0));

    // Resolve overlaps: ensure distance >= (NODE_WIDTH + NODE_SEP)
    const minDistance = NODE_WIDTH + NODE_SEP;
    for (let i = 1; i < group.length; i++) {
      const prev = group[i - 1];
      const curr = group[i];
      const prevX = xPositions.get(prev.id);
      const currX = xPositions.get(curr.id);

      if (currX < prevX + minDistance) {
        xPositions.set(curr.id, prevX + minDistance);
      }
    }
  });

  // Step 3: Compute final positions snapped to grid
  const layoutedNodes = nodes.map((node) => {
    const r = ranks.get(node.id) || 0;
    const rawX = xPositions.get(node.id) ?? START_X;
    const rawY = START_Y + r * (NODE_HEIGHT + RANK_SEP);

    return {
      ...node,
      position: {
        x: snap(rawX),
        y: snap(rawY),
      },
    };
  });

  return {
    nodes: layoutedNodes,
    edges,
  };
}

export default getLayoutedElements;
