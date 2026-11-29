/**
 * @fileoverview Expression parsing, variable extraction, and safe autocomplete helpers
 * for the visual expression editor.
 */

const FORBIDDEN_TOKENS = ['window', 'eval', 'Function', 'constructor', '__proto__', 'prototype', 'document', 'process'];

/**
 * Validates a condition or template string against syntax rules and disallowed tokens.
 */
export function validateExpressionString(expr) {
  if (!expr || typeof expr !== 'string') {
    return { isValid: true, error: null };
  }

  const trimmed = expr.trim();

  // Check for forbidden JavaScript runtime reflection tokens
  for (const token of FORBIDDEN_TOKENS) {
    if (trimmed.includes(token)) {
      return {
        isValid: false,
        error: `Security violation: "${token}" is forbidden in expressions.`,
      };
    }
  }

  // Check matching curly brackets for template strings
  let openBraces = 0;
  for (let i = 0; i < trimmed.length; i++) {
    if (trimmed[i] === '{' && trimmed[i + 1] === '{') {
      openBraces++;
      i++;
    } else if (trimmed[i] === '}' && trimmed[i + 1] === '}') {
      openBraces--;
      i++;
    }
  }

  if (openBraces !== 0) {
    return {
      isValid: false,
      error: 'Unbalanced template braces: check that all {{ tokens have matching }}.',
    };
  }

  // Check balanced parentheses in conditions
  let openParen = 0;
  for (const char of trimmed) {
    if (char === '(') openParen++;
    if (char === ')') openParen--;
    if (openParen < 0) {
      return { isValid: false, error: 'Unbalanced closing parenthesis detected.' };
    }
  }

  if (openParen !== 0) {
    return { isValid: false, error: 'Unbalanced opening parenthesis detected.' };
  }

  return { isValid: true, error: null };
}

/**
 * Extracts all upstream nodes and default available variables for a target node.
 */
export function getAvailableVariables(nodes = [], edges = [], targetNodeId = null) {
  const suggestions = [
    // Standard trigger variables
    { label: '$trigger.orderId', detail: 'Trigger: Order ID', type: 'string', value: '{{ $trigger.orderId }}' },
    { label: '$trigger.amount', detail: 'Trigger: Order Amount', type: 'number', value: '{{ $trigger.amount }}' },
    { label: '$trigger.status', detail: 'Trigger: Status', type: 'string', value: '{{ $trigger.status }}' },
    { label: '$trigger.customerEmail', detail: 'Trigger: Customer Email', type: 'string', value: '{{ $trigger.customerEmail }}' },
    { label: '$trigger.customerName', detail: 'Trigger: Customer Name', type: 'string', value: '{{ $trigger.customerName }}' },
    { label: '$trigger.sku', detail: 'Trigger: Product SKU', type: 'string', value: '{{ $trigger.sku }}' },
    { label: '$trigger.quantity', detail: 'Trigger: Quantity', type: 'number', value: '{{ $trigger.quantity }}' },
  ];

  if (!nodes || nodes.length === 0) return suggestions;

  // Build incoming edges map
  const incoming = new Map();
  nodes.forEach((n) => incoming.set(n.id, []));
  edges.forEach((e) => {
    if (incoming.has(e.target)) {
      incoming.get(e.target).push(e.source);
    }
  });

  // Collect all upstream ancestor IDs
  const upstreamIds = new Set();
  function collectAncestors(currentId) {
    const parents = incoming.get(currentId) || [];
    for (const p of parents) {
      if (!upstreamIds.has(p)) {
        upstreamIds.add(p);
        collectAncestors(p);
      }
    }
  }

  if (targetNodeId) {
    collectAncestors(targetNodeId);
  } else {
    // If no target specified, show all non-target nodes
    nodes.forEach((n) => upstreamIds.add(n.id));
  }

  // Create suggestions for each upstream node
  nodes.forEach((node) => {
    if (upstreamIds.has(node.id) && node.id !== targetNodeId) {
      const label = node.data?.label || node.id;
      suggestions.push({
        label: `$node['${node.id}'].output`,
        detail: `${label} (Complete Output)`,
        type: 'object',
        value: `{{ $node['${node.id}'] }}`,
      });
      suggestions.push({
        label: `$node['${node.id}'].status`,
        detail: `${label} (Step Status)`,
        type: 'string',
        value: `{{ $node['${node.id}'].status }}`,
      });
    }
  });

  return suggestions;
}
