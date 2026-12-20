import React from 'react';
import { TrendingUp, TrendingDown, Minus, Activity } from 'lucide-react';
import { SkeletonBox } from './SkeletonLoader';

const CARD_VARIANTS = {
  default: {
    icon: 'bg-primary/10 dark:bg-[#4C8DFF]/15 text-primary dark:text-[#4C8DFF]',
    border: 'border-l-primary-400 dark:border-l-[#4C8DFF]',
    badge: 'text-primary dark:text-[#4C8DFF] bg-primary/10 dark:bg-[#4C8DFF]/15',
  },
  success: {
    icon: 'bg-emerald-50 dark:bg-[#34C38F]/15 text-emerald-600 dark:text-[#34C38F]',
    border: 'border-l-emerald-400 dark:border-l-[#34C38F]',
    badge: 'text-emerald-600 dark:text-[#34C38F] bg-emerald-50 dark:bg-[#34C38F]/15',
  },
  warning: {
    icon: 'bg-amber-50 dark:bg-[#F5B544]/15 text-amber-600 dark:text-[#F5B544]',
    border: 'border-l-amber-400 dark:border-l-[#F5B544]',
    badge: 'text-amber-600 dark:text-[#F5B544] bg-amber-50 dark:bg-[#F5B544]/15',
  },
  danger: {
    icon: 'bg-red-50 dark:bg-[#F0616D]/15 text-red-600 dark:text-[#F0616D]',
    border: 'border-l-red-400 dark:border-l-[#F0616D]',
    badge: 'text-red-600 dark:text-[#F0616D] bg-red-50 dark:bg-[#F0616D]/15',
  },
  info: {
    icon: 'bg-sky-50 dark:bg-[#38BDF8]/15 text-sky-600 dark:text-[#38BDF8]',
    border: 'border-l-sky-400 dark:border-l-[#38BDF8]',
    badge: 'text-sky-600 dark:text-[#38BDF8] bg-sky-50 dark:bg-[#38BDF8]/15',
  },
};

function StatCard({
  label,
  title,
  value,
  icon = Activity,
  trend = null, // null | 'up' | 'down' | 'neutral'
  trendValue = null, // e.g. "+12.5%"
  change = null,
  variant = 'default',
  loading = false,
  subtitle = null,
  description = null,
  compact = false,
}) {
  const styles = CARD_VARIANTS[variant] || CARD_VARIANTS.default;

  if (loading) {
    return (
      <div className="card p-4 border-l-[2.4px] border-l-[#D5D8CA] dark:border-l-[#2A2F3D] bg-[#F7F7F0] dark:bg-[#161922] border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-none">
        <div className="flex items-start justify-between mb-3">
          <SkeletonBox className="w-8 h-8 rounded-xl" />
          <SkeletonBox className="w-16 h-5 rounded-lg" />
        </div>
        <SkeletonBox className="w-24 h-6 rounded-lg mb-1.5" />
        <SkeletonBox className="w-20 h-3 rounded-full" />
      </div>
    );
  }

  const TrendIcon = trend === 'up' ? TrendingUp : trend === 'down' ? TrendingDown : Minus;
  const effectiveTrendValue = trendValue || change;
  const effectiveSubtitle = subtitle || description;

  const renderIcon = () => {
    if (React.isValidElement(icon)) {
      return icon;
    }
    const IconComponent = icon || Activity;
    return <IconComponent size={compact ? 14 : 15} />;
  };

  if (compact) {
    return (
      <div
        className={`
        card px-3 py-2.5 cursor-default min-w-0 bg-[var(--color-surface)] border border-[var(--color-border)] rounded-none
        border-l-[2.5px] ${styles.border}
        transition-colors duration-150 flex items-center gap-2.5
        `}
      >
        <div className={`w-7 h-7 rounded-md ${styles.icon} flex items-center justify-center flex-shrink-0`}>
          {renderIcon()}
        </div>
        <div className="min-w-0 flex-1">
          <p className="text-[11px] font-medium text-[var(--color-text-secondary)] truncate leading-tight">
            {label || title}
          </p>
          <p className="text-base font-bold text-[var(--color-text-primary)] leading-tight tracking-tight mt-0.5 truncate">
            {value}
          </p>
        </div>
        {trend && effectiveTrendValue && (
          <div className={`flex items-center gap-0.5 px-1.5 py-0.5 rounded text-[10px] font-semibold shrink-0 ${styles.badge}`}>
            <TrendIcon size={10} />
            {effectiveTrendValue}
          </div>
        )}
      </div>
    );
  }

  return (
    <div
      className={`
      card p-3.5 cursor-default min-w-0 bg-[var(--color-surface)] border border-[var(--color-border)] rounded-none
      border-l-[2.5px] ${styles.border}
      transition-colors duration-150
      `}
    >
      <div className="flex items-center justify-between mb-1.5">
        <div className={`w-7 h-7 rounded-lg ${styles.icon} flex items-center justify-center flex-shrink-0`}>
          {renderIcon()}
        </div>

        {trend && effectiveTrendValue && (
          <div className={`flex items-center gap-1 px-1.5 py-0.5 rounded-md text-[10px] font-semibold ${styles.badge}`}>
            <TrendIcon size={10} />
            {effectiveTrendValue}
          </div>
        )}
      </div>

      <p className="text-lg font-bold text-[var(--color-text-primary)] leading-tight mb-0.5 tracking-tight">
        {value}
      </p>
      <p className="text-xs font-medium text-[var(--color-text-secondary)] truncate">{label || title}</p>

      {effectiveSubtitle && (
        <p className="text-[11px] text-[var(--color-text-muted)] mt-0.5 truncate">{effectiveSubtitle}</p>
      )}
    </div>
  );
}

export default React.memo(StatCard);
