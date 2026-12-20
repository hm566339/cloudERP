import React from 'react';
import { Link } from 'react-router-dom';
import { Layers, ChevronRight } from 'lucide-react';

function NavigationCard({ items = [] }) {
  if (!items || items.length === 0) return null;

  return (
    <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-0 border-b border-[var(--color-border)]">
      {items.map((nav, idx) => {
        const Icon = nav.icon || Layers;
        return (
          <Link
            key={nav.id || idx}
            to={nav.path || '#'}
            className="flex items-center justify-between gap-2 px-3 py-2.5 rounded-none bg-[var(--color-surface)] border-r border-b border-[var(--color-border)] hover:bg-[var(--color-surface-2)]/60 transition-colors group min-w-0"
          >
            <div className="flex items-center gap-2.5 min-w-0">
              <div className="w-7 h-7 rounded-lg bg-[var(--color-surface-2)] border border-[var(--color-border)] flex items-center justify-center text-[var(--color-primary)] shrink-0">
                <Icon size={14} />
              </div>
              <span className="text-xs font-semibold text-[var(--color-text-primary)] truncate">
                {nav.title}
              </span>
            </div>
            <ChevronRight size={13} className="text-[var(--color-text-muted)] opacity-0 group-hover:opacity-100 transition-opacity shrink-0" />
          </Link>
        );
      })}
    </div>
  );
}

export default React.memo(NavigationCard);
