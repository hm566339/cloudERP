import React from 'react';
import { formatKeyValue } from './detailsHelpers';

/**
 * Single key/value field item inside KeyValueGrid.
 * Renders '-' when value is null, undefined, or empty.
 *
 * @param {Object} props
 * @param {string} props.label
 * @param {React.ReactNode} props.value
 * @param {boolean} [props.mono=false]
 * @param {boolean} [props.hidden=false]
 * @param {string} [props.className]
 */
export function KeyValueItem({ label, value, mono = false, hidden = false, className = '' }) {
  if (hidden) return null;
  const displayValue = formatKeyValue(value);

  return (
    <div className={`min-w-0 ${className}`}>
      <dt className="text-xs text-[var(--color-text-muted)] truncate leading-tight">
        {label}
      </dt>
      <dd
        className={`text-sm font-medium text-[var(--color-text-primary)] mt-0.5 break-words leading-snug ${
          mono ? 'font-mono' : ''
        }`}
      >
        {displayValue}
      </dd>
    </div>
  );
}

/**
 * Responsive 1-4 column key/value grid for Details pages.
 *
 * @param {Object} props
 * @param {Array<{ label: string, value: React.ReactNode, mono?: boolean, hidden?: boolean, className?: string }>} [props.items]
 * @param {React.ReactNode} [props.children]
 * @param {string} [props.className]
 */
export default function KeyValueGrid({ items, children, className = '' }) {
  return (
    <dl className={`grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-x-6 gap-y-3 ${className}`}>
      {Array.isArray(items)
        ? items.map((item, idx) => (
            <KeyValueItem
              key={item.label || idx}
              label={item.label}
              value={item.value}
              mono={item.mono}
              hidden={item.hidden}
              className={item.className}
            />
          ))
        : children}
    </dl>
  );
}
