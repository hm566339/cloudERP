import React from 'react';
import Button from '../../../../components/common/Button.jsx';

export function CreateWorkflowModal({
  isOpen,
  name,
  description,
  triggerType,
  folder = 'General',
  customFolderName = '',
  availableFolders = ['Sales', 'Purchase', 'Expenses', 'CRM', 'General'],
  creating,
  error,
  onNameChange,
  onDescriptionChange,
  onTriggerTypeChange,
  onFolderChange,
  onCustomFolderNameChange,
  onClose,
  onSubmit,
}) {
  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-zinc-900/50 backdrop-blur-xs">
      <div className="w-full max-w-md bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-xl shadow-xl flex flex-col p-6 space-y-4 animate-in fade-in zoom-in-95 duration-150">
        <div>
          <h3 className="text-base font-bold text-zinc-900 dark:text-[#E6E8EE]">
            Create Automation Workflow
          </h3>
          <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] mt-0.5">
            Define basic metadata and choose an entry trigger.
          </p>
        </div>

        {error && (
          <div className="p-3 bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 rounded-lg text-xs text-rose-600 dark:text-rose-400">
            {error}
          </div>
        )}

        <form onSubmit={onSubmit} className="space-y-3.5">
          <div className="space-y-1">
            <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
              Workflow Name <span className="text-rose-500">*</span>
            </label>
            <input
              type="text"
              required
              placeholder="e.g., High-Value Sales Order Approval"
              value={name}
              onChange={(e) => onNameChange?.(e.target.value)}
              className="w-full h-9 px-3 text-xs bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-zinc-900 dark:text-[#E6E8EE] placeholder:text-zinc-400 dark:placeholder:text-[#6B7184] focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/20 focus:border-[var(--color-primary)]"
            />
          </div>

          <div className="space-y-1">
            <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
              Description
            </label>
            <textarea
              rows={3}
              placeholder="Describe when and why this workflow runs..."
              value={description}
              onChange={(e) => onDescriptionChange?.(e.target.value)}
              className="w-full p-2.5 text-xs bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-zinc-900 dark:text-[#E6E8EE] placeholder:text-zinc-400 dark:placeholder:text-[#6B7184] focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/20 focus:border-[var(--color-primary)] font-sans"
            />
          </div>

          <div className="space-y-1">
            <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
              Entry Trigger Type
            </label>
            <select
              value={triggerType}
              onChange={(e) => onTriggerTypeChange?.(e.target.value)}
              className="w-full h-9 px-3 text-xs bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-zinc-900 dark:text-[#E6E8EE] focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/20 focus:border-[var(--color-primary)]"
            >
              <option value="ERP_EVENT">ERP Domain Event (e.g. Sales, Purchase, Expenses)</option>
              <option value="WEBHOOK">Inbound Webhook</option>
              <option value="SCHEDULE">Periodic Schedule (Cron)</option>
              <option value="MANUAL">Manual Trigger Only</option>
            </select>
          </div>

          <div className="space-y-1">
            <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
              Folder / Module
            </label>
            <select
              value={folder}
              onChange={(e) => onFolderChange?.(e.target.value)}
              className="w-full h-9 px-3 text-xs bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-zinc-900 dark:text-[#E6E8EE] focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/20 focus:border-[var(--color-primary)]"
            >
              {availableFolders.map((f) => (
                <option key={f} value={f}>
                  {f}
                </option>
              ))}
              <option value="__CUSTOM__">+ Create New Folder...</option>
            </select>
          </div>

          {folder === '__CUSTOM__' && (
            <div className="space-y-1">
              <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
                New Folder Name <span className="text-rose-500">*</span>
              </label>
              <input
                type="text"
                required
                placeholder="e.g., Inventory & Logistics"
                value={customFolderName}
                onChange={(e) => onCustomFolderNameChange?.(e.target.value)}
                className="w-full h-9 px-3 text-xs bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-zinc-900 dark:text-[#E6E8EE] placeholder:text-zinc-400 dark:placeholder:text-[#6B7184] focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]/20 focus:border-[var(--color-primary)]"
              />
            </div>
          )}

          <div className="pt-3 flex justify-end gap-2">
            <Button type="button" variant="secondary" size="md" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" size="md" loading={creating} disabled={creating}>
              {creating ? 'Creating...' : 'Create & Open Canvas'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}

export default CreateWorkflowModal;
