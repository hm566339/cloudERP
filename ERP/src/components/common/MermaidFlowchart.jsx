import React, { useMemo, useState } from 'react';
import { Code2, GitBranch } from 'lucide-react';

function parseNodeToken(token) {
  const trimmed = String(token || '').trim();
  if (!trimmed) return null;

  // Match: ID(["label"]) | ID("label") | ID["label"] | ID{"label"} | ID
  const patterns = [
    { regex: /^([A-Za-z0-9_-]+)\s*\(\[([\s\S]*)\]\)$/, shape: 'pill' },
    { regex: /^([A-Za-z0-9_-]+)\s*\(([\s\S]*)\)$/, shape: 'pill' },
    { regex: /^([A-Za-z0-9_-]+)\s*\{([\s\S]*)\}$/, shape: 'diamond' },
    { regex: /^([A-Za-z0-9_-]+)\s*\[([\s\S]*)\]$/, shape: 'rect' },
  ];

  for (const { regex, shape } of patterns) {
    const m = trimmed.match(regex);
    if (m) {
      const id = m[1].trim();
      let label = m[2].trim();
      if ((label.startsWith('"') && label.endsWith('"')) || (label.startsWith("'") && label.endsWith("'"))) {
        label = label.slice(1, -1);
      }
      return { id, shape, label };
    }
  }

  const plain = trimmed.match(/^([A-Za-z0-9_-]+)$/);
  if (plain) {
    return { id: plain[1], shape: 'rect', label: null };
  }
  return null;
}

function wrapLines(text, maxChars = 22) {
  const words = String(text || '').split(/\s+/).filter(Boolean);
  if (words.length === 0) return [''];
  const lines = [];
  let current = '';
  for (const w of words) {
    if (!current) {
      current = w;
    } else if (current.length + 1 + w.length <= maxChars) {
      current += ` ${w}`;
    } else {
      lines.push(current);
      current = w;
    }
  }
  if (current) lines.push(current);
  return lines;
}

