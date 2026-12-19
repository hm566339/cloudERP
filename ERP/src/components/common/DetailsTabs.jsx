import React, { useRef, useState, useEffect, useCallback } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { getNextTabId } from './detailsHelpers';

/**
 * Compact, keyboard-accessible tab bar for Details pages.
 * Supports ArrowLeft / ArrowRight / Home / End navigation and clean overflow scrolling.
 *
 * @param {Object} props
 * @param {Array<{ id: string, label: string, icon?: React.ComponentType, count?: number, disabled?: boolean }>} [props.tabs]
 * @param {string} props.activeTab
 * @param {Function} props.onChange
 * @param {string} [props.className]
 */
export default function DetailsTabs({ tabs = [], activeTab, onChange, className = '' }) {
  const scrollRef = useRef(null);
  const [canScrollLeft, setCanScrollLeft] = useState(false);
  const [canScrollRight, setCanScrollRight] = useState(false);

  const updateScrollState = useCallback(() => {
    const el = scrollRef.current;
    if (!el) return;
    setCanScrollLeft(el.scrollLeft > 4);
    setCanScrollRight(el.scrollLeft + el.clientWidth < el.scrollWidth - 4);
  }, []);

  useEffect(() => {
    updateScrollState();
    const el = scrollRef.current;
    if (!el) return undefined;

    let ro;
    if (typeof ResizeObserver !== 'undefined') {
      ro = new ResizeObserver(updateScrollState);
      ro.observe(el);
    }
    window.addEventListener('resize', updateScrollState);
    return () => {
      ro?.disconnect();
      window.removeEventListener('resize', updateScrollState);
    };
  }, [tabs, updateScrollState]);

  if (!tabs || tabs.length === 0) return null;

  const scrollByAmount = (delta) => {
    scrollRef.current?.scrollBy({ left: delta, behavior: 'smooth' });
  };

  const handleKeyDown = (e, currentId) => {
    const nextId = getNextTabId(tabs, currentId, e.key);
    if (nextId && nextId !== currentId) {
      e.preventDefault();
      onChange?.(nextId);
      const target = scrollRef.current?.querySelector(`[data-tab-id="${nextId}"]`);
      target?.focus();
      target?.scrollIntoView?.({ block: 'nearest', inline: 'nearest', behavior: 'smooth' });
    }
  };

  return (
    <div className={`relative flex items-stretch min-h-[42px] border-b border-[var(--color-border)] bg-[var(--color-surface)] rounded-none ${className}`}>
      {canScrollLeft && (
        <button
          type="button"
          onClick={() => scrollByAmount(-180)}
          aria-label="Scroll tabs left"
          className="shrink-0 self-stretch w-7 flex items-center justify-center text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)] hover:bg-[var(--color-surface-2)]/60 bg-[var(--color-surface)] border-r border-[var(--color-border)] transition-colors z-10"
        >
          <ChevronLeft size={14} />
        </button>
      )}

      <div
        ref={scrollRef}
        role="tablist"
        aria-label="Detail sections"
        onScroll={updateScrollState}
        className="flex-1 flex items-center gap-0.5 overflow-x-auto no-scrollbar px-1 min-w-0"
      >
        {tabs.map((tab) => {
          const Icon = tab.icon;
          const isActive = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              role="tab"
              data-tab-id={tab.id}
              aria-selected={isActive}
              tabIndex={isActive ? 0 : -1}
              disabled={tab.disabled}
              onClick={() => onChange?.(tab.id)}
              onKeyDown={(e) => handleKeyDown(e, tab.id)}
              className={`inline-flex items-center gap-1.5 px-2.5 py-2.5 text-xs font-semibold whitespace-nowrap border-b-2 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-primary)]/40 disabled:opacity-50 shrink-0 ${
                isActive
                  ? 'border-[var(--color-primary)] text-[var(--color-primary)]'
                  : 'border-transparent text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)]'
              }`}
            >
              {Icon && <Icon size={14} className="shrink-0" />}
              <span>{tab.label}</span>
              {tab.count !== undefined && tab.count !== null && (
                <span
                  className={`text-[11px] px-1.5 py-0.5 rounded-full font-semibold ${
                    isActive
                      ? 'bg-[var(--color-primary)]/10 text-[var(--color-primary)]'
                      : 'bg-[var(--color-surface-2)] text-[var(--color-text-muted)]'
                  }`}
                >
                  {tab.count}
                </span>
              )}
            </button>
          );
        })}
      </div>

      {canScrollRight && (
        <button
          type="button"
          onClick={() => scrollByAmount(180)}
          aria-label="Scroll tabs right"
          className="shrink-0 self-stretch w-7 flex items-center justify-center text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)] hover:bg-[var(--color-surface-2)]/60 bg-[var(--color-surface)] border-l border-[var(--color-border)] transition-colors z-10"
        >
          <ChevronRight size={14} />
        </button>
      )}
    </div>
  );
}
