import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import {
  validateExpressionString,
  getAvailableVariables,
} from '../utils/expressionHelper.js';

describe('Expression Helper & Variable Autocomplete Test Suite', () => {
  it('1. Validates clean, safe expressions successfully', () => {
    const valid1 = validateExpressionString('$trigger.amount > 50000 && $trigger.status == "APPROVED"');
    assert.equal(valid1.isValid, true);
    assert.equal(valid1.error, null);

    const valid2 = validateExpressionString('Order #{{ $trigger.orderId }} has total {{ $node["calc"].total }}');
    assert.equal(valid2.isValid, true);
    assert.equal(valid2.error, null);
  });

  it('2. Blocks dangerous JavaScript reflection and prototype pollution tokens', () => {
    const malicious1 = validateExpressionString('$trigger.constructor.name');
    assert.equal(malicious1.isValid, false);
    assert.ok(malicious1.error.includes('constructor'));

    const malicious2 = validateExpressionString('window.location.href');
    assert.equal(malicious2.isValid, false);
    assert.ok(malicious2.error.includes('window'));

    const malicious3 = validateExpressionString('eval("maliciousCode()")');
    assert.equal(malicious3.isValid, false);
    assert.ok(malicious3.error.includes('eval'));

    const malicious4 = validateExpressionString('$trigger.__proto__');
    assert.equal(malicious4.isValid, false);
    assert.ok(malicious4.error.includes('__proto__'));
  });

  it('3. Rejects unbalanced template curly braces', () => {
    const invalidBraces = validateExpressionString('Hello {{ $trigger.name world');
    assert.equal(invalidBraces.isValid, false);
    assert.ok(invalidBraces.error.includes('Unbalanced template braces'));
  });

  it('4. Rejects unbalanced parentheses in conditional expressions', () => {
    const invalidParens1 = validateExpressionString('($trigger.amount > 1000 && ($trigger.status == "OK")');
    assert.equal(invalidParens1.isValid, false);
    assert.ok(invalidParens1.error.includes('Unbalanced opening parenthesis'));

    const invalidParens2 = validateExpressionString('$trigger.amount > 1000)');
    assert.equal(invalidParens2.isValid, false);
    assert.ok(invalidParens2.error.includes('Unbalanced closing parenthesis'));
  });

  it('5. Extracts available variables from upstream nodes for target node', () => {
    const nodes = [
      { id: 'trigger-1', data: { label: 'Start Trigger' } },
      { id: 'node-calc', data: { label: 'Tax Calculation' } },
      { id: 'node-target', data: { label: 'Send Email' } },
      { id: 'node-downstream', data: { label: 'Future Step' } },
    ];

    const edges = [
      { source: 'trigger-1', target: 'node-calc' },
      { source: 'node-calc', target: 'node-target' },
      { source: 'node-target', target: 'node-downstream' },
    ];

    const vars = getAvailableVariables(nodes, edges, 'node-target');

    assert.ok(vars.length > 0);
    // Should have standard triggers
    assert.ok(vars.some((v) => v.label === '$trigger.orderId'));

    // Should include upstream node-calc
    assert.ok(vars.some((v) => v.label.includes('node-calc')));

    // Should NOT include target itself or downstream nodes
    assert.ok(!vars.some((v) => v.label.includes('node-target')));
    assert.ok(!vars.some((v) => v.label.includes('node-downstream')));
  });
});
