import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import { getLayoutedElements, LAYOUT_DEFAULTS } from '../utils/layoutHelper.js';

describe('Automation Studio Flowchart Layout Helper Test Suite', () => {
  test('1. Handles empty graph gracefully', () => {
    const result = getLayoutedElements([], []);
    assert.deepEqual(result, { nodes: [], edges: [] });
  });

  test('2. Positions single root node at start coordinates snapped to 20px grid', () => {
    const singleNode = [{ id: 'trigger_1', data: { nodeType: 'trigger:event' }, position: { x: 0, y: 0 } }];
    const result = getLayoutedElements(singleNode, []);

    assert.equal(result.nodes.length, 1);
    assert.equal(result.nodes[0].position.x % 20, 0);
    assert.equal(result.nodes[0].position.y % 20, 0);
    assert.equal(result.nodes[0].position.x, LAYOUT_DEFAULTS.START_X);
    assert.equal(result.nodes[0].position.y, LAYOUT_DEFAULTS.START_Y);
  });

  test('3. Vertically aligns linear sequential pipeline with 0 jog', () => {
    const nodes = [
      { id: 'node_trigger', data: { nodeType: 'trigger:event' }, position: { x: 0, y: 0 } },
      { id: 'node_step1', data: { nodeType: 'erp:account:invoice:create' }, position: { x: 50, y: 50 } },
      { id: 'node_step2', data: { nodeType: 'action:email:send' }, position: { x: 200, y: 300 } },
    ];
    const edges = [
      { id: 'e1', source: 'node_trigger', target: 'node_step1' },
      { id: 'e2', source: 'node_step1', target: 'node_step2' },
    ];

    const result = getLayoutedElements(nodes, edges);

    // All nodes should have the EXACT same X coordinate (0 jog)
    assert.equal(result.nodes[0].position.x, result.nodes[1].position.x);
    assert.equal(result.nodes[1].position.x, result.nodes[2].position.x);

    // Y coordinates should increase by (NODE_HEIGHT + RANK_SEP)
    const expectedStep = LAYOUT_DEFAULTS.NODE_HEIGHT + LAYOUT_DEFAULTS.RANK_SEP;
    assert.equal(result.nodes[1].position.y, result.nodes[0].position.y + expectedStep);
    assert.equal(result.nodes[2].position.y, result.nodes[1].position.y + expectedStep);
  });

  test('4. Splits condition:if branches into left (false) and right (true) columns', () => {
    const nodes = [
      { id: 'trigger', data: { nodeType: 'trigger:event' }, position: { x: 0, y: 0 } },
      { id: 'condition', data: { nodeType: 'condition:if' }, position: { x: 0, y: 0 } },
      { id: 'false_action', data: { nodeType: 'action:email:send' }, position: { x: 0, y: 0 } },
      { id: 'true_action', data: { nodeType: 'erp:account:invoice:create' }, position: { x: 0, y: 0 } },
    ];
    const edges = [
      { id: 'e1', source: 'trigger', target: 'condition' },
      { id: 'e_false', source: 'condition', target: 'false_action', sourceHandle: 'false', data: { sourcePort: 'false' } },
      { id: 'e_true', source: 'condition', target: 'true_action', sourceHandle: 'true', data: { sourcePort: 'true' } },
    ];

    const result = getLayoutedElements(nodes, edges);
    const condNode = result.nodes.find((n) => n.id === 'condition');
    const falseNode = result.nodes.find((n) => n.id === 'false_action');
    const trueNode = result.nodes.find((n) => n.id === 'true_action');

    // False node must be strictly to the left of condition node
    assert.ok(falseNode.position.x < condNode.position.x, 'False branch should be positioned left');
    // True node must be strictly to the right of condition node
    assert.ok(trueNode.position.x > condNode.position.x, 'True branch should be positioned right');
    // Both children must have the same Y level
    assert.equal(falseNode.position.y, trueNode.position.y);
  });

  test('5. Centers converging join node between upstream branches', () => {
    const nodes = [
      { id: 'condition', data: { nodeType: 'condition:if' }, position: { x: 0, y: 0 } },
      { id: 'false_action', data: { nodeType: 'action:email:send' }, position: { x: 0, y: 0 } },
      { id: 'true_action', data: { nodeType: 'erp:account:invoice:create' }, position: { x: 0, y: 0 } },
      { id: 'join_node', data: { nodeType: 'action:notification:send' }, position: { x: 0, y: 0 } },
    ];
    const edges = [
      { id: 'e_false', source: 'condition', target: 'false_action', sourceHandle: 'false', data: { sourcePort: 'false' } },
      { id: 'e_true', source: 'condition', target: 'true_action', sourceHandle: 'true', data: { sourcePort: 'true' } },
      { id: 'e_j1', source: 'false_action', target: 'join_node' },
      { id: 'e_j2', source: 'true_action', target: 'join_node' },
    ];

    const result = getLayoutedElements(nodes, edges);
    const condNode = result.nodes.find((n) => n.id === 'condition');
    const joinNode = result.nodes.find((n) => n.id === 'join_node');
    const falseNode = result.nodes.find((n) => n.id === 'false_action');
    const trueNode = result.nodes.find((n) => n.id === 'true_action');

    // Join node X should be centered between false and true nodes
    const expectedCenter = Math.round(((falseNode.position.x + trueNode.position.x) / 2) / 20) * 20;
    assert.equal(joinNode.position.x, expectedCenter);
    assert.equal(joinNode.position.x, condNode.position.x);
    // Join node Y must be strictly below both branch nodes
    assert.ok(joinNode.position.y > falseNode.position.y);
  });
});
