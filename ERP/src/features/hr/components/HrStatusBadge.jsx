import React from 'react';

const STATUS_STYLES = {
  ACTIVE: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-400',
  APPROVED: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-400',
  PAID: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/50 dark:text-emerald-300 border border-emerald-500/30',
  SYNCED: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-400',
  PRESENT: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-400',
  VERIFIED: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-400',
  COMPLETED: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-400',

  PENDING: 'bg-amber-100 text-amber-800 dark:bg-amber-950/40 dark:text-amber-300',
  PENDING_APPROVAL: 'bg-amber-100 text-amber-800 dark:bg-amber-950/40 dark:text-amber-300',
  SUBMITTED: 'bg-blue-100 text-blue-700 dark:bg-blue-950/40 dark:text-blue-400',
  PROCESSING: 'bg-blue-100 text-blue-700 dark:bg-blue-950/40 dark:text-blue-400',
  CALCULATED: 'bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:bg-[var(--color-primary-light)] dark:text-[var(--color-primary)]',
  DRAFT: 'bg-zinc-100 text-zinc-700 dark:bg-[#1C202B] dark:text-[#A0A6B5]',
  ON_HOLD: 'bg-amber-100 text-amber-800 dark:bg-amber-950/40 dark:text-amber-300',

  REJECTED: 'bg-rose-100 text-rose-700 dark:bg-rose-950/40 dark:text-rose-400',
  CANCELLED: 'bg-rose-100 text-rose-700 dark:bg-rose-950/40 dark:text-rose-400',
  FAILED: 'bg-rose-100 text-rose-700 dark:bg-rose-950/40 dark:text-rose-400',
  DEAD_LETTER: 'bg-rose-100 text-rose-800 dark:bg-rose-950/50 dark:text-rose-300 border border-rose-500/30',
  REVERSED: 'bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:bg-[var(--color-primary-light)] dark:text-[var(--color-primary)]',
  ABSENT: 'bg-rose-100 text-rose-700 dark:bg-rose-950/40 dark:text-rose-400',
  INACTIVE: 'bg-zinc-100 text-zinc-600 dark:bg-[#1C202B] dark:text-zinc-400',
};

export default function HrStatusBadge({ status, label }) {
  const normalized = String(status || 'DRAFT').toUpperCase();
  const style = STATUS_STYLES[normalized] || 'bg-zinc-100 text-zinc-700 dark:bg-[#1C202B] dark:text-[#A0A6B5]';
  const text = label || normalized.replace(/_/g, ' ');

  return (
    <span className={`inline-flex items-center px-2 py-0.5 rounded text-[11px] font-bold uppercase tracking-wider ${style}`}>
      {text}
    </span>
  );
}
