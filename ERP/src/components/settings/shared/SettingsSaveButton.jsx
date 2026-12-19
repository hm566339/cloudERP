import React from 'react';
import { Save, Check } from 'lucide-react';

export function SettingsSaveButton({ onClick, isSaving = false, isSuccess = false, disabled = false, inline = false, label = "Save Changes" }) {
  const button = (
    <button
      type="button"
      onClick={onClick}
      disabled={isSaving || disabled}
      className={`flex items-center gap-1.5 px-4 py-1.5 text-white text-xs sm:text-sm font-medium rounded-md transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 disabled:opacity-60 disabled:cursor-not-allowed cursor-pointer ${
        isSuccess
          ? 'bg-emerald-600 hover:bg-emerald-700 focus-visible:ring-emerald-500'
          : 'bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] focus-visible:ring-[var(--color-primary)]'
      }`}
    >
      {isSuccess ? <Check size={15} /> : <Save size={15} />}
      {isSaving ? "Saving..." : isSuccess ? "Saved!" : label}
    </button>
  );

  if (inline) return button;

  return (
    <div className="flex justify-end px-3 py-2.5 border-t border-[var(--color-border)] bg-[var(--color-surface-2)]/40">
      {button}
    </div>
  );
}
