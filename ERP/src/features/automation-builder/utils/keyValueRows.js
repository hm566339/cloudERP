/**
 * @fileoverview Stable row-state helpers for KeyValueEditor in NodeInspector.
 * Preserves row identity, order, and focus while users clear or rename keys.
 */

let rowCounter = 0;

export function createRowId() {
  rowCounter += 1;
  return `kv_${Date.now().toString(36)}_${rowCounter}`;
}

export function objectToKeyValueRows(obj, idFactory = createRowId) {
  if (!obj || typeof obj !== 'object' || Array.isArray(obj)) {
    return [];
  }
  return Object.entries(obj).map(([key, value]) => ({
    rowId: idFactory(),
    key: String(key),
    value: value === undefined || value === null ? '' : String(value),
  }));
}

export function keyValueRowsToObject(rows = []) {
  const result = {};
  if (!Array.isArray(rows)) return result;

  for (const row of rows) {
    if (!row) continue;
    const key = String(row.key ?? '');
    if (key.trim() === '') continue;
    result[key] = row.value ?? '';
  }
  return result;
}

export function updateKeyValueRow(rows = [], rowId, patch = {}) {
  return rows.map((row) => (row.rowId === rowId ? { ...row, ...patch } : row));
}

export function removeKeyValueRow(rows = [], rowId) {
  return rows.filter((row) => row.rowId !== rowId);
}

export function addKeyValueRow(rows = [], defaultKey = '', idFactory = createRowId) {
  return [
    ...rows,
    {
      rowId: idFactory(),
      key: defaultKey,
      value: '',
    },
  ];
}
