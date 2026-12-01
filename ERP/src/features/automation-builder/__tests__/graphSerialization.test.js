import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import {
  serializeGraph,
  deserializeGraph,
  validateClientGraph,
  extractTriggerMetadata,
} from '../utils/graphSerialization.js';

describe('Graph Serialization & Client DAG Validation Test Suite', () => {
  it('1. Serializes canvas nodes and edges deterministically (sorted by ID)', () => {
    const rawNodes = [
      {
        id: 'node-z',
        type: 'automationNode',
        position: { x: 300.7, y: 150.2 },
        data: { nodeType: 'transform:set', label: 'Z Transform', configuration: { foo: 'bar' } },
      },
      {
        id: 'node-a',
        type: 'automationNode',
        position: { x: 50.1, y: 80.9 },
        data: { nodeType: 'trigger:event', label: 'A Trigger', configuration: {} },
      },
    ];

    const rawEdges = [
      { id: 'e2', source: 'node-z', target: 'node-final', sourceHandle: 'default' },
      { id: 'e1', source: 'node-a', target: 'node-z', sourceHandle: 'default' },
    ];

    const serialized = serializeGraph(rawNodes, rawEdges, { maxRetries: 5 });

    assert.equal(serialized.schemaVersion, '1.0');
    assert.equal(serialized.settings.maxRetries, 5);
    assert.equal(serialized.nodes.length, 2);

    // Verify deterministic alphabetical sorting by node ID
    assert.equal(serialized.nodes[0].id, 'node-a');
    assert.equal(serialized.nodes[1].id, 'node-z');
    assert.equal(serialized.nodes[0].position.x, 50);
    assert.equal(serialized.nodes[0].position.y, 81);

    // Verify edge sorting
    assert.equal(serialized.edges[0].source, 'node-a');
    assert.equal(serialized.edges[1].source, 'node-z');
  });

  it('2. Deserializes backend graph JSON into React Flow compatible nodes and edges', () => {
    const jsonGraph = {
      schemaVersion: '1.0',
      settings: { executionTimeoutSeconds: 120 },
      nodes: [
        {
          id: 't1',
          type: 'trigger:webhook',
          label: 'Webhook Trigger',
          position: { x: 100, y: 200 },
          configuration: { endpointPath: 'inbound-orders' },
        },
        {
          id: 'a1',
          type: 'transform:set',
          label: 'Set Status',
          position: { x: 100, y: 350 },
          configuration: { values: { status: 'PENDING' } },
        },
      ],
      edges: [
        { id: 'e-t1-a1', source: 't1', target: 'a1', sourcePort: 'default' },
      ],
    };

    const { nodes, edges, settings } = deserializeGraph(jsonGraph);

    assert.equal(nodes.length, 2);
    assert.equal(edges.length, 1);
    assert.equal(settings.executionTimeoutSeconds, 120);

    assert.equal(nodes[0].type, 'automationNode');
    assert.equal(nodes[0].data.nodeType, 'trigger:webhook');
    assert.equal(nodes[0].data.configuration.endpointPath, 'inbound-orders');

    assert.equal(edges[0].type, 'customEdge');
    assert.equal(edges[0].sourceHandle, 'default');
  });

  it('3. Validates graph with missing trigger and reports error', () => {
    const nodes = [
      { id: 'step-1', data: { nodeType: 'transform:set' } },
      { id: 'step-2', data: { nodeType: 'connector:http' } },
    ];
    const edges = [{ source: 'step-1', target: 'step-2' }];

    const result = validateClientGraph(nodes, edges);

    assert.equal(result.isValid, false);
    assert.ok(result.errors.some((e) => e.includes('must contain a Trigger node')));
  });

  it('4. Validates graph with multiple triggers and rejects', () => {
    const nodes = [
      { id: 't1', data: { nodeType: 'trigger:event' } },
      { id: 't2', data: { nodeType: 'trigger:webhook' } },
      { id: 's1', data: { nodeType: 'transform:set' } },
    ];
    const edges = [
      { source: 't1', target: 's1' },
      { source: 't2', target: 's1' },
    ];

    const result = validateClientGraph(nodes, edges);

    assert.equal(result.isValid, false);
    assert.ok(result.errors.some((e) => e.includes('Only a single trigger entry point is supported')));
  });

  it('5. Detects directed cycles using DFS 3-coloring', () => {
    // t1 -> A -> B -> C -> A (cycle)
    const nodes = [
      { id: 't1', data: { nodeType: 'trigger:event' } },
      { id: 'nodeA', data: { nodeType: 'transform:set' } },
      { id: 'nodeB', data: { nodeType: 'transform:set' } },
      { id: 'nodeC', data: { nodeType: 'transform:set' } },
    ];

    const edges = [
      { source: 't1', target: 'nodeA' },
      { source: 'nodeA', target: 'nodeB' },
      { source: 'nodeB', target: 'nodeC' },
      { source: 'nodeC', target: 'nodeA' }, // Back-edge!
    ];

    const result = validateClientGraph(nodes, edges);

    assert.equal(result.isValid, false);
    assert.ok(result.errors.some((e) => e.includes('Directed cycle detected')));
  });

  it('6. Rejects self-loops (node connecting to itself)', () => {
    const nodes = [
      { id: 't1', data: { nodeType: 'trigger:event' } },
      { id: 'step1', data: { nodeType: 'transform:set' } },
    ];
    const edges = [
      { source: 't1', target: 'step1' },
      { source: 'step1', target: 'step1' }, // Self-loop!
    ];

    const result = validateClientGraph(nodes, edges);

    assert.equal(result.isValid, false);
    assert.ok(result.errors.some((e) => e.includes('Self-loop detected')));
  });

  it('7. Warns on orphan / unreachable nodes', () => {
    const nodes = [
      { id: 't1', data: { nodeType: 'trigger:event', label: 'Start' } },
      { id: 'connected', data: { nodeType: 'transform:set', label: 'Connected Step' } },
      { id: 'orphan', data: { nodeType: 'transform:set', label: 'Disconnected Step' } },
    ];
    const edges = [{ source: 't1', target: 'connected' }];

    const result = validateClientGraph(nodes, edges);

    assert.equal(result.isValid, true, 'Warnings do not block validity');
    assert.ok(result.warnings.some((w) => w.includes('Disconnected Step') && w.includes('unreachable')));
  });

  it('8. Extracts backend triggerType and triggerConfig from canvas trigger:event node', () => {
    const nodes = [
      {
        id: 'trigger_1',
        data: {
          nodeType: 'trigger:event',
          configuration: {
            eventType: 'SALES_ORDER_CREATED',
            filterExpression: '$trigger.amount > 50000',
          },
        },
      },
      { id: 'set_1', data: { nodeType: 'transform:set', configuration: {} } },
    ];

    const meta = extractTriggerMetadata(nodes, 'MANUAL');

    assert.equal(meta.triggerType, 'ERP_EVENT');
    assert.deepEqual(JSON.parse(meta.triggerConfig), {
      eventType: 'SALES_ORDER_CREATED',
      filterExpression: '$trigger.amount > 50000',
    });
  });

  it('9. Deserializes ReactFlow-style seeded system default templates (data.nodeType & sourceHandle)', () => {
    const seededGraph = {
      nodes: [
        {
          id: 'trigger_quote_created',
          type: 'automationNode',
          position: { x: 360, y: 40 },
          data: {
            nodeType: 'trigger:event',
            label: 'ERP Domain Event',
            configuration: { eventType: 'QUOTATION_CREATED' },
          },
        },
        {
          id: 'if_quote_threshold',
          type: 'automationNode',
          position: { x: 360, y: 200 },
          data: {
            nodeType: 'condition:if',
            label: 'If / Else Branch',
            configuration: { expression: '$trigger.amount > 50000' },
          },
        },
      ],
      edges: [
        {
          id: 'e1',
          source: 'trigger_quote_created',
          target: 'if_quote_threshold',
          sourceHandle: 'true',
          targetHandle: 'default',
        },
      ],
    };

    const { nodes, edges } = deserializeGraph(seededGraph);

    assert.equal(nodes[0].data.nodeType, 'trigger:event');
    assert.equal(nodes[0].data.label, 'ERP Domain Event');
    assert.equal(nodes[0].data.configuration.eventType, 'QUOTATION_CREATED');
    assert.equal(nodes[1].data.nodeType, 'condition:if');
    assert.equal(edges[0].sourceHandle, 'true');
    assert.equal(edges[0].data.sourcePort, 'true');
  });
});
