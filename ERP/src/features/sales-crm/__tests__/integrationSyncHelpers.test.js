import test from 'node:test';
import assert from 'node:assert/strict';
import {
  formatLocalDate,
  getSyncPresetRange,
  validateSyncDateRange,
  buildIntegrationSyncQueryParams,
} from '../utils/integrationSyncHelpers.js';

test('getSyncPresetRange returns Today and Last 24 Hours windows', () => {
  const ref = new Date(2026, 11, 16, 14, 30, 0); // Dec 16, 2026
  assert.equal(formatLocalDate(ref), '2026-12-16');

  const today = getSyncPresetRange('today', ref);
  assert.deepEqual(today, { fromDate: '2026-12-16', toDate: '2026-12-16' });

  const last24h = getSyncPresetRange('last24h', ref);
  assert.deepEqual(last24h, { fromDate: '2026-12-15', toDate: '2026-12-16' });
});

test('validateSyncDateRange allows <= 24h windows and rejects > 24h or inverted ranges', () => {
  const sameDay = validateSyncDateRange('2026-12-16', '2026-12-16');
  assert.equal(sameDay.valid, true);
  assert.equal(sameDay.diffDays, 0);

  const oneDay = validateSyncDateRange('2026-12-15', '2026-12-16');
  assert.equal(oneDay.valid, true);
  assert.equal(oneDay.diffDays, 1);

  const twoDays = validateSyncDateRange('2026-12-14', '2026-12-16');
  assert.equal(twoDays.valid, false);
  assert.match(twoDays.error, /24-hour/i);

  const inverted = validateSyncDateRange('2026-12-16', '2026-12-14');
  assert.equal(inverted.valid, false);
  assert.match(inverted.error, /cannot be after/i);

  const missing = validateSyncDateRange('', '2026-12-16');
  assert.equal(missing.valid, false);
});

test('buildIntegrationSyncQueryParams includes only defined date parameters', () => {
  assert.deepEqual(
    buildIntegrationSyncQueryParams({ fromDate: '2026-12-15', toDate: '2026-12-16' }),
    { fromDate: '2026-12-15', toDate: '2026-12-16' }
  );
  assert.deepEqual(
    buildIntegrationSyncQueryParams({ date: '2026-12-16', fromDate: '2026-12-16', toDate: '2026-12-16' }),
    { date: '2026-12-16', fromDate: '2026-12-16', toDate: '2026-12-16' }
  );
  assert.deepEqual(buildIntegrationSyncQueryParams({}), {});
});
