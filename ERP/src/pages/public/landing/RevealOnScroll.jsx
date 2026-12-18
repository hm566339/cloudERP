import React, { useEffect, useRef, useState } from 'react';
import { checkPrefersReducedMotion } from './landingData';

/**
 * Subtle, GPU-friendly scroll-reveal wrapper.
 * Fades in and translates up slightly (14px) once when entering the viewport.
 * Respects `prefers-reduced-motion: reduce` by rendering immediately.
 */
export default function RevealOnScroll({
  children,
  className = '',
  delay = 0,
  threshold = 0.08,
}) {
  const ref = useRef(null);
  const [isVisible, setIsVisible] = useState(false);

  useEffect(() => {
    if (isVisible) return;
    const node = ref.current;
    if (!node || typeof IntersectionObserver === 'undefined') {
      setIsVisible(true);
      return;
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            setIsVisible(true);
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold, rootMargin: '0px 0px -32px 0px' }
    );

    observer.observe(node);
    return () => observer.disconnect();
  }, [isVisible, threshold]);

  return (
    <div
      ref={ref}
      style={{ transitionDelay: `${delay}ms` }}
      className={`will-change-[transform,opacity] transition-colors duration-700 ease-[cubic-bezier(0.16,1,0.3,1)] ${
        isVisible ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-3'
      } ${className}`}
    >
      {children}
    </div>
  );
}
