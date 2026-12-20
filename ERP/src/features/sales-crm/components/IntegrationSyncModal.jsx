import React, { useState, useEffect, useMemo } from 'react';
import { Calendar, Clock, RotateCw, AlertCircle, Info } from 'lucide-react';
import Modal from '../../../components/common/Modal';
import {
  formatLocalDate,
  getSyncPresetRange,
  validateSyncDateRange,
} from '../utils/integrationSyncHelpers';

const IntegrationSyncModal = ({
  isOpen,
  onClose,
  integration,
  isSyncing = false,
  apiError = null,
  onConfirmSync,
}) => {
  const [preset, setPreset] = useState('today');
  const [fromDate, setFromDate] = useState(() => formatLocalDate());
  const [toDate, setToDate] = useState(() => formatLocalDate());
  const [localError, setLocalError] = useState(null);

  useEffect(() => {
    if (isOpen) {
      const range = getSyncPresetRange('today');
      setPreset('today');
      setFromDate(range.fromDate);
      setToDate(range.toDate);
      setLocalError(null);
    }
  }, [isOpen, integration?.id, integration?.integrationId]);

  const providerCode = String(
    integration?.providerCode || integration?.channelCode || 'INTEGRATION'
  ).toUpperCase();
  const integrationName =
    integration?.integrationName || integration?.connectionName || 'Lead Integration';
  const isTradeIndia = providerCode.includes('TRADEINDIA');

  const validation = useMemo(
    () => validateSyncDateRange(fromDate, toDate),
    [fromDate, toDate]
  );

  const integrationId = integration?.id || integration?.integrationId || null;

  const handleSelectPreset = (nextPreset) => {
    setLocalError(null);
    setPreset(nextPreset);
    const range = getSyncPresetRange(nextPreset);
    setFromDate(range.fromDate);
    setToDate(range.toDate);
  };

  const handleFromChange = (val) => {
    setLocalError(null);
    setPreset('custom');
    setFromDate(val);
    if (!toDate || val > toDate) {
      setToDate(val);
    }
  };

  const handleToChange = (val) => {
    setLocalError(null);
    setPreset('custom');
    setToDate(val);
  };

  const handleSubmit = (e) => {
    if (e?.preventDefault) e.preventDefault();
    if (!validation.valid || isSyncing) return;
    if (!integrationId) {
      setLocalError('Integration ID is missing. Close and reopen the sync modal from the integration row.');
      return;
    }
    setLocalError(null);
    onConfirmSync?.({
      integrationId,
      fromDate,
      toDate,
      date: fromDate === toDate ? fromDate : undefined,
    });
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={isSyncing ? undefined : onClose}
      onSave={validation.valid && !isSyncing ? handleSubmit : undefined}
      title={`Sync ${integrationName}`}
      maxWidth="max-w-lg"
    >
      <form noValidate onSubmit={handleSubmit} className="space-y-4">
        <div className="flex items-start gap-2.5 p-3 rounded-lg bg-amber-50/80 dark:bg-amber-950/20 border border-amber-200/80 dark:border-amber-800/40 text-xs text-amber-800 dark:text-amber-300">
          <Info size={16} className="shrink-0 mt-0.5 text-amber-600 dark:text-amber-400" />
          <div className="space-y-1">
            <p className="font-semibold">
              {isTradeIndia
                ? 'TradeIndia enforces a maximum 24-hour window per inquiry sync.'
                : 'Select the date window to pull inquiries.'}
            </p>
            <p className="text-[11px] opacity-90">
              Each sync runs in 24-hour windows (same-day or up to 1 day gap). To fetch leads across multiple days, sync each 24-hour window one at a time.
            </p>
          </div>
        </div>

        {/* Quick Presets */}
        <div>
          <label className="block text-xs font-semibold text-zinc-700 dark:text-[#A3AAB8] mb-2">
            Quick Presets
          </label>
          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => handleSelectPreset('today')}
              className={`flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg text-xs font-semibold border transition-colors ${
                preset === 'today'
                  ? 'bg-primary text-white border-primary'
                  : 'bg-zinc-50 dark:bg-[#151822] text-zinc-700 dark:text-[#E6E8EE] border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-100 dark:hover:bg-[#222736]'
              }`}
            >
              <Calendar size={14} />
              Today
            </button>
            <button
              type="button"
              onClick={() => handleSelectPreset('last24h')}
              className={`flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg text-xs font-semibold border transition-colors ${
                preset === 'last24h'
                  ? 'bg-primary text-white border-primary'
                  : 'bg-zinc-50 dark:bg-[#151822] text-zinc-700 dark:text-[#E6E8EE] border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-100 dark:hover:bg-[#222736]'
              }`}
            >
              <Clock size={14} />
              Last 24 Hours
            </button>
          </div>
        </div>

        {/* Custom Date Inputs */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label
              htmlFor="sync-from-date"
              className="block text-xs font-semibold text-zinc-700 dark:text-[#A3AAB8] mb-1.5"
            >
              From Date
            </label>
            <input
              id="sync-from-date"
              type="date"
              value={fromDate}
              onChange={(e) => handleFromChange(e.target.value)}
              className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#151822] text-zinc-900 dark:text-[#E6E8EE] focus:outline-none focus:ring-2 focus:ring-primary/30"
              required
            />
          </div>
          <div>
            <label
              htmlFor="sync-to-date"
              className="block text-xs font-semibold text-zinc-700 dark:text-[#A3AAB8] mb-1.5"
            >
              To Date
            </label>
            <input
              id="sync-to-date"
              type="date"
              value={toDate}
              min={fromDate || undefined}
              onChange={(e) => handleToChange(e.target.value)}
              className="w-full px-3 py-2 text-xs rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#151822] text-zinc-900 dark:text-[#E6E8EE] focus:outline-none focus:ring-2 focus:ring-primary/30"
              required
            />
          </div>
        </div>

        {!validation.valid && (
          <div className="flex items-start gap-2 p-2.5 rounded-lg bg-rose-50 dark:bg-rose-950/30 border border-rose-200 dark:border-rose-800/50 text-xs text-rose-700 dark:text-rose-300">
            <AlertCircle size={15} className="shrink-0 mt-0.5" />
            <span>{validation.error}</span>
          </div>
        )}

        {localError && (
          <div className="flex items-start gap-2 p-2.5 rounded-lg bg-rose-50 dark:bg-rose-950/30 border border-rose-200 dark:border-rose-800/50 text-xs text-rose-700 dark:text-rose-300">
            <AlertCircle size={15} className="shrink-0 mt-0.5" />
            <span>{localError}</span>
          </div>
        )}

        {apiError && (
          <div className="flex items-start justify-between gap-2 p-2.5 rounded-lg bg-rose-50 dark:bg-rose-950/30 border border-rose-200 dark:border-rose-800/50 text-xs text-rose-700 dark:text-rose-300">
            <div className="flex items-start gap-2 min-w-0">
              <AlertCircle size={15} className="shrink-0 mt-0.5" />
              <span className="break-words">{apiError}</span>
            </div>
            {validation.valid && (
              <button
                type="button"
                disabled={isSyncing}
                onClick={handleSubmit}
                className="shrink-0 inline-flex items-center gap-1 px-2 py-1 rounded bg-rose-600 hover:bg-rose-700 text-white text-[11px] font-semibold disabled:opacity-50"
              >
                <RotateCw size={11} className={isSyncing ? 'animate-spin' : ''} />
                Retry
              </button>
            )}
          </div>
        )}

        <div className="flex items-center justify-end gap-2 pt-2 border-t border-zinc-100 dark:border-[#2A2F3D]">
          <button
            type="button"
            disabled={isSyncing}
            onClick={onClose}
            className="px-3.5 py-2 text-xs font-semibold rounded-lg border border-zinc-200 dark:border-[#2A2F3D] text-zinc-700 dark:text-[#E6E8EE] hover:bg-zinc-50 dark:hover:bg-[#222736] disabled:opacity-50"
          >
            Cancel
          </button>
          <button
            type="submit"
            onClick={handleSubmit}
            disabled={!validation.valid || isSyncing}
            className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold rounded-lg bg-primary text-white hover:bg-primary/90 disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
          >
            <RotateCw size={14} className={isSyncing ? 'animate-spin' : ''} />
            {isSyncing ? 'Syncing...' : 'Start Sync'}
          </button>
        </div>
      </form>
    </Modal>
  );
};

export default IntegrationSyncModal;
