import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import {
  objectToKeyValueRows,
  keyValueRowsToObject,
  updateKeyValueRow,
  removeKeyValueRow,
  addKeyValueRow,
} from '../utils/keyValueRows.js';

describe('NodeInspector KeyValueEditor Row State Test Suite', () => {
  it('1. Keeps row in state when key is backspaced/cleared to empty string', () => {
    let seq = 0;
    const rows = objectToKeyValueRows(
      { var_mx4n418a: '{{ $trigger.amount * 1.18 }}', orderRef: 'REF-1' },
      () => `r_${++seq}`
    );

    assert.equal(rows.length, 2);

    // Clear the first row key completely via backspace
    const afterClear = updateKeyValueRow(rows, 'r_1', { key: '' });
    assert.equal(afterClear.length, 2);
    assert.equal(afterClear[0].rowId, 'r_1');
    assert.equal(afterClear[0].key, '');
    assert.equal(afterClear[0].value, '{{ $trigger.amount * 1.18 }}');

    // Persisted object omits blank keys while keeping value intact in UI row
    assert.deepEqual(keyValueRowsToObject(afterClear), { orderRef: 'REF-1' });

    // User types new variable name cleanly in the exact same row position
    const afterRename = updateKeyValueRow(afterClear, 'r_1', { key: 'gstTotal' });
    assert.equal(afterRename[0].rowId, 'r_1');
    assert.deepEqual(keyValueRowsToObject(afterRename), {
      gstTotal: '{{ $trigger.amount * 1.18 }}',
      orderRef: 'REF-1',
    });
  });

  it('2. Removes a row only when explicitly removed via delete action', () => {
    const rows = [
      { rowId: 'r_1', key: '', value: '123' },
      { rowId: 'r_2', key: 'currency', value: 'INR' },
    ];

    const afterAdd = addKeyValueRow(rows, 'var_new', () => 'r_3');
    assert.equal(afterAdd.length, 3);

    const afterRemove = removeKeyValueRow(afterAdd, 'r_1');
    assert.equal(afterRemove.length, 2);
    assert.equal(afterRemove[0].rowId, 'r_2');
    assert.equal(afterRemove[1].rowId, 'r_3');
  });
});
