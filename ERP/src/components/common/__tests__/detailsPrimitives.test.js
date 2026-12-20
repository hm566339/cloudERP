import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import {
  formatKeyValue,
  filterVisibleStats,
  partitionHeaderActions,
  getNextTabId,
} from '../detailsHelpers.js';

const COMMON_DIR = path.resolve(import.meta.dirname, '..');

describe('Details Page Shared Primitives', () => {
  describe('formatKeyValue (empty-value dash)', () => {
    it('returns "-" for null, undefined, empty string, and whitespace', () => {
      assert.strictEqual(formatKeyValue(null), '-');
      assert.strictEqual(formatKeyValue(undefined), '-');
      assert.strictEqual(formatKeyValue(''), '-');
      assert.strictEqual(formatKeyValue('   '), '-');
    });

    it('preserves 0, false, and non-empty strings', () => {
      assert.strictEqual(formatKeyValue(0), 0);
      assert.strictEqual(formatKeyValue(false), false);
      assert.strictEqual(formatKeyValue('INV-001'), 'INV-001');
    });
  });

  describe('filterVisibleStats (hidden empty stats)', () => {
    it('filters out null/undefined/empty values while keeping 0 and showEmpty items', () => {
      const stats = [
        { label: 'Total', value: '₹1,200' },
        { label: 'Paid', value: 0 },
        { label: 'Due', value: null },
        { label: 'Notes', value: '' },
        { label: 'Hidden', value: '10', hidden: true },
        { label: 'Always', value: '', showEmpty: true },
      ];
      const visible = filterVisibleStats(stats);
      assert.deepStrictEqual(
        visible.map((s) => s.label),
        ['Total', 'Paid', 'Always']
      );
    });
  });

  describe('partitionHeaderActions (responsive More menu)', () => {
    it('separates primary actions from secondary actions and omits hidden items', () => {
      const { primary, secondary } = partitionHeaderActions([
        { label: 'Edit', variant: 'primary' },
        { label: 'Print', variant: 'secondary' },
        { label: 'Delete', variant: 'danger' },
        { label: 'Secret', hidden: true },
      ]);
      assert.deepStrictEqual(primary.map((a) => a.label), ['Edit']);
      assert.deepStrictEqual(secondary.map((a) => a.label), ['Print', 'Delete']);
    });
  });

  describe('getNextTabId (keyboard accessibility)', () => {
    const tabs = [
      { id: 'overview', label: 'Overview' },
      { id: 'items', label: 'Items', disabled: true },
      { id: 'ledger', label: 'Ledger' },
      { id: 'audit', label: 'Audit' },
    ];

    it('navigates ArrowRight, ArrowLeft, Home, and End skipping disabled tabs', () => {
      assert.strictEqual(getNextTabId(tabs, 'overview', 'ArrowRight'), 'ledger');
      assert.strictEqual(getNextTabId(tabs, 'overview', 'ArrowLeft'), 'audit');
      assert.strictEqual(getNextTabId(tabs, 'ledger', 'Home'), 'overview');
      assert.strictEqual(getNextTabId(tabs, 'overview', 'End'), 'audit');
    });
  });

  describe('Component markup & design-spec contracts', () => {
    const files = [
      'DetailsPageHeader.jsx',
      'DetailsSummaryStrip.jsx',
      'DetailsSection.jsx',
      'KeyValueGrid.jsx',
      'DetailsTabs.jsx',
    ];

    it('enforces theme tokens and forbids visual noise classes across all 5 primitives', () => {
      for (const file of files) {
        const src = fs.readFileSync(path.join(COMMON_DIR, file), 'utf8');
        assert.strictEqual(/backdrop-blur|shadow-xl|shadow-2xl|font-black|transition-all/.test(src), false, `${file} contains forbidden noise class`);
        assert.strictEqual(/(purple|violet|indigo|pink|fuchsia)-/.test(src), false, `${file} contains off-palette color`);
        assert.strictEqual(/#[0-9A-Fa-f]{6}/.test(src), false, `${file} contains hardcoded hex`);
      }
    });

    it('DetailsSection hides empty sections when isEmpty is true', () => {
      const src = fs.readFileSync(path.join(COMMON_DIR, 'DetailsSection.jsx'), 'utf8');
      assert.ok(src.includes('if (isEmpty) return null;'));
    });

    it('DetailsTabs implements ARIA tablist/tab and keyboard navigation', () => {
      const src = fs.readFileSync(path.join(COMMON_DIR, 'DetailsTabs.jsx'), 'utf8');
      assert.ok(src.includes('role="tablist"'));
      assert.ok(src.includes('role="tab"'));
      assert.ok(src.includes('aria-selected={isActive}'));
      assert.ok(src.includes('onKeyDown'));
    });

    it('DetailsPageHeader implements accessible back button and More menu', () => {
      const src = fs.readFileSync(path.join(COMMON_DIR, 'DetailsPageHeader.jsx'), 'utf8');
      assert.ok(src.includes('aria-label="Go back"'));
      assert.ok(src.includes('aria-haspopup="menu"'));
      assert.ok(src.includes('aria-expanded={moreOpen}'));
      assert.ok(src.includes("e.key === 'Escape'"));
    });
  });
});
