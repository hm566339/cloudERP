import React, { useState, useEffect } from 'react';
import { X, History, RotateCcw, Check, Clock, User, AlertCircle } from 'lucide-react';
import automationApi from '../../api/automationApi.js';
import { confirmDialog } from '../../../../utils/confirmDialog.jsx';
import { useAppDispatch } from '../../../../app/hooks.js';
import { addAlert } from '../../../notifications/notificationSlice.js';

export function VersionHistoryModal({
  workflowId,
  currentPublishedVersion,
  companyId,
  isOpen,
  onClose,
  onRollbackSuccess,
}) {
  const dispatch = useAppDispatch();
  const [versions, setVersions] = useState([]);
  const [loading, setLoading] = useState(false);
  const [rollingBack, setRollingBack] = useState(null);
  const [error, setError] = useState(null);

  const fetchVersions = async () => {
    if (!workflowId) return;
    setLoading(true);
    setError(null);
    try {
      const res = await automationApi.getVersionHistory(workflowId, { companyId });
      const list = res?.data || res || [];
      setVersions(list);
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to load version history');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen) {
      fetchVersions();
    }
  }, [isOpen, workflowId]);

  if (!isOpen) return null;

  const handleRollback = async (versionNumber) => {
    const confirmed = await confirmDialog({
      title: `Rollback to Version ${versionNumber}?`,
      message: `Are you sure you want to rollback to Version ${versionNumber}?`,
      details: 'Your current draft will be replaced with this version snapshot.',
      confirmLabel: 'Yes, Rollback',
      cancelLabel: 'Cancel',
      isDestructive: true,
    });
    if (!confirmed) return;

    setRollingBack(versionNumber);
    setError(null);
    try {
      await automationApi.rollbackToVersion(workflowId, versionNumber, { companyId });
      dispatch(
        addAlert({
          type: 'success',
          message: `Rolled back draft to Version ${versionNumber}.`,
        })
      );
      if (onRollbackSuccess) onRollbackSuccess(versionNumber);
      onClose();
    } catch (err) {
      const errMsg = err?.response?.data?.message || err.message || 'Unknown rollback error';
      setError(`Rollback failed: ${errMsg}`);
      dispatch(addAlert({ type: 'error', message: `Rollback failed: ${errMsg}` }));
    } finally {
      setRollingBack(null);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-xs">
      <div className="w-full max-w-xl bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-2xl shadow-sm flex flex-col max-h-[85vh] animate-in fade-in zoom-in-95 duration-150">
        {/* Header */}
        <div className="p-4 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <div className="p-2 rounded-lg bg-indigo-50 dark:bg-indigo-950/60 text-indigo-600 dark:text-indigo-400">
              <History className="w-4 h-4" />
            </div>
            <div>
              <h3 className="text-sm font-semibold text-slate-800 dark:text-slate-100">
                Immutable Version History
              </h3>
              <p className="text-xs text-slate-400">
                Published snapshots are locked. Roll back to restore any past version.
              </p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Version List */}
        <div className="p-4 flex-1 overflow-y-auto space-y-3">
          {error && (
            <div className="p-3 bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 rounded-xl text-xs text-rose-600 dark:text-rose-400 flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" />
              {error}
            </div>
          )}

          {loading ? (
            <p className="text-center text-xs text-slate-400 py-8">Loading versions...</p>
          ) : versions.length === 0 ? (
            <div className="text-center py-8 text-xs text-slate-400 italic">
              No published versions yet. Publish your draft to create Version 1.
            </div>
          ) : (
            versions.map((v) => {
              const isCurrent = v.versionNumber === currentPublishedVersion;
              return (
                <div
                  key={v.id || v.versionNumber}
                  className={`p-3.5 rounded-xl border flex items-center justify-between transition-colors ${
                    isCurrent
                      ? 'bg-indigo-50/50 dark:bg-indigo-950/30 border-indigo-200 dark:border-indigo-800'
                      : 'bg-white dark:bg-slate-850 border-slate-200 dark:border-slate-800'
                  }`}
                >
                  <div className="space-y-1">
                    <div className="flex items-center gap-2">
                      <span className="font-bold text-xs text-slate-800 dark:text-slate-100">
                        Version {v.versionNumber}
                      </span>
                      {isCurrent && (
                        <span className="px-2 py-0.5 text-[10px] font-semibold bg-emerald-500/10 text-emerald-600 border border-emerald-500/20 rounded-full">
                          Currently Active
                        </span>
                      )}
                    </div>
                    <p className="text-xs text-slate-600 dark:text-slate-300">
                      {v.changeSummary || 'No change summary provided.'}
                    </p>
                    <div className="flex items-center gap-3 text-[10px] text-slate-400 pt-1">
                      <span className="flex items-center gap-1">
                        <Clock className="w-3 h-3" />
                        {new Date(v.publishedAt).toLocaleString()}
                      </span>
                      {v.publishedByUsername && (
                        <span className="flex items-center gap-1">
                          <User className="w-3 h-3" />
                          {v.publishedByUsername}
                        </span>
                      )}
                    </div>
                  </div>

                  {!isCurrent && (
                    <button
                      onClick={() => handleRollback(v.versionNumber)}
                      disabled={rollingBack === v.versionNumber}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-700 dark:text-slate-200 bg-slate-100 dark:bg-slate-800 hover:bg-indigo-50 hover:text-indigo-600 dark:hover:bg-indigo-950/60 rounded-lg transition-colors shrink-0"
                    >
                      <RotateCcw className="w-3.5 h-3.5" />
                      {rollingBack === v.versionNumber ? 'Rolling back...' : 'Rollback'}
                    </button>
                  )}
                </div>
              );
            })
          )}
        </div>

        {/* Footer */}
        <div className="p-3 border-t border-slate-100 dark:border-slate-800 flex justify-end">
          <button
            onClick={onClose}
            className="px-4 py-1.5 text-xs font-medium text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 rounded-lg transition-colors"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
}

export default VersionHistoryModal;
