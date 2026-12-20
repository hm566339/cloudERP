import React, { useRef, useState, useEffect, useCallback } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';

/**
 * GPU-Composited Sticky Horizontal Scroll Card Rail:
 * - Pins the entire block (header + horizontal cards + footer) in the viewport.
 * - Uses frame-rate-independent exponential damping + GPU `translate3d`
 *   so horizontal card gliding is ultra-smooth (60/120fps) with zero scroll jitter.
 */
export default function HorizontalCardRail({
  children,
  header = null,
  footer = null,
  ariaLabel = 'Horizontal card carousel',
  scrollAmount = 360,
  stickyTopClass = 'top-20 sm:top-24',
  onScrollProgress = null,
  className = '',
}) {
  const runwayRef = useRef(null);
  const stickyRef = useRef(null);
  const viewportRef = useRef(null);
  const trackRef = useRef(null);
  const progressBarRef = useRef(null);

  const [maxScroll, setMaxScroll] = useState(0);
  const [stickyHeight, setStickyHeight] = useState(0);
  const [canScrollLeft, setCanScrollLeft] = useState(false);
  const [canScrollRight, setCanScrollRight] = useState(false);

  const onScrollProgressRef = useRef(onScrollProgress);
  onScrollProgressRef.current = onScrollProgress;

  const measureDimensions = useCallback(() => {
    const viewport = viewportRef.current;
    const track = trackRef.current;
    const sticky = stickyRef.current;
    if (!viewport || !track || !sticky) return;

    const max = Math.max(0, track.scrollWidth - viewport.clientWidth);
    const cleanMax = max > 24 ? max : 0;
    setMaxScroll(cleanMax);
    setStickyHeight(sticky.offsetHeight);
    setCanScrollRight(cleanMax > 0);
  }, []);

  useEffect(() => {
    measureDimensions();
    const timer = setTimeout(measureDimensions, 150);

    let ro = null;
    if (typeof ResizeObserver !== 'undefined') {
      ro = new ResizeObserver(measureDimensions);
      if (viewportRef.current) ro.observe(viewportRef.current);
      if (trackRef.current) ro.observe(trackRef.current);
      if (stickyRef.current) ro.observe(stickyRef.current);
    }
    window.addEventListener('resize', measureDimensions, { passive: true });

    return () => {
      clearTimeout(timer);
      if (ro) ro.disconnect();
      window.removeEventListener('resize', measureDimensions);
    };
  }, [measureDimensions, children, header, footer]);

  useEffect(() => {
    let rafId = null;
    let targetX = 0;
    let currentX = 0;
    let lastTime = 0;
    let isAnimating = false;
    let lastLeftState = false;
    let lastRightState = maxScroll > 8;

    const applyVisuals = (x, max) => {
      const track = trackRef.current;
      const bar = progressBarRef.current;
      if (track) {
        track.style.transform = `translate3d(${-x.toFixed(2)}px, 0, 0)`;
      }
      const progress = max > 0 ? Math.min(1, Math.max(0, x / max)) : 0;
      if (bar) {
        bar.style.transform = `scaleX(${Math.max(0.08, progress).toFixed(4)})`;
      }

      const nextLeft = x > 8;
      const nextRight = x < max - 8;
      if (nextLeft !== lastLeftState) {
        lastLeftState = nextLeft;
        setCanScrollLeft(nextLeft);
      }
      if (nextRight !== lastRightState) {
        lastRightState = nextRight;
        setCanScrollRight(nextRight);
      }

      if (typeof onScrollProgressRef.current === 'function') {
        onScrollProgressRef.current(progress);
      }
    };

    const computeTarget = () => {
      const runway = runwayRef.current;
      const sticky = stickyRef.current;
      const viewport = viewportRef.current;
      const track = trackRef.current;
      if (!runway || !sticky || !viewport || !track) return null;

      const max = Math.max(0, track.scrollWidth - viewport.clientWidth);
      if (max <= 24) return { target: 0, max: 0 };

      const stickyOffset = parseFloat(window.getComputedStyle(sticky).top) || 80;
      const rect = runway.getBoundingClientRect();
      const scrolledPastPin = stickyOffset - rect.top;
      return {
        target: Math.min(max, Math.max(0, scrolledPastPin)),
        max,
      };
    };

    const animateStep = (now) => {
      const dt = lastTime ? Math.min(0.05, (now - lastTime) / 1000) : 0.016;
      lastTime = now;

      const res = computeTarget();
      if (!res || res.max === 0) {
        applyVisuals(0, 0);
        isAnimating = false;
        rafId = null;
        return;
      }

      targetX = res.target;
      const diff = targetX - currentX;

      if (Math.abs(diff) < 0.35) {
        currentX = targetX;
        applyVisuals(currentX, res.max);
        isAnimating = false;
        lastTime = 0;
        rafId = null;
        return;
      }

      // Frame-rate-independent exponential damping (silky on 60Hz, 120Hz, 144Hz)
      const smoothFactor = 1 - Math.exp(-9.5 * dt);
      currentX += diff * smoothFactor;
      applyVisuals(currentX, res.max);

      rafId = window.requestAnimationFrame(animateStep);
    };

    const scheduleSync = () => {
      const res = computeTarget();
      if (!res || res.max === 0) return;
      targetX = res.target;

      if (!isAnimating) {
        isAnimating = true;
        lastTime = 0;
        rafId = window.requestAnimationFrame(animateStep);
      }
    };

    const init = computeTarget();
    if (init) {
      targetX = init.target;
      currentX = init.target;
      applyVisuals(currentX, init.max);
    }

    window.addEventListener('scroll', scheduleSync, { capture: true, passive: true });
    document.addEventListener('scroll', scheduleSync, { capture: true, passive: true });
    window.addEventListener('wheel', scheduleSync, { passive: true });
    window.addEventListener('touchmove', scheduleSync, { passive: true });

    return () => {
      window.removeEventListener('scroll', scheduleSync, { capture: true });
      document.removeEventListener('scroll', scheduleSync, { capture: true });
      window.removeEventListener('wheel', scheduleSync);
      window.removeEventListener('touchmove', scheduleSync);
      if (rafId !== null) window.cancelAnimationFrame(rafId);
    };
  }, [maxScroll]);

  const scrollByDirection = (direction) => {
    if (maxScroll > 24) {
      window.scrollBy({
        top: direction * scrollAmount,
        behavior: 'smooth',
      });
    }
  };

  return (
    <div
      ref={runwayRef}
      className={`relative ${className}`}
      style={maxScroll > 0 && stickyHeight > 0 ? { minHeight: `${stickyHeight + maxScroll}px` } : undefined}
    >
      <div
        ref={stickyRef}
        className={`sticky ${stickyTopClass} z-10`}
      >
        {/* Optional Parent Header */}
        {header}

        {/* Controls & Progress Row */}
        <div className="flex items-center justify-between gap-4 mb-2.5">
          <div className="flex items-center gap-3 min-w-0">
            <span className="text-[11px] font-mono text-[#6D7E8F] dark:text-[#8B9BB4] whitespace-nowrap">
              {maxScroll > 0 ? 'Scroll to glide cards →' : 'All cards visible'}
            </span>
            {maxScroll > 0 && (
              <div className="hidden sm:block w-28 h-1.5 rounded-full bg-[#CBD3DC] dark:bg-[#343A43] overflow-hidden">
                <div
                  ref={progressBarRef}
                  className="h-full bg-[#34B68A] rounded-full origin-left will-change-transform"
                  style={{ transform: 'scaleX(0.08)' }}
                />
              </div>
            )}
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => scrollByDirection(-1)}
              disabled={!canScrollLeft}
              aria-label="Scroll left"
              className={`w-8 h-8 rounded-xl border flex items-center justify-center transition-colors ${
                canScrollLeft
                  ? 'bg-[#F6F8FA] dark:bg-[#22262C] border-[#CBD3DC] dark:border-[#343A43] text-[#344454] dark:text-[#E5E7EB] hover:border-[#34B68A] dark:hover:border-[#34B68A] hover:shadow-sm cursor-pointer'
                  : 'bg-[#F6F8FA]/40 dark:bg-[#22262C]/40 border-[#CBD3DC]/50 dark:border-[#343A43]/40 text-[#9CAAB7] dark:text-[#6D7E8F] cursor-not-allowed'
              }`}
            >
              <ChevronLeft size={16} />
            </button>
            <button
              type="button"
              onClick={() => scrollByDirection(1)}
              disabled={!canScrollRight}
              aria-label="Scroll right"
              className={`w-8 h-8 rounded-xl border flex items-center justify-center transition-colors ${
                canScrollRight
                  ? 'bg-[#F6F8FA] dark:bg-[#22262C] border-[#CBD3DC] dark:border-[#343A43] text-[#344454] dark:text-[#E5E7EB] hover:border-[#34B68A] dark:hover:border-[#34B68A] hover:shadow-sm cursor-pointer'
                  : 'bg-[#F6F8FA]/40 dark:bg-[#22262C]/40 border-[#CBD3DC]/50 dark:border-[#343A43]/40 text-[#9CAAB7] dark:text-[#6D7E8F] cursor-not-allowed'
              }`}
            >
              <ChevronRight size={16} />
            </button>
          </div>
        </div>

        {/* GPU-Composited Horizontal Viewport with Soft Edge Fade */}
        <div
          ref={viewportRef}
          role="region"
          aria-label={ariaLabel}
          className={`overflow-hidden pb-3 pt-1 ${
            maxScroll > 0
              ? 'px-2 [mask-image:linear-gradient(to_right,transparent,black_20px,black_calc(100%-28px),transparent)]'
              : ''
          }`}
        >
          <div
            ref={trackRef}
            className="flex gap-5 sm:gap-6 w-max will-change-transform"
          >
            {children}
          </div>
        </div>

        {/* Optional Parent Footer */}
        {footer}
      </div>
    </div>
  );
}
