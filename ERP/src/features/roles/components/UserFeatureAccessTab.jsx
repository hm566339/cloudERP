import React, { useState, useEffect, useCallback, useMemo } from "react";
import {
  ShieldAlert, ShieldCheck, Plus, RotateCcw, Search, Info, Key,
  CheckCircle2, XCircle, Layers, Save, AlertTriangle, X,
} from "lucide-react";
import { useAppDispatch } from "../../../app/hooks";
import { addAlert } from "../../notifications/notificationSlice";
import { useRBAC } from "../../../utils/rbac";
import {
  getUserFeatures, getUserActiveFeatures, getAllFeatures,
  grantUserFeature, revokeUserFeature, syncUserFeatures,
} from "../../../api/sso/feature";
import { SourceBadge, AllowedBadge } from "./PermissionBadges";

export default function FeatureAccessTab({ user, onRefresh }) {
  const dispatch = useAppDispatch();
  const { isAdmin } = useRBAC();

  const [isLoading, setIsLoading] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [userFeatures, setUserFeatures] = useState([]);
  const [activeCodes, setActiveCodes] = useState([]);
  const [allFeatures, setAllFeatures] = useState([]);

  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');

  const [showGrantSection, setShowGrantSection] = useState(false);
  const [selectedFeatureId, setSelectedFeatureId] = useState('');

  const [revokingFeature, setRevokingFeature] = useState(null);
  const [revokeReason, setRevokeReason] = useState('');

  const [syncMode, setSyncMode] = useState(false);
  const [syncSelectedCodes, setSyncSelectedCodes] = useState([]);

  const loadData = useCallback(async () => {
    if (!user?.id) return;
    setIsLoading(true);
    try {
      const [uFeatures, uActive, catalog] = await Promise.all([
        getUserFeatures(user.id),
        getUserActiveFeatures(user.id).catch(() => ({ activeFeatures: [] })),
        getAllFeatures(),
      ]);

      const userFeaturesArray = Array.isArray(uFeatures) ? uFeatures : [];
      const activeArray = Array.isArray(uActive?.activeFeatures)
        ? uActive.activeFeatures
        : userFeaturesArray.filter((f) => !f.revoked).map((f) => f.featureCode || f.code);

      setUserFeatures(userFeaturesArray);
      setActiveCodes(activeArray);
      setAllFeatures(Array.isArray(catalog) ? catalog : []);
      setSyncSelectedCodes(activeArray);
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to load user features' }));
    } finally {
      setIsLoading(false);
    }
  }, [user?.id, dispatch]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleGrant = async (e) => {
    e.preventDefault();
    if (!selectedFeatureId) return;
    const featureObj = allFeatures.find((f) => String(f.id) === String(selectedFeatureId));
    if (!featureObj) return;
    setIsSubmitting(true);
    try {
      await grantUserFeature(user.id, { featureCode: featureObj.code, featureId: featureObj.id });
      dispatch(addAlert({ type: 'success', message: `Feature "${featureObj.name}" granted` }));
      setSelectedFeatureId('');
      setShowGrantSection(false);
      await loadData();
      if (onRefresh) onRefresh();
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to grant feature' }));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleConfirmRevoke = async (e) => {
    e.preventDefault();
    if (!revokingFeature || !revokeReason.trim()) return;
    setIsSubmitting(true);
    try {
      await revokeUserFeature(user.id, {
        featureCode: revokingFeature.featureCode || revokingFeature.code,
        featureId: revokingFeature.featureId || revokingFeature.id,
        reason: revokeReason.trim(),
      });
      dispatch(addAlert({ type: 'success', message: `Feature "${revokingFeature.featureName || revokingFeature.featureCode}" revoked` }));
      setRevokingFeature(null);
      setRevokeReason('');
      await loadData();
      if (onRefresh) onRefresh();
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to revoke feature' }));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleBulkSync = async () => {
    setIsSubmitting(true);
    try {
      await syncUserFeatures(user.id, syncSelectedCodes);
      dispatch(addAlert({ type: 'success', message: 'User features synchronized' }));
      setSyncMode(false);
      await loadData();
      if (onRefresh) onRefresh();
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to sync features' }));
    } finally {
      setIsSubmitting(false);
    }
  };

  const filteredFeatures = userFeatures.filter((uf) => {
    if (statusFilter === 'ACTIVE' && uf.revoked) return false;
    if (statusFilter === 'REVOKED' && !uf.revoked) return false;
    if (!searchTerm) return true;
    const t = searchTerm.toLowerCase();
    return (
      uf.featureCode?.toLowerCase().includes(t) ||
      uf.featureName?.toLowerCase().includes(t) ||
      uf.moduleName?.toLowerCase().includes(t)
    );
  });

  const availableToGrant = allFeatures.filter((f) => !activeCodes.includes(f.code));

  return (
    <div className="space-y-4">
      {/* Toolbar */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3">
        <div className="flex items-center gap-2 flex-1">
          <div className="relative flex-1">
            <Search size={13} className="absolute left-3 top-1/2 -translate-y-1/2 text-zinc-400" />
            <input
              type="text"
              placeholder="Search feature codes, names, modules..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              className="w-full pl-8 pr-3 py-1.5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-xs font-medium text-zinc-800 dark:text-[#E6E8EE] outline-none focus:border-zinc-400 focus:ring-1 focus:ring-zinc-900/10/20"
            />
          </div>
          <div className="flex items-center bg-zinc-100 dark:bg-[#1D212C] p-0.5 rounded-lg text-xs font-medium text-zinc-600 dark:text-[#A0A6B5] shrink-0">
            {['ALL', 'ACTIVE', 'REVOKED'].map((f) => (
              <button
                key={f}
                onClick={() => setStatusFilter(f)}
                className={`px-2.5 py-1 rounded-md transition-colors ${statusFilter === f ? 'bg-white dark:bg-[#161922] text-zinc-900 dark:text-[#E6E8EE] shadow-2xs font-semibold' : 'hover:text-zinc-900 dark:hover:text-[#E6E8EE]'}`}
              >
                {f === 'ALL' ? 'All' : f === 'ACTIVE' ? `Active (${activeCodes.length})` : 'Revoked'}
              </button>
            ))}
          </div>
        </div>
        {isAdmin && !syncMode && (
          <div className="flex items-center gap-2 shrink-0">
            <button
              onClick={() => setSyncMode(true)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-50 dark:hover:bg-[#1D212C] text-zinc-700 dark:text-[#E6E8EE] rounded-lg text-xs font-semibold transition-colors shadow-2xs"
            >
              <RotateCcw size={13} /> Bulk Sync
            </button>
            <button
              onClick={() => setShowGrantSection(!showGrantSection)}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 bg-zinc-900 dark:bg-blue-600 hover:bg-zinc-800 dark:hover:bg-blue-700 text-white rounded-lg text-xs font-semibold transition-colors shadow-2xs"
            >
              <Plus size={14} /> Grant Feature
            </button>
          </div>
        )}
      </div>

      {/* Grant Form */}
      {showGrantSection && isAdmin && (
        <form onSubmit={handleGrant} className="p-4 bg-[var(--color-primary-light)]/50 dark:bg-[var(--color-primary-light)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 rounded-xl space-y-3 animate-slide-down">
          <div className="flex items-center justify-between">
            <h3 className="text-xs font-bold text-indigo-950 dark:text-[var(--color-primary)] uppercase tracking-wider flex items-center gap-1.5">
              <Key size={13} className="text-[var(--color-primary)] dark:text-[var(--color-primary)]" /> Grant Feature
            </h3>
            <button type="button" onClick={() => setShowGrantSection(false)} className="text-xs text-zinc-400 hover:text-zinc-600 dark:hover:text-[#E6E8EE]">Cancel</button>
          </div>
          <div className="flex flex-col sm:flex-row gap-2.5">
            <select
              value={selectedFeatureId}
              onChange={(e) => setSelectedFeatureId(e.target.value)}
              className="flex-1 px-3 py-2 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-xs font-medium text-zinc-800 dark:text-[#E6E8EE] outline-none focus:border-zinc-400 focus:ring-1 focus:ring-zinc-900/10/20 cursor-pointer"
            >
              <option value="">Select feature to grant...</option>
              {availableToGrant.map((feat) => (
                <option key={feat.id} value={feat.id}>
                  {feat.name} ({feat.code}) — {feat.moduleName || 'GLOBAL'}
                </option>
              ))}
            </select>
            <button
              type="submit"
              disabled={!selectedFeatureId || isSubmitting}
              className="px-4 py-2 bg-zinc-900 dark:bg-blue-600 hover:bg-zinc-800 dark:hover:bg-blue-700 text-white rounded-lg text-xs font-semibold transition-colors disabled:opacity-50 whitespace-nowrap"
            >
              {isSubmitting ? 'Granting...' : 'Confirm Grant'}
            </button>
          </div>
        </form>
      )}

      {/* Revoke Form */}
      {revokingFeature && (
        <form onSubmit={handleConfirmRevoke} className="p-4 bg-rose-50/60 dark:bg-rose-950/20 border border-rose-200 dark:border-rose-900/40 rounded-xl space-y-3 animate-slide-down">
          <div className="flex items-center justify-between">
            <h3 className="text-xs font-bold text-rose-900 dark:text-rose-300 uppercase tracking-wider flex items-center gap-1.5">
              <ShieldAlert size={14} className="text-rose-600 dark:text-rose-400" /> Revoke: {revokingFeature.featureName || revokingFeature.featureCode}
            </h3>
            <button type="button" onClick={() => setRevokingFeature(null)} className="text-xs text-zinc-400 hover:text-zinc-600 dark:hover:text-[#E6E8EE]">Cancel</button>
          </div>
          <div>
            <label className="text-[11px] font-medium text-rose-800 dark:text-rose-300 block mb-1">Reason (required):</label>
            <input
              type="text"
              value={revokeReason}
              onChange={(e) => setRevokeReason(e.target.value)}
              placeholder="e.g. Role changed, temporary access expired..."
              className="w-full px-3 py-2 bg-white dark:bg-[#161922] border border-rose-200 dark:border-rose-900/40 rounded-lg text-xs text-zinc-900 dark:text-[#E6E8EE] outline-none focus:border-rose-500 focus:ring-1 focus:ring-rose-500/20"
              autoFocus
            />
          </div>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setRevokingFeature(null)} className="px-3 py-1.5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-50 dark:hover:bg-[#1D212C] text-zinc-700 dark:text-[#E6E8EE] rounded-lg text-xs font-medium">Cancel</button>
            <button type="submit" disabled={!revokeReason.trim() || isSubmitting} className="px-4 py-1.5 bg-rose-600 hover:bg-rose-700 text-white rounded-lg text-xs font-semibold transition-colors disabled:opacity-50">
              {isSubmitting ? 'Revoking...' : 'Confirm Revocation'}
            </button>
          </div>
        </form>
      )}

      {/* Bulk Sync Mode */}
      {syncMode && (
        <div className="p-4 bg-amber-50/50 dark:bg-amber-950/20 border border-amber-200 dark:border-amber-900/40 rounded-xl space-y-3 animate-slide-down">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <AlertTriangle size={15} className="text-amber-600 shrink-0" />
              <span className="text-xs font-bold text-amber-900 dark:text-amber-300">Bulk Feature Sync Mode</span>
            </div>
            <div className="flex items-center gap-2">
              <button onClick={() => setSyncMode(false)} className="px-2.5 py-1 text-xs text-zinc-500 hover:text-zinc-800 dark:text-[#A0A6B5] dark:hover:text-[#E6E8EE] font-medium">Cancel</button>
              <button
                onClick={handleBulkSync}
                disabled={isSubmitting}
                className="px-3.5 py-1 bg-amber-600 hover:bg-amber-700 text-white rounded-lg text-xs font-semibold disabled:opacity-50 transition-colors"
              >
                {isSubmitting ? 'Syncing...' : `Sync (${syncSelectedCodes.length} selected)`}
              </button>
            </div>
          </div>
          <p className="text-[11px] text-amber-800 dark:text-amber-400">Select exactly which features should be active. Unselected features will be revoked.</p>
          <div className="max-h-44 overflow-y-auto grid grid-cols-1 sm:grid-cols-2 gap-2 p-2 bg-white dark:bg-[#161922] rounded-lg border border-amber-200/80 dark:border-amber-900/40">
            {allFeatures.map((feat) => {
              const isChecked = syncSelectedCodes.includes(feat.code);
              return (
                <label
                  key={feat.id}
                  className={`flex items-center gap-2 p-2 rounded-lg border text-xs cursor-pointer select-none transition-colors ${isChecked ? 'bg-amber-50/60 dark:bg-amber-950/30 border-amber-300 dark:border-amber-800 text-amber-950 dark:text-amber-200 font-medium' : 'border-zinc-100 dark:border-[#2A2F3D] hover:bg-zinc-50 dark:hover:bg-[#1D212C] text-zinc-700 dark:text-[#A0A6B5]'}`}
                >
                  <input
                    type="checkbox"
                    checked={isChecked}
                    onChange={(e) => {
                      setSyncSelectedCodes((prev) =>
                        e.target.checked ? [...prev, feat.code] : prev.filter((c) => c !== feat.code)
                      );
                    }}
                    className="rounded border-zinc-300 dark:border-zinc-600 text-amber-600 focus:ring-amber-500"
                  />
                  <div className="min-w-0 flex-1">
                    <div className="font-semibold truncate text-zinc-900 dark:text-[#E6E8EE]">{feat.name}</div>
                    <div className="text-[10px] text-zinc-400 dark:text-[#A0A6B5] font-mono truncate">{feat.code}</div>
                  </div>
                </label>
              );
            })}
          </div>
        </div>
      )}

      {/* Feature List */}
      {isLoading ? (
        <div className="space-y-2 py-2">
          {[...Array(3)].map((_, i) => (
            <div key={i} className="animate-pulse flex items-center justify-between p-3.5 border border-zinc-100 dark:border-[#2A2F3D] rounded-xl">
              <div className="space-y-1.5 flex-1">
                <div className="h-3.5 bg-zinc-100 dark:bg-[#1D212C] rounded w-1/3" />
                <div className="h-3 bg-zinc-50 dark:bg-[#161922] rounded w-1/2" />
              </div>
              <div className="h-6 w-16 bg-zinc-100 dark:bg-[#1D212C] rounded-full" />
            </div>
          ))}
        </div>
      ) : filteredFeatures.length > 0 ? (
        <div className="border border-zinc-200 dark:border-[#2A2F3D] rounded-xl overflow-hidden divide-y divide-zinc-100 dark:divide-[#2A2F3D] shadow-2xs">
          {filteredFeatures.map((uf) => {
            const isRevoked = uf.revoked;
            return (
              <div
                key={uf.id || `${uf.featureCode}-${uf.grantedAt}`}
                className={`p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3 transition-colors ${isRevoked ? 'bg-zinc-50/40 dark:bg-[#161922]/50 opacity-70' : 'bg-white dark:bg-[#161922] hover:bg-zinc-50/60 dark:hover:bg-[#1D212C]'}`}
              >
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-2 flex-wrap">
                    <span className="font-semibold text-xs text-zinc-900 dark:text-[#E6E8EE]">{uf.featureName || uf.featureCode}</span>
                    <span className="font-mono text-[10px] text-zinc-500 dark:text-[#A0A6B5] bg-zinc-100 dark:bg-[#1D212C] px-1.5 py-0.5 rounded">{uf.featureCode}</span>
                    {uf.moduleName && (
                      <span className="text-[10px] text-[var(--color-primary)] dark:text-[var(--color-primary)] bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 px-1.5 py-0.5 rounded font-medium">{uf.moduleName}</span>
                    )}
                    <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${isRevoked ? 'bg-rose-50 text-rose-700 border border-rose-200/60 dark:bg-rose-950/40 dark:text-rose-400 dark:border-rose-900/40' : 'bg-emerald-50 text-emerald-700 border border-emerald-200/60 dark:bg-emerald-950/40 dark:text-emerald-400 dark:border-emerald-900/40'}`}>
                      {isRevoked ? 'REVOKED' : 'ACTIVE'}
                    </span>
                  </div>
                  <div className="text-[11px] text-zinc-400 dark:text-[#A0A6B5] mt-1 flex items-center gap-3 flex-wrap">
                    {uf.grantedAt && <span>Granted: {new Date(uf.grantedAt).toLocaleDateString()} by {uf.grantedBy || 'Admin'}</span>}
                    {isRevoked && uf.revokeReason && (
                      <span className="text-rose-600 dark:text-rose-400 font-medium">Reason: "{uf.revokeReason}"</span>
                    )}
                  </div>
                </div>
                {isAdmin && !isRevoked && (
                  <button
                    onClick={() => { setRevokingFeature(uf); setRevokeReason('Access revoked by administrator'); }}
                    disabled={isSubmitting}
                    className="px-2.5 py-1 text-xs font-semibold text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 border border-rose-200 dark:border-rose-900/40 rounded-lg transition-colors shrink-0"
                  >
                    Revoke
                  </button>
                )}
              </div>
            );
          })}
        </div>
      ) : (
        <div className="border border-dashed border-zinc-200 dark:border-[#2A2F3D] rounded-xl p-8 text-center bg-zinc-50/50 dark:bg-[#161922]/50 flex flex-col items-center">
          <div className="w-10 h-10 rounded-full bg-zinc-100 dark:bg-[#1D212C] flex items-center justify-center text-zinc-400 dark:text-[#A0A6B5] mb-2.5"><ShieldCheck size={20} /></div>
          <h3 className="text-xs font-bold text-zinc-700 dark:text-[#E6E8EE]">No feature overrides found</h3>
          <p className="text-[11px] text-zinc-400 dark:text-[#A0A6B5] mt-0.5 max-w-xs mx-auto">
            {searchTerm || statusFilter !== 'ALL'
              ? 'No features matched your filter.'
              : `${user.fullName} inherits permissions from assigned roles.`}
          </p>
          {isAdmin && !searchTerm && statusFilter === 'ALL' && (
            <button onClick={() => setShowGrantSection(true)} className="mt-3 inline-flex items-center gap-1.5 px-3 py-1.5 bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 text-[var(--color-primary)] dark:text-[var(--color-primary)] rounded-lg text-xs font-semibold hover:bg-[var(--color-primary-light)] dark:hover:bg-[var(--color-primary-light)] transition-colors">
              <Plus size={13} /> Grant Custom Feature
            </button>
          )}
        </div>
      )}
    </div>
  );
}