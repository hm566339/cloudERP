import React, { useState, useEffect } from "react";
import { X, Shield, Key, Layers } from "lucide-react";
import { getAllFeatures } from "../../../api/sso/feature";
import FeatureAccessTab from "./UserFeatureAccessTab";
import ActionPermissionsTab from "./UserActionPermissionsTab";

// ══════════════════════════════════════════════════════════════════════════════
// MAIN MODAL
// ══════════════════════════════════════════════════════════════════════════════
export default function UserFeaturePermissionModal({ user, isOpen, onClose, onSuccess, selectedRole }) {
  const [activeTab, setActiveTab] = useState('features');
  const [allFeatures, setAllFeatures] = useState([]);

  useEffect(() => {
    if (isOpen) {
      setActiveTab('features');
      getAllFeatures()
        .then((res) => setAllFeatures(Array.isArray(res) ? res : []))
        .catch(() => { });
    }
  }, [isOpen]);

  if (!isOpen || !user) return null;

  const tabs = [
    { id: 'features', label: 'Feature Access', icon: Key },
    { id: 'permissions', label: 'Action Permissions', icon: Shield },
  ];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-zinc-900/60 backdrop-blur-xs animate-fade-in">
      <div
        className="bg-white dark:bg-[#161922] w-full max-w-4xl rounded-2xl shadow-sm border border-zinc-200 dark:border-[#2A2F3D] overflow-hidden flex flex-col max-h-[92vh] animate-scale-in"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ufpm-title"
      >
        {/* Header */}
        <div className="px-6 py-4 border-b border-zinc-200 dark:border-[#2A2F3D] flex items-center justify-between bg-zinc-50/70 dark:bg-[#1D212C] shrink-0">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-full bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:text-[var(--color-primary)] flex items-center justify-center font-bold text-sm shrink-0 shadow-2xs">
              {user.fullName?.charAt(0)?.toUpperCase() || '?'}
            </div>
            <div>
              <h2 id="ufpm-title" className="text-base font-bold text-zinc-900 dark:text-[#E6E8EE] flex items-center gap-2 flex-wrap">
                <span>{user.fullName}</span>
                <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-zinc-200/80 dark:bg-[#161922] text-zinc-700 dark:text-[#A0A6B5] border border-transparent dark:border-[#2A2F3D] font-mono">
                  {user.empId || user.username}
                </span>
                {selectedRole && (
                  <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:text-[var(--color-primary)] border border-transparent dark:border-[var(--color-primary)]/40">
                    {selectedRole.name}
                  </span>
                )}
              </h2>
              <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] mt-0.5">User Permission Management</p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="w-8 h-8 rounded-lg text-zinc-400 hover:text-zinc-700 dark:hover:text-[#E6E8EE] hover:bg-zinc-200/50 dark:hover:bg-[#161922] flex items-center justify-center transition-colors"
            aria-label="Close modal"
          >
            <X size={18} />
          </button>
        </div>

        {/* Info Banner */}
        <div className="px-6 py-2 bg-blue-50/60 dark:bg-blue-950/30 border-b border-blue-100 dark:border-blue-900/40 flex items-center gap-2 text-xs text-blue-900 dark:text-blue-300 shrink-0">
          <Info size={13} className="text-blue-600 dark:text-blue-400 shrink-0" />
          <span>
            Feature Access grants module-level access. Action Permissions control granular READ / WRITE / DELETE capabilities.
          </span>
        </div>

        {/* Tabs */}
        <div className="flex items-center border-b border-zinc-200 dark:border-[#2A2F3D] px-6 bg-white dark:bg-[#161922] shrink-0">
          {tabs.map((tab) => {
            const Icon = tab.icon;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id)}
                className={`flex items-center gap-2 py-3 px-4 text-xs font-semibold border-b-2 transition-colors cursor-pointer ${activeTab === tab.id
                    ? 'border-zinc-900 dark:border-blue-500 text-[var(--color-primary)] dark:text-blue-400'
                    : 'border-transparent text-zinc-500 dark:text-[#A0A6B5] hover:text-zinc-800 dark:hover:text-[#E6E8EE] hover:border-zinc-300 dark:hover:border-[#2A2F3D]'
                  }`}
              >
                <Icon size={14} />
                {tab.label}
              </button>
            );
          })}
        </div>

        {/* Tab Content */}
        <div className="p-6 overflow-y-auto flex-1 bg-white dark:bg-[#161922]">
          {activeTab === 'features' ? (
            <FeatureAccessTab user={user} onRefresh={onSuccess} />
          ) : (
            <ActionPermissionsTab user={user} allFeatures={allFeatures} />
          )}
        </div>

        {/* Footer */}
        <div className="px-6 py-3 bg-zinc-50 dark:bg-[#1D212C] border-t border-zinc-200 dark:border-[#2A2F3D] flex items-center justify-between shrink-0">
          <span className="text-[11px] text-zinc-400 dark:text-[#A0A6B5]">Changes take effect on subsequent sessions and API calls.</span>
          <button
            onClick={onClose}
            className="px-4 py-1.5 bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D] hover:bg-zinc-100 dark:hover:bg-[#222736] text-zinc-700 dark:text-[#E6E8EE] rounded-lg text-xs font-medium transition-colors shadow-2xs"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
}
