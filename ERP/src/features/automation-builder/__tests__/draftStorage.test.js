import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import {
  getDraftStorageKey,
  saveLocalDraftBackup,
  readLocalDraftBackup,
  clearLocalDraftBackup,
  shouldOfferDraftRestore,
  shouldPreserveUnsavedEditsOnReload,
  isMeaningfulGraphChange,
} from '../utils/draftStorage.js';

const createMemoryStorage = () => {
  const map = new Map();
  return {
    getItem: (k) => (map.has(k) ? map.get(k) : null),
    setItem: (k, v) => map.set(k, String(v)),
    removeItem: (k) => map.delete(k),
  };
};

describe('Automation Editor Draft Storage & Safe State Sync Test Suite', () => {
  it('1. Scopes draft storage keys by tenant companyId and workflowId', () => {
    assert.equal(
      getDraftStorageKey('wf-101', 'comp-202'),
      'erp_automation_draft_comp-202_wf-101'
    );
    assert.equal(getDraftStorageKey('wf-101'), 'erp_automation_draft_default_wf-101');
    assert.equal(getDraftStorageKey('', 'comp-202'), null);
  });

  it('2. Saves, reads, and clears local draft backup cleanly', () => {
    const storage = createMemoryStorage();
    const graph = {
      schemaVersion: '1.0',
      nodes: [{ id: 'trigger_1' }, { id: 'node_set' }, { id: 'node_if' }],
      edges: [{ id: 'e-1', source: 'trigger_1', target: 'node_set' }],
    };

    const saved = saveLocalDraftBackup(
      {
        workflowId: 'wf-1',
        companyId: 'comp-1',
        graph,
        triggerType: 'ERP_EVENT',
        triggerConfig: { eventType: 'SALES_ORDER_CREATED' },
      },
      storage
    );
    assert.equal(saved, true);

    const backup = readLocalDraftBackup('wf-1', 'comp-1', storage);
    assert.ok(backup);
    assert.equal(backup.triggerType, 'ERP_EVENT');
    assert.equal(JSON.parse(backup.draftGraph).nodes.length, 3);

    clearLocalDraftBackup('wf-1', 'comp-1', storage);
    assert.equal(readLocalDraftBackup('wf-1', 'comp-1', storage), null);
  });

  it('3. Offers restore when server graph is empty or differs from local backup', () => {
    const localBackup = {
      draftGraph: JSON.stringify({
        nodes: [{ id: 'trigger_1' }, { id: 'node_set' }],
        edges: [{ id: 'e1', source: 'trigger_1', target: 'node_set' }],
      }),
    };

    assert.equal(
      shouldOfferDraftRestore({ serverGraph: '{"nodes":[],"edges":[]}', localBackup }),
      true
    );
    assert.equal(
      shouldOfferDraftRestore({
        serverGraph: JSON.stringify({
          nodes: [{ id: 'trigger_1' }, { id: 'node_set' }],
          edges: [{ id: 'e1', source: 'trigger_1', target: 'node_set' }],
        }),
        localBackup,
      }),
      false
    );
    assert.equal(
      shouldOfferDraftRestore({
        serverGraph: '{"nodes":[],"edges":[]}',
        localBackup: { draftGraph: '{"nodes":[],"edges":[]}' },
      }),
      false
    );
  });

  it('4. Preserves unsaved edits when reload triggers for the same workflowId', () => {
    assert.equal(
      shouldPreserveUnsavedEditsOnReload({
        loadedWorkflowId: 'wf-1',
        nextWorkflowId: 'wf-1',
        hasUnsavedChanges: true,
      }),
      true
    );
    assert.equal(
      shouldPreserveUnsavedEditsOnReload({
        loadedWorkflowId: 'wf-1',
        nextWorkflowId: 'wf-2',
        hasUnsavedChanges: true,
      }),
      false
    );
    assert.equal(
      shouldPreserveUnsavedEditsOnReload({
        loadedWorkflowId: 'wf-1',
        nextWorkflowId: 'wf-1',
        hasUnsavedChanges: false,
      }),
      false
    );
  });

  it('5. Ignores React Flow select and initial dimensions changes when tracking dirty state', () => {
    assert.equal(
      isMeaningfulGraphChange([
        { id: 'trigger_1', type: 'dimensions', dimensions: { width: 240, height: 80 } },
        { id: 'trigger_1', type: 'select', selected: true },
      ]),
      false
    );
    assert.equal(
      isMeaningfulGraphChange([
        { id: 'node_1', type: 'position', position: { x: 100, y: 200 } },
      ]),
      true
    );
    assert.equal(
      isMeaningfulGraphChange([{ id: 'e-1', type: 'remove' }]),
      true
    );
  });
});