function parseMermaidFlowchart(source) {
  const rawLines = String(source || '').replace(/\r\n/g, '\n').split('\n');
  let direction = 'TD';
  const nodesMap = new Map();
  const edges = [];

  const ensureNode = (parsed) => {
    if (!parsed) return null;
    const existing = nodesMap.get(parsed.id);
    if (!existing) {
      nodesMap.set(parsed.id, {
        id: parsed.id,
        shape: parsed.shape || 'rect',
        label: parsed.label || parsed.id,
      });
    } else {
      if (parsed.label && existing.label === existing.id) {
        existing.label = parsed.label;
      }
      if (parsed.shape && parsed.label) {
        existing.shape = parsed.shape;
      }
    }
    return nodesMap.get(parsed.id);
  };

  for (const rawLine of rawLines) {
    const line = rawLine.trim();
    if (!line || line.startsWith('%%')) continue;

    const dirMatch = line.match(/^(?:flowchart|graph)\s+(TD|TB|LR|RL|BT)/i);
    if (dirMatch) {
      const d = dirMatch[1].toUpperCase();
      direction = d === 'LR' || d === 'RL' ? 'LR' : 'TD';
      continue;
    }

    // Match: LEFT -->|label| RIGHT   or   LEFT -- label --> RIGHT   or   LEFT --> RIGHT
    let m = line.match(/^(.+?)\s*(?:-->|-.->|==>)\s*\|([^|]+)\|\s*(.+)$/);
    if (m) {
      const from = ensureNode(parseNodeToken(m[1]));
      const to = ensureNode(parseNodeToken(m[3]));
      if (from && to) {
        edges.push({ from: from.id, to: to.id, label: m[2].trim().replace(/^["']|["']$/g, '') });
      }
      continue;
    }

    m = line.match(/^(.+?)\s+--\s+([^-][^>]*?)\s+-->\s+(.+)$/);
    if (m) {
      const from = ensureNode(parseNodeToken(m[1]));
      const to = ensureNode(parseNodeToken(m[3]));
      if (from && to) {
        edges.push({ from: from.id, to: to.id, label: m[2].trim().replace(/^["']|["']$/g, '') });
      }
      continue;
    }

    m = line.match(/^(.+?)\s*(?:-->|-.->|==>)\s*(.+)$/);
    if (m) {
      const from = ensureNode(parseNodeToken(m[1]));
      const to = ensureNode(parseNodeToken(m[2]));
      if (from && to) {
        edges.push({ from: from.id, to: to.id, label: '' });
      }
      continue;
    }

    // Standalone node declaration
    const single = parseNodeToken(line);
    if (single) ensureNode(single);
  }

  return { direction, nodes: Array.from(nodesMap.values()), edges };
}

function layoutFlowchart({ direction, nodes, edges }) {
  if (nodes.length === 0) return null;

  // Compute topological layers
  const inDegree = new Map();
  const adj = new Map();
  nodes.forEach((n) => {
    inDegree.set(n.id, 0);
    adj.set(n.id, []);
  });
  edges.forEach((e) => {
    if (adj.has(e.from) && inDegree.has(e.to)) {
      adj.get(e.from).push(e.to);
      inDegree.set(e.to, inDegree.get(e.to) + 1);
    }
  });

  const layerMap = new Map();
  nodes.forEach((n) => layerMap.set(n.id, 0));

  const queue = [];
  nodes.forEach((n) => {
    if (inDegree.get(n.id) === 0) queue.push(n.id);
  });
  if (queue.length === 0) queue.push(nodes[0].id);

  const visited = new Set();
  while (queue.length > 0) {
    const curr = queue.shift();
    if (visited.has(curr)) continue;
    visited.add(curr);
    const currLayer = layerMap.get(curr) || 0;
    for (const next of adj.get(curr) || []) {
      if ((layerMap.get(next) || 0) <= currLayer) {
        layerMap.set(next, currLayer + 1);
      }
      inDegree.set(next, (inDegree.get(next) || 1) - 1);
      if (inDegree.get(next) <= 0) {
        queue.push(next);
      }
    }
  }

  // Size each node
  const sizedNodes = nodes.map((n) => {
    const isDiamond = n.shape === 'diamond';
    const lines = wrapLines(n.label, isDiamond ? 17 : 24);
    const maxLineLen = Math.max(...lines.map((l) => l.length), 6);
    const textW = maxLineLen * 6.6;
    const textH = lines.length * 15;
    const width = isDiamond ? Math.max(150, textW + 76) : Math.max(150, textW + 34);
    const height = isDiamond ? Math.max(82, textH + 46) : Math.max(46, textH + 22);
    return {
      ...n,
      lines,
      width,
      height,
      layer: layerMap.get(n.id) || 0,
    };
  });

  // Group by layer
  const layers = new Map();
  sizedNodes.forEach((n) => {
    if (!layers.has(n.layer)) layers.set(n.layer, []);
    layers.get(n.layer).push(n);
  });
  const sortedLayerKeys = Array.from(layers.keys()).sort((a, b) => a - b);

  const pad = 28;
  const positioned = new Map();
  let totalW = 0;
  let totalH = 0;

  if (direction === 'TD') {
    const hGap = 32;
    const vGap = 62;
    const rowWidths = sortedLayerKeys.map((k) => {
      const row = layers.get(k);
      return row.reduce((acc, n) => acc + n.width, 0) + Math.max(0, row.length - 1) * hGap;
    });
    const maxRowW = Math.max(...rowWidths, 300);
    totalW = maxRowW + pad * 2;

    let y = pad;
    sortedLayerKeys.forEach((k, idx) => {
      const row = layers.get(k);
      const rowH = Math.max(...row.map((n) => n.height));
      const rowW = rowWidths[idx];
      let x = (totalW - rowW) / 2;
      row.forEach((n) => {
        positioned.set(n.id, {
          ...n,
          x,
          y: y + (rowH - n.height) / 2,
          cx: x + n.width / 2,
          cy: y + rowH / 2,
        });
        x += n.width + hGap;
      });
      y += rowH + vGap;
    });
    totalH = y - vGap + pad;
  } else {
    const hGap = 76;
    const vGap = 24;
    const colHeights = sortedLayerKeys.map((k) => {
      const col = layers.get(k);
      return col.reduce((acc, n) => acc + n.height, 0) + Math.max(0, col.length - 1) * vGap;
    });
    const maxColH = Math.max(...colHeights, 220);
    totalH = maxColH + pad * 2;

    let x = pad;
    sortedLayerKeys.forEach((k, idx) => {
      const col = layers.get(k);
      const colW = Math.max(...col.map((n) => n.width));
      const colH = colHeights[idx];
      let y = (totalH - colH) / 2;
      col.forEach((n) => {
        positioned.set(n.id, {
          ...n,
          x: x + (colW - n.width) / 2,
          y,
          cx: x + colW / 2,
          cy: y + n.height / 2,
        });
        y += n.height + vGap;
      });
      x += colW + hGap;
    });
    totalW = x - hGap + pad;
  }

  return {
    direction,
    width: Math.ceil(totalW),
    height: Math.ceil(totalH),
    nodes: Array.from(positioned.values()),
    positioned,
    edges,
  };
}

export default function MermaidFlowchart({ code }) {
  const [showSource, setShowSource] = useState(false);

  const layout = useMemo(() => {
    const parsed = parseMermaidFlowchart(code);
    return layoutFlowchart(parsed);
  }, [code]);

  if (!layout) {
    return (
      <pre className="p-3.5 rounded-xl bg-[var(--color-surface-2)] border border-[var(--color-border)] overflow-x-auto text-xs font-mono text-[var(--color-text-primary)] my-3">
        <code>{code}</code>
      </pre>
    );
  }

  return (
    <div className="my-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] overflow-hidden shadow-2xs">
      <div className="flex items-center justify-between px-3 py-1.5 bg-[var(--color-surface-2)] border-b border-[var(--color-border)]">
        <span className="inline-flex items-center gap-1.5 text-[10.5px] font-semibold text-[var(--color-text-secondary)]">
          <GitBranch size={12} className="text-[var(--color-primary)]" />
          Flowchart ({layout.direction === 'LR' ? 'Left to Right' : 'Top to Bottom'})
        </span>
        <button
          type="button"
          onClick={() => setShowSource((v) => !v)}
          className="inline-flex items-center gap-1 text-[10.5px] font-medium text-[var(--color-text-muted)] hover:text-[var(--color-text-primary)]"
        >
          <Code2 size={11} />
          {showSource ? 'Diagram' : 'Code'}
        </button>
      </div>

      {showSource ? (
        <pre className="p-3.5 overflow-x-auto max-w-full text-xs font-mono text-[var(--color-text-primary)] bg-[var(--color-surface-2)]/40">
          <code>{code}</code>
        </pre>
      ) : (
        <div className="w-full max-w-full overflow-x-auto p-3 bg-[var(--color-bg-base)]/35">
          <svg
            width={layout.width}
            height={layout.height}
            viewBox={`0 0 ${layout.width} ${layout.height}`}
            className="mx-auto block max-w-none shrink-0"
          >
            <defs>
              <marker
                id="erp-flow-arrow"
                viewBox="0 0 10 10"
                refX="8.5"
                refY="5"
                markerWidth="6.5"
                markerHeight="6.5"
                orient="auto-start-reverse"
              >
                <path d="M 0 1 L 10 5 L 0 9 z" fill="var(--color-primary)" />
              </marker>
            </defs>

            {/* Edges */}
            {layout.edges.map((edge, idx) => {
              const from = layout.positioned.get(edge.from);
              const to = layout.positioned.get(edge.to);
              if (!from || !to) return null;

              let x1, y1, x2, y2, pathD;
              if (layout.direction === 'TD') {
                x1 = from.cx;
                y1 = from.y + from.height;
                x2 = to.cx;
                y2 = to.y;
                const dy = Math.max(24, Math.abs(y2 - y1) * 0.45);
                pathD = `M ${x1} ${y1} C ${x1} ${y1 + dy}, ${x2} ${y2 - dy}, ${x2} ${y2}`;
              } else {
                x1 = from.x + from.width;
                y1 = from.cy;
                x2 = to.x;
                y2 = to.cy;
                const dx = Math.max(28, Math.abs(x2 - x1) * 0.45);
                pathD = `M ${x1} ${y1} C ${x1 + dx} ${y1}, ${x2 - dx} ${y2}, ${x2} ${y2}`;
              }

              const mx = (x1 + x2) / 2;
              const my = (y1 + y2) / 2;
              const labelW = edge.label ? Math.max(36, edge.label.length * 6.2 + 14) : 0;

              return (
                <g key={`edge-${idx}`}>
                  <path
                    d={pathD}
                    fill="none"
                    stroke="var(--color-primary)"
                    strokeWidth="1.6"
                    strokeOpacity="0.7"
                    markerEnd="url(#erp-flow-arrow)"
                  />
                  {edge.label && (
                    <g transform={`translate(${mx}, ${my})`}>
                      <rect
                        x={-labelW / 2}
                        y={-10}
                        width={labelW}
                        height={20}
                        rx="9"
                        fill="var(--color-surface)"
                        stroke="var(--color-border)"
                        strokeWidth="1"
                      />
                      <text
                        textAnchor="middle"
                        dominantBaseline="central"
                        fontSize="10"
                        fontWeight="600"
                        fill="var(--color-text-secondary)"
                      >
                        {edge.label}
                      </text>
                    </g>
                  )}
                </g>
              );
            })}

            {/* Nodes */}
            {layout.nodes.map((node) => {
              const isDiamond = node.shape === 'diamond';
              const isPill = node.shape === 'pill';
              const lineHeight = 14.5;
              const startY = node.cy - ((node.lines.length - 1) * lineHeight) / 2;

              return (
                <g key={node.id}>
                  {isDiamond ? (
                    <polygon
                      points={`${node.cx},${node.y} ${node.x + node.width},${node.cy} ${node.cx},${node.y + node.height} ${node.x},${node.cy}`}
                      fill="var(--color-primary-light)"
                      stroke="var(--color-primary)"
                      strokeWidth="1.6"
                    />
                  ) : (
                    <rect
                      x={node.x}
                      y={node.y}
                      width={node.width}
                      height={node.height}
                      rx={isPill ? Math.min(24, node.height / 2) : 10}
                      fill="var(--color-surface)"
                      stroke="var(--color-border)"
                      strokeWidth="1.5"
                    />
                  )}
                  {node.lines.map((lineText, lIdx) => (
                    <text
                      key={lIdx}
                      x={node.cx}
                      y={startY + lIdx * lineHeight}
                      textAnchor="middle"
                      dominantBaseline="central"
                      fontSize="11"
                      fontWeight={isDiamond ? '700' : '600'}
                      fill="var(--color-text-primary)"
                    >
                      {lineText}
                    </text>
                  ))}
                </g>
              );
            })}
          </svg>
        </div>
      )}
    </div>
  );
}
