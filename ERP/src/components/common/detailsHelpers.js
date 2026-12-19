/**
 * Pure helper utilities for Details page shared primitives.
 * Kept in a plain JS module so they can be directly unit-tested under node --test.
 */

/**
 * Formats a key/value field value, returning '-' when empty.
 * @param {*} value
 * @returns {string|*}
 */
export function formatKeyValue(value) {
  if (value === null || value === undefined) return '-';
  if (typeof value === 'string' && value.trim() === '') return '-';
  return value;
}

/**
 * Filters summary strip stats, hiding items with no displayable value
 * unless `showEmpty` is explicitly true.
 * @param {Array<{ label: string, value: *, showEmpty?: boolean }>} items
 * @returns {Array}
 */
export function filterVisibleStats(items = []) {
  if (!Array.isArray(items)) return [];
  return items.filter((item) => {
    if (!item || item.hidden) return false;
    if (item.showEmpty) return true;
    const v = item.value;
    if (v === null || v === undefined) return false;
    if (typeof v === 'string' && v.trim() === '') return false;
    return true;
  });
}

/**
 * Splits header actions into primary (always visible) and secondary
 * (collapsed into a "More" menu below `md`).
 * @param {Array<{ variant?: string, collapseBelowMd?: boolean }>} actions
 * @returns {{ primary: Array, secondary: Array }}
 */
export function partitionHeaderActions(actions = []) {
  if (!Array.isArray(actions)) return { primary: [], secondary: [] };
  const primary = [];
  const secondary = [];
  for (const act of actions) {
    if (!act || act.hidden) continue;
    if (act.variant === 'primary' || act.collapseBelowMd === false) {
      primary.push(act);
    } else {
      secondary.push(act);
    }
  }
  return { primary, secondary };
}

/**
 * Computes the next tab ID for keyboard arrow/Home/End navigation.
 * @param {Array<{ id: string, disabled?: boolean }>} tabs
 * @param {string} currentId
 * @param {string} key
 * @returns {string|null}
 */
export function getNextTabId(tabs = [], currentId, key) {
  const enabled = (Array.isArray(tabs) ? tabs : []).filter((t) => t && !t.disabled);
  if (enabled.length === 0) return null;
  const idx = enabled.findIndex((t) => t.id === currentId);
  if (key === 'Home') return enabled[0].id;
  if (key === 'End') return enabled[enabled.length - 1].id;
  if (key === 'ArrowRight') {
    const nextIdx = idx === -1 ? 0 : (idx + 1) % enabled.length;
    return enabled[nextIdx].id;
  }
  if (key === 'ArrowLeft') {
    const prevIdx = idx <= 0 ? enabled.length - 1 : idx - 1;
    return enabled[prevIdx].id;
  }
  return null;
}
