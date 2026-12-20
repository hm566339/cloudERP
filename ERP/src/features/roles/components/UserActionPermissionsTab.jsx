import React, { useState, useEffect, useCallback, useMemo } from "react";
import {
  ShieldAlert, ShieldCheck, Plus, RotateCcw, Search, Info, Key,
  Lock, CheckCircle2, XCircle, Layers, Shield, Save, AlertTriangle, X,
} from "lucide-react";
import { useAppDispatch } from "../../../app/hooks";
import { addAlert } from "../../notifications/notificationSlice";
import { useRBAC } from "../../../utils/rbac";
import {
  getAllPermissions, getUserPermissions, getUserEffectivePermissions,
  grantUserPermission, revokeUserPermission, syncUserPermissions,
} from "../../../api/sso/permission";
import { SourceBadge, AllowedBadge } from "./PermissionBadges";

export default function ActionPermissionsTab({ user, allFeatures }) {
  const dispatch = useAppDispatch();
  const { isAdmin } = useRBAC();

  const [isLoading, setIsLoading] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [allPermissions, setAllPermissions] = useState([]);
  const [userPermissions, setUserPermissions] = useState([]);
  const [effectivePermissions, setEffectivePermissions] = useState([]);

  // Local staged state for sync
  const [stagedPermissions, setStagedPermissions] = useState({});
  const [initialStaged, setInitialStaged] = useState({});
  const [syncMode, setSyncMode] = useState(false);

  // Revoke dialog state
  const [revokingPermission, setRevokingPermission] = useState(null);
  const [revokeReason, setRevokeReason] = useState('');

  const [permSearch, setPermSearch] = useState('');
  const [moduleFilter, setModuleFilter] = useState('ALL');
  const [viewMode, setViewMode] = useState('effective'); // 'effective' | 'matrix'

  const loadData = useCallback(async () => {
    if (!user?.id) return;
    setIsLoading(true);
    try {
      const [catalog, userPerms, effective] = await Promise.all([
        getAllPermissions(),
        getUserPermissions(user.id).catch(() => []),
        getUserEffectivePermissions(user.id).catch(() => ({})),
      ]);

      const catalogArray = Array.isArray(catalog) ? catalog : [];
      const userPermsArray = Array.isArray(userPerms) ? userPerms : [];
      const effectivePermsArray = Array.isArray(effective?.permissions)
        ? effective.permissions
        : Array.isArray(effective)
          ? effective
          : [];

      setAllPermissions(catalogArray);
      setUserPermissions(userPermsArray);
      setEffectivePermissions(effectivePermsArray);

      // Build staged state from user's direct permissions
      const staged = {};
      userPermsArray.forEach((p) => {
        const key = `${p.featureCode}::${p.action}`;
        staged[key] = p.allowed !== false && p.active !== false;
      });
      setStagedPermissions(staged);
      setInitialStaged(staged);
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to load permissions' }));
    } finally {
      setIsLoading(false);
    }
  }, [user?.id, dispatch]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  // Group all permissions by featureCode → list of actions
  const groupedByFeature = useMemo(() => {
    const map = {};
    allPermissions.forEach((p) => {
      if (!map[p.featureCode]) {
        map[p.featureCode] = {
          featureCode: p.featureCode,
          featureName: p.featureName || p.featureCode,
          actions: {},
          moduleName: allFeatures.find((f) => f.code === p.featureCode)?.moduleName || p.moduleName || 'CORE',
        };
      }
      map[p.featureCode].actions[p.action] = p;
    });
    return map;
  }, [allPermissions, allFeatures]);

  // All unique actions across all permissions
  const allActions = useMemo(() => {
    const set = new Set(allPermissions.map((p) => p.action));
    const order = ['READ', 'WRITE', 'DELETE', 'APPROVE', 'EXPORT', 'PRINT'];
    return [...order.filter((a) => set.has(a)), ...Array.from(set).filter((a) => !order.includes(a))];
  }, [allPermissions]);

  // Available modules
  const availableModules = useMemo(() => {
    const set = new Set(Object.values(groupedByFeature).map((f) => f.moduleName));
    return Array.from(set);
  }, [groupedByFeature]);

  // Filtered features
  const filteredFeatures = useMemo(() => {
    const term = permSearch.toLowerCase();
    return Object.values(groupedByFeature).filter((f) => {
      if (moduleFilter !== 'ALL' && f.moduleName !== moduleFilter) return false;
      if (term) {
        return (
          f.featureCode.toLowerCase().includes(term) ||
          f.featureName.toLowerCase().includes(term) ||
          f.moduleName.toLowerCase().includes(term)
        );
      }
      return true;
    });
  }, [groupedByFeature, permSearch, moduleFilter]);

  const hasUnsavedChanges = useMemo(() => {
    const keys = new Set([...Object.keys(stagedPermissions), ...Object.keys(initialStaged)]);
    for (const k of keys) {
      if (stagedPermissions[k] !== initialStaged[k]) return true;
    }
    return false;
  }, [stagedPermissions, initialStaged]);

  // Get effective state for a permission
  const getEffectiveState = (featureCode, action) => {
    return effectivePermissions.find((p) => p.featureCode === featureCode && p.action === action) || null;
  };

  const getUserDirectState = (featureCode, action) => {
    return userPermissions.find((p) => p.featureCode === featureCode && p.action === action) || null;
  };

  const handleStagedToggle = (featureCode, action) => {
    const key = `${featureCode}::${action}`;
    setStagedPermissions((prev) => ({ ...prev, [key]: !prev[key] }));
  };

  const handleGrantDirect = async (featureCode, action) => {
    setIsSubmitting(true);
    try {
      await grantUserPermission(user.id, { featureCode, action });
      dispatch(addAlert({ type: 'success', message: `Permission ${featureCode}_${action} granted` }));
      await loadData();
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to grant permission' }));
    } finally {
      setIsSubmitting(false);
    }
  };

  const initiateRevoke = (featureCode, action) => {
    setRevokingPermission({ featureCode, action });
    setRevokeReason('');
  };

  const handleConfirmRevoke = async (e) => {
    e.preventDefault();
    if (!revokingPermission || !revokeReason.trim()) return;
    setIsSubmitting(true);
    try {
      await revokeUserPermission(user.id, {
        featureCode: revokingPermission.featureCode,
        action: revokingPermission.action,
        reason: revokeReason.trim(),
      });
      dispatch(addAlert({ type: 'success', message: `Permission ${revokingPermission.featureCode}_${revokingPermission.action} revoked` }));
      setRevokingPermission(null);
      setRevokeReason('');
      await loadData();
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to revoke permission' }));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleSyncPermissions = async () => {
    const permissions = [];
    Object.entries(stagedPermissions).forEach(([key, enabled]) => {
      const [featureCode, action] = key.split('::');
      permissions.push({ featureCode, action, enabled });
    });
    setIsSubmitting(true);
    try {
      await syncUserPermissions(user.id, permissions);
      dispatch(addAlert({ type: 'success', message: 'User action permissions synchronized' }));
      setSyncMode(false);
      await loadData();
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to sync permissions' }));
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="space-y-4">
      {/* Controls */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3">
        <div className="flex items-center gap-2 flex-1">
          <div className="relative flex-1">
            <Search size={13} className="absolute left-3 top-1/2 -translate-y-1/2 text-zinc-400" />
            <input
              type="text"
              placeholder="Search features or permissions..."
              value={permSearch}
              onChange={(e) => setPermSearch(e.target.value)}
              className="w-full pl-8 pr-3 py-1.5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-xs font-medium text-zinc-800 outline-none focus:border-zinc-400 focus:ring-1 focus:ring-zinc-900/10/20"
            />
          </div>
          <select
            value={moduleFilter}
            onChange={(e) => setModuleFilter(e.target.value)}
            className="px-3 py-1.5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] rounded-lg text-xs font-medium text-zinc-700 dark:text-[#E6E8EE] outline-none focus:border-zinc-400 cursor-pointer min-w-[120px]"
          >
            <option value="ALL">All Modules</option>
            {availableModules.map((m) => <option key={m} value={m}>{m}</option>)}
          </select>
        </div>
        <div className="flex items-center gap-2 shrink-0">
          <div className="flex items-center bg-zinc-100 dark:bg-[#1D212C] p-0.5 rounded-lg text-xs font-medium text-zinc-600 dark:text-[#A0A6B5]">
            <button onClick={() => setViewMode('effective')} className={`px-2.5 py-1 rounded-md transition-colors ${viewMode === 'effective' ? 'bg-white dark:bg-[#161922] text-zinc-900 dark:text-[#E6E8EE] shadow-2xs font-semibold' : 'hover:text-zinc-900 dark:hover:text-[#E6E8EE]'}`}>Effective</button>
            <button onClick={() => setViewMode('matrix')} className={`px-2.5 py-1 rounded-md transition-colors ${viewMode === 'matrix' ? 'bg-white dark:bg-[#161922] text-zinc-900 dark:text-[#E6E8EE] shadow-2xs font-semibold' : 'hover:text-zinc-900 dark:hover:text-[#E6E8EE]'}`}>Matrix</button>
          </div>
          {isAdmin && syncMode && (
            <button
              onClick={handleSyncPermissions}
              disabled={isSubmitting}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 bg-zinc-900 dark:bg-blue-600 hover:bg-zinc-800 dark:hover:bg-blue-700 text-white rounded-lg text-xs font-semibold transition-colors disabled:opacity-50"
            >
              <Save size={13} /> {isSubmitting ? 'Syncing...' : 'Sync Changes'}
            </button>
          )}
          {isAdmin && !syncMode && (
            <button
              onClick={() => setSyncMode(true)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-50 dark:hover:bg-[#1D212C] text-zinc-700 dark:text-[#E6E8EE] rounded-lg text-xs font-semibold transition-colors"
            >
              <RotateCcw size={13} /> Sync Mode
            </button>
          )}
        </div>
      </div>

      {/* Unsaved Changes Banner */}
      {syncMode && hasUnsavedChanges && (
        <div className="p-3 bg-amber-50 dark:bg-amber-950/20 border border-amber-200 dark:border-amber-900/40 rounded-xl text-xs text-amber-900 dark:text-amber-300 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <AlertTriangle size={14} className="text-amber-600 shrink-0" />
            <span>You have unsaved permission changes in Sync Mode.</span>
          </div>
          <div className="flex items-center gap-2">
            <button onClick={() => { setStagedPermissions(initialStaged); setSyncMode(false); }} className="px-2.5 py-1 text-xs text-zinc-600 hover:text-zinc-900 dark:text-[#A0A6B5] dark:hover:text-[#E6E8EE] font-medium">Reset</button>
            <button onClick={handleSyncPermissions} disabled={isSubmitting} className="px-3 py-1 bg-amber-600 hover:bg-amber-700 text-white rounded-lg text-xs font-semibold">
              {isSubmitting ? 'Syncing...' : 'Save'}
            </button>
          </div>
        </div>
      )}

      {/* Revoke Dialog */}
      {revokingPermission && (
        <form onSubmit={handleConfirmRevoke} className="p-4 bg-rose-50/60 dark:bg-rose-950/20 border border-rose-200 dark:border-rose-900/40 rounded-xl space-y-3 animate-slide-down">
          <div className="flex items-center justify-between">
            <h3 className="text-xs font-bold text-rose-900 dark:text-rose-300 uppercase tracking-wider flex items-center gap-1.5">
              <ShieldAlert size={14} className="text-rose-600 dark:text-rose-400" />
              Revoke: {revokingPermission.featureCode}_{revokingPermission.action}
            </h3>
            <button type="button" onClick={() => setRevokingPermission(null)} className="text-xs text-zinc-400 hover:text-zinc-600 dark:hover:text-[#E6E8EE]">Cancel</button>
          </div>
          <div>
            <label className="text-[11px] font-medium text-rose-800 dark:text-rose-300 block mb-1">Reason (required):</label>
            <input
              type="text"
              value={revokeReason}
              onChange={(e) => setRevokeReason(e.target.value)}
              placeholder="e.g. Write access no longer needed..."
              className="w-full px-3 py-2 bg-white dark:bg-[#161922] border border-rose-200 dark:border-rose-900/40 rounded-lg text-xs text-zinc-900 dark:text-[#E6E8EE] outline-none focus:border-rose-500 focus:ring-1 focus:ring-rose-500/20"
              autoFocus
            />
          </div>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setRevokingPermission(null)} className="px-3 py-1.5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-50 dark:hover:bg-[#1D212C] text-zinc-700 dark:text-[#E6E8EE] rounded-lg text-xs font-medium">Cancel</button>
            <button type="submit" disabled={!revokeReason.trim() || isSubmitting} className="px-4 py-1.5 bg-rose-600 hover:bg-rose-700 text-white rounded-lg text-xs font-semibold transition-colors disabled:opacity-50">
              {isSubmitting ? 'Revoking...' : 'Confirm Revoke'}
            </button>
          </div>
        </form>
      )}

      {isLoading ? (
        <div className="space-y-2 py-2">
          {[...Array(4)].map((_, i) => (
            <div key={i} className="animate-pulse p-4 border border-zinc-100 dark:border-[#2A2F3D] rounded-xl">
              <div className="flex gap-4">
                <div className="h-4 bg-zinc-100 dark:bg-[#1D212C] rounded w-1/4" />
                <div className="h-4 bg-zinc-100 dark:bg-[#1D212C] rounded w-16" />
                <div className="h-4 bg-zinc-100 dark:bg-[#1D212C] rounded w-16" />
                <div className="h-4 bg-zinc-100 dark:bg-[#1D212C] rounded w-16" />
              </div>
            </div>
          ))}
        </div>
      ) : viewMode === 'effective' ? (
        // ── EFFECTIVE VIEW ──
        <div className="border border-zinc-200 dark:border-[#2A2F3D] rounded-xl overflow-hidden shadow-2xs">
          <div className="hidden md:grid grid-cols-[2fr_1fr_2fr_1fr_1fr_auto] items-center px-4 py-2.5 bg-zinc-50/90 dark:bg-[#1D212C] border-b border-zinc-200 dark:border-[#2A2F3D] text-[10px] font-bold text-zinc-500 dark:text-[#A0A6B5] uppercase tracking-wider gap-3">
            <div>Feature</div>
            <div>Action</div>
            <div>Permission Code</div>
            <div>Source</div>
            <div>Allowed</div>
            {isAdmin && <div className="w-20">Actions</div>}
          </div>
          {effectivePermissions.length === 0 ? (
            <div className="p-8 text-center text-zinc-400 dark:text-[#A0A6B5] text-xs">
              <Lock size={24} className="mx-auto mb-2 text-zinc-300 dark:text-zinc-600" />
              No effective permissions found. Assign roles or grant direct permissions.
            </div>
          ) : (
            effectivePermissions
              .filter((p) => {
                if (permSearch) {
                  const t = permSearch.toLowerCase();
                  return p.featureCode?.toLowerCase().includes(t) || p.action?.toLowerCase().includes(t) || p.permissionCode?.toLowerCase().includes(t);
                }
                return true;
              })
              .map((p, idx) => (
                <div key={`${p.featureCode}-${p.action}-${idx}`} className="grid grid-cols-[2fr_1fr_2fr_1fr_1fr_auto] items-center px-4 py-2.5 gap-3 border-b border-zinc-100 dark:border-[#2A2F3D] last:border-0 hover:bg-zinc-50/60 dark:hover:bg-[#1D212C] text-xs">
                  <div>
                    <div className="font-semibold text-zinc-900 dark:text-[#E6E8EE]">{p.featureCode}</div>
                  </div>
                  <div>
                    <span className="font-mono text-zinc-700 dark:text-[#E6E8EE] bg-zinc-100 dark:bg-[#1D212C] px-1.5 py-0.5 rounded text-[10px]">{p.action}</span>
                  </div>
                  <div className="font-mono text-[10px] text-zinc-500 dark:text-[#A0A6B5] truncate">{p.permissionCode}</div>
                  <div><SourceBadge source={p.source} /></div>
                  <div><AllowedBadge allowed={p.allowed} /></div>
                  {isAdmin && (
                    <div className="flex items-center gap-1 w-20">
                      {!p.allowed || p.source === 'ROLE' ? (
                        <button
                          onClick={() => handleGrantDirect(p.featureCode, p.action)}
                          disabled={isSubmitting}
                          className="px-2 py-0.5 text-[10px] font-semibold text-[var(--color-primary)] dark:text-[var(--color-primary)] hover:bg-[var(--color-primary-light)] dark:hover:bg-[var(--color-primary-light)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 rounded transition-colors"
                          title="Grant direct permission"
                        >
                          Grant
                        </button>
                      ) : (
                        <button
                          onClick={() => initiateRevoke(p.featureCode, p.action)}
                          disabled={isSubmitting}
                          className="px-2 py-0.5 text-[10px] font-semibold text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 border border-rose-200 dark:border-rose-800/40 rounded transition-colors"
                          title="Revoke direct permission"
                        >
                          Revoke
                        </button>
                      )}
                    </div>
                  )}
                </div>
              ))
          )}
        </div>
      ) : (
        // ── MATRIX VIEW ──
        <div className="space-y-3 overflow-y-auto max-h-[420px] pr-1">
          {filteredFeatures.length === 0 ? (
            <div className="border border-dashed border-zinc-200 dark:border-[#2A2F3D] rounded-xl p-8 text-center text-zinc-400 dark:text-[#A0A6B5] text-xs">
              <Shield size={24} className="mx-auto mb-2 text-zinc-300 dark:text-zinc-600" />
              No permissions matched your search.
            </div>
          ) : (
            filteredFeatures.map((feature) => (
              <div key={feature.featureCode} className="border border-zinc-200 dark:border-[#2A2F3D] rounded-xl overflow-hidden shadow-2xs">
                <div className="px-4 py-2.5 bg-zinc-50/90 dark:bg-[#1D212C] border-b border-zinc-200 dark:border-[#2A2F3D] flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <Layers size={13} className="text-zinc-500 dark:text-[#A0A6B5]" />
                    <span className="font-bold text-xs text-zinc-800 dark:text-[#E6E8EE]">{feature.featureName}</span>
                    <span className="font-mono text-[10px] text-zinc-500 dark:text-[#A0A6B5] bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] px-1.5 py-0.5 rounded">{feature.featureCode}</span>
                    <span className="text-[10px] text-[var(--color-primary)] dark:text-[var(--color-primary)] font-medium">{feature.moduleName}</span>
                  </div>
                </div>
                <div className="divide-y divide-zinc-100 dark:divide-[#2A2F3D]">
                  {allActions.filter((action) => feature.actions[action]).map((action) => {
                    const perm = feature.actions[action];
                    const effectiveState = getEffectiveState(feature.featureCode, action);
                    const userDirect = getUserDirectState(feature.featureCode, action);
                    const key = `${feature.featureCode}::${action}`;
                    const stagedOn = syncMode ? (stagedPermissions[key] ?? false) : null;

                    return (
                      <div key={action} className="px-4 py-2.5 flex items-center justify-between gap-4 hover:bg-zinc-50/60 dark:hover:bg-[#1D212C] text-xs">
                        <div className="flex items-center gap-3 min-w-0 flex-1">
                          <span className="font-mono text-zinc-700 dark:text-[#E6E8EE] bg-zinc-100 dark:bg-[#1D212C] px-2 py-0.5 rounded text-[10px] shrink-0">{action}</span>
                          <span className="text-zinc-500 dark:text-[#A0A6B5] text-[11px] truncate">{perm.description || `${feature.featureCode} ${action} permission`}</span>
                        </div>
                        <div className="flex items-center gap-3 shrink-0">
                          {effectiveState && <SourceBadge source={effectiveState.source} />}
                          {effectiveState && <AllowedBadge allowed={effectiveState.allowed} />}
                          {isAdmin && (
                            <div className="flex items-center gap-1.5">
                              {syncMode ? (
                                <button
                                  type="button"
                                  role="switch"
                                  aria-checked={stagedOn}
                                  onClick={() => handleStagedToggle(feature.featureCode, action)}
                                  className={`relative inline-flex h-5 w-9 shrink-0 cursor-pointer rounded-full border-2 border-transparent transition-colors duration-200 ease-in-out focus:outline-none ${stagedOn ? 'bg-zinc-900 dark:bg-blue-600' : 'bg-zinc-200 dark:bg-[#2A2F3D]'}`}
                                >
                                  <span className={`pointer-events-none inline-block h-4 w-4 transform rounded-full bg-white shadow ring-0 transition duration-200 ease-in-out ${stagedOn ? 'translate-x-4' : 'translate-x-0'}`} />
                                </button>
                              ) : (
                                <>
                                  {!effectiveState?.allowed || effectiveState?.source === 'ROLE' ? (
                                    <button
                                      onClick={() => handleGrantDirect(feature.featureCode, action)}
                                      disabled={isSubmitting}
                                      className="px-2 py-0.5 text-[10px] font-semibold text-[var(--color-primary)] dark:text-[var(--color-primary)] hover:bg-[var(--color-primary-light)] dark:hover:bg-[var(--color-primary-light)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 rounded transition-colors"
                                    >
                                      Grant
                                    </button>
                                  ) : (
                                    <button
                                      onClick={() => initiateRevoke(feature.featureCode, action)}
                                      disabled={isSubmitting}
                                      className="px-2 py-0.5 text-[10px] font-semibold text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 border border-rose-200 dark:border-rose-800/40 rounded transition-colors"
                                    >
                                      Revoke
                                    </button>
                                  )}
                                </>
                              )}
                            </div>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            ))
          )}
        </div>
      )}
    </div>
  );
}