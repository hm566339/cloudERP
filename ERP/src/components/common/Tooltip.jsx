import React, { useState, useRef, useEffect, useLayoutEffect, useCallback } from 'react';
import { createPortal } from 'react-dom';

const useIsomorphicLayoutEffect = typeof window !== 'undefined' ? useLayoutEffect : useEffect;

/**
 * Reusable Portal-Based Tooltip Component
 * 
 * - Portals directly into document.body to completely escape table, card, and row overflow boundaries.
 * - Dynamic Viewport Collision Detection:
 *     * Vertical: Automatically flips below the trigger if insufficient space above (< 42px).
 *     * Horizontal: Clamps position to keep the tooltip within viewport edges with safe margins.
 *     * Arrow alignment: Dynamically shifts arrow to point directly at trigger center even when clamped.
 * - High z-index (z: 9999) guarantees rendering above all table rows, cards, and modal backdrops.
 * - Supports mouse hover and keyboard focus-within.
 * - Smooth 150ms transition with zero layout shift.
 */
export default function Tooltip({ 
  content, 
  children, 
  className = '' 
}) {
  const [isVisible, setIsVisible] = useState(false);
  const [coords, setCoords] = useState({ top: 0, left: 0, showBelow: false, arrowOffset: 0, ready: false });
  const triggerRef = useRef(null);
  const tooltipRef = useRef(null);

  const calculatePosition = useCallback(() => {
    if (!triggerRef.current) return;
    const rect = triggerRef.current.getBoundingClientRect();
    const viewportWidth = document.documentElement.clientWidth || window.innerWidth;
    const viewportHeight = document.documentElement.clientHeight || window.innerHeight;
    const padding = 12;

    const tooltipRect = tooltipRef.current?.getBoundingClientRect();
    const tooltipWidth = tooltipRect?.width || 0;
    const tooltipHeight = tooltipRect?.height || 34;

    // Flip below if insufficient space above, unless bottom also overflows and top has more room
    const spaceAbove = rect.top;
    const spaceBelow = viewportHeight - rect.bottom;
    const showBelow = spaceAbove < tooltipHeight + 12 && spaceBelow >= spaceAbove;

    const triggerCenter = rect.left + rect.width / 2;
    const maxLeft = Math.max(padding, viewportWidth - padding - tooltipWidth);
    const left = tooltipWidth > 0
      ? Math.max(padding, Math.min(triggerCenter - tooltipWidth / 2, maxLeft))
      : Math.max(padding, triggerCenter);

    const arrowOffset = tooltipWidth > 0
      ? Math.max(
          -(tooltipWidth / 2 - 10),
          Math.min(triggerCenter - (left + tooltipWidth / 2), tooltipWidth / 2 - 10)
        )
      : 0;

    const top = showBelow
      ? rect.bottom + 8
      : Math.max(padding, rect.top - tooltipHeight - 8);

    setCoords({
      top,
      left,
      showBelow,
      arrowOffset,
      ready: tooltipWidth > 0,
    });
  }, []);

  const handleShow = () => {
    setCoords((prev) => ({ ...prev, ready: false }));
    setIsVisible(true);
  };

  const handleHide = () => {
    setIsVisible(false);
  };

  useIsomorphicLayoutEffect(() => {
    if (isVisible) {
      calculatePosition();
    }
  }, [isVisible, content, calculatePosition]);

  useEffect(() => {
    if (!isVisible) return;

    const handleUpdate = () => {
      calculatePosition();
    };

    window.addEventListener('scroll', handleUpdate, { passive: true, capture: true });
    window.addEventListener('resize', handleUpdate, { passive: true });

    return () => {
      window.removeEventListener('scroll', handleUpdate, { capture: true });
      window.removeEventListener('resize', handleUpdate);
    };
  }, [isVisible, calculatePosition]);

  if (!content) return children;

  return (
    <span
      ref={triggerRef}
      onMouseEnter={handleShow}
      onMouseLeave={handleHide}
      onFocus={handleShow}
      onBlur={handleHide}
      onClick={handleHide}
      className={`relative inline-flex ${className}`}
    >
      {children}
      {isVisible && typeof document !== 'undefined' && createPortal(
        <div
          ref={tooltipRef}
          role="tooltip"
          style={{
            position: 'fixed',
            top: `${coords.top}px`,
            left: `${coords.left}px`,
            width: 'max-content',
            maxWidth: '260px',
            zIndex: 9999,
            visibility: coords.ready ? 'visible' : 'hidden',
          }}
          className="pointer-events-none transition-opacity duration-micro ease-enter animate-fade-in"
        >
          <div className="relative bg-[#111827] dark:bg-[#1D212C] text-white dark:text-[#E6E8EE] text-[11px] font-medium px-2.5 py-1 rounded shadow-lg tracking-normal leading-snug text-center whitespace-normal break-words border border-transparent dark:border-[#2A2F3D]">
            {content}
            {/* Arrow */}
            <span 
              className={`absolute w-0 h-0 border-x-[4px] border-x-transparent ${
                coords.showBelow 
                  ? '-top-1 border-b-[4px] border-b-[#111827] dark:border-b-[#1D212C]' 
                  : '-bottom-1 border-t-[4px] border-t-[#111827] dark:border-t-[#1D212C]'
              }`}
              style={{
                left: `calc(50% + ${coords.arrowOffset}px)`,
                transform: 'translateX(-50%)'
              }}
              aria-hidden="true"
            />
          </div>
        </div>,
        document.body
      )}
    </span>
  );
}
