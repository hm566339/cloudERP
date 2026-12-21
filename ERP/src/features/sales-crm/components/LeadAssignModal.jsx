import React, { useState, useMemo, useEffect } from 'react';
import { AlertCircle } from 'lucide-react';
import { Modal, FormField, Input, Select, Button } from '../../../components/common';
import { useAppSelector } from '../../../app/hooks';
import { getUsers } from '../../../api/sso/user';
import { useAssignLeadMutation, useGetCrmRoundRobinPoolsQuery } from '../../../api/sales-crm/crm.api';

const toArray = (res) => {
  if (Array.isArray(res)) return res;
  if (Array.isArray(res?.data)) return res.data;
  if (Array.isArray(res?.data?.content)) return res.data.content;
  if (Array.isArray(res?.content)) return res.content;
  if (Array.isArray(res?.users)) return res.users;
  return [];
};

const extractErrorMessage = (err) => {
  const fieldErrors = err?.data?.data;
  if (fieldErrors && typeof fieldErrors === 'object' && !Array.isArray(fieldErrors)) {
    const firstMsg = Object.values(fieldErrors).find((v) => typeof v === 'string' && v.trim());
    if (firstMsg) return firstMsg;
  }
  return err?.data?.message || err?.message || 'Failed to assign lead.';
};

export default function LeadAssignModal({
  isOpen,
  onClose,
  lead,
  companyId,
  users = [],
  onSuccess,
}) {
  const authUser = useAppSelector((state) => state.auth?.user);
  const [mode, setMode] = useState('direct'); // 'direct' | 'round_robin'
  const [targetUserId, setTargetUserId] = useState('');
  const [selectedPoolId, setSelectedPoolId] = useState('');
  const [reason, setReason] = useState('Manual reassignment');
  const [fetchedUsers, setFetchedUsers] = useState([]);
  const [errorMsg, setErrorMsg] = useState(null);

  const { data: poolsData } = useGetCrmRoundRobinPoolsQuery(companyId, { skip: !isOpen });
  const pools = useMemo(() => toArray(poolsData), [poolsData]);
  const selectedPool = useMemo(
    () => pools.find((p) => p.id === selectedPoolId) || null,
    [pools, selectedPoolId]
  );
  const selectedPoolActiveCount = useMemo(() => {
    if (!selectedPool) return null;
    if (typeof selectedPool.activeMemberCount === 'number') {
      return selectedPool.activeMemberCount;
    }
    if (Array.isArray(selectedPool.members)) {
      return selectedPool.members.filter((m) => m.isActive !== false).length;
    }
    return null;
  }, [selectedPool]);
  const selectedPoolHasNoActiveMembers =
    Boolean(selectedPool) &&
    (selectedPool.hasActiveMembers === false || selectedPoolActiveCount === 0);

  useEffect(() => {
    if (!isOpen) return;
    setErrorMsg(null);
    if (users && users.length > 0) return;
    if (!companyId || companyId === 'all') return;

    let cancelled = false;
    getUsers(companyId, { page: 0, pageSize: 200 })
      .then((res) => {
        if (!cancelled) {
          setFetchedUsers(toArray(res));
        }
      })
      .catch(() => {
        if (!cancelled) setFetchedUsers([]);
      });
    return () => {
      cancelled = true;
    };
  }, [isOpen, companyId, users]);

  const availableUsers = useMemo(() => {
    if (users && users.length > 0) return users;
    if (fetchedUsers && fetchedUsers.length > 0) return fetchedUsers;
    const authId = authUser?.id || authUser?.userId;
    if (authId) {
      return [
        {
          id: authId,
          name: authUser.fullName || authUser.name || authUser.username || authUser.email || 'Current User (You)',
        },
      ];
    }
    return [];
  }, [users, fetchedUsers, authUser]);

  const [assignLead, { isLoading }] = useAssignLeadMutation();

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!lead?.id) return;
    setErrorMsg(null);

    if (mode === 'direct' && !targetUserId) {
      setErrorMsg('Please select a sales representative.');
      return;
    }
    if (mode === 'round_robin' && !selectedPoolId) {
      setErrorMsg('Please select a Round-Robin routing pool.');
      return;
    }

    try {
      const payload =
        mode === 'round_robin'
          ? {
              id: lead.id,
              poolId: selectedPoolId,
              reason,
              companyId,
            }
          : {
              id: lead.id,
              targetUserId,
              reason,
              companyId,
            };

      await assignLead(payload).unwrap();
      onSuccess?.();
      onClose();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Reassign Lead Ownership"
      maxWidth="max-w-md"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="flex rounded-lg bg-zinc-100 dark:bg-[#161922] p-1 border border-zinc-200 dark:border-[#2A2F3D]">
          <button
            type="button"
            onClick={() => {
              setMode('direct');
              setErrorMsg(null);
            }}
            className={`flex-1 py-1.5 text-xs font-semibold rounded-md transition-colors ${
              mode === 'direct'
                ? 'bg-white dark:bg-[#1D212C] text-zinc-900 dark:text-[#E6E8EE] shadow-2xs'
                : 'text-zinc-600 dark:text-[#A0A6B5]'
            }`}
          >
            Direct Assignee
          </button>
          <button
            type="button"
            onClick={() => {
              setMode('round_robin');
              setErrorMsg(null);
            }}
            className={`flex-1 py-1.5 text-xs font-semibold rounded-md transition-colors ${
              mode === 'round_robin'
                ? 'bg-white dark:bg-[#1D212C] text-zinc-900 dark:text-[#E6E8EE] shadow-2xs'
                : 'text-zinc-600 dark:text-[#A0A6B5]'
            }`}
          >
            Round Robin Pool
          </button>
        </div>

        {errorMsg && (
          <div className="flex items-start gap-2 p-2.5 rounded-lg bg-rose-50 dark:bg-rose-950/30 border border-rose-200 dark:border-rose-800/50 text-xs text-rose-700 dark:text-rose-300">
            <AlertCircle size={15} className="shrink-0 mt-0.5" />
            <span>{errorMsg}</span>
          </div>
        )}

        {mode === 'direct' ? (
          <FormField label="Select Sales Representative" required>
            <Select
              required
              value={targetUserId}
              onChange={(e) => {
                setTargetUserId(e.target.value);
                setErrorMsg(null);
              }}
            >
              <option value="">Select user...</option>
              {availableUsers.map((u) => (
                <option key={u.id} value={u.id}>
                  {u.fullName || u.name || u.username || u.email}
                </option>
              ))}
            </Select>
          </FormField>
        ) : (
          <div className="space-y-2">
            <FormField label="Select Routing Pool" required>
              <Select
                required
                value={selectedPoolId}
                onChange={(e) => {
                  setSelectedPoolId(e.target.value);
                  setErrorMsg(null);
                }}
              >
                <option value="">Select pool...</option>
                {pools.map((p) => {
                  const activeCount =
                    typeof p.activeMemberCount === 'number'
                      ? p.activeMemberCount
                      : Array.isArray(p.members)
                        ? p.members.filter((m) => m.isActive !== false).length
                        : null;
                  const countSuffix = activeCount !== null ? ` — ${activeCount} active` : '';
                  return (
                    <option key={p.id} value={p.id}>
                      {p.poolName} ({p.routingStrategy}){countSuffix}
                    </option>
                  );
                })}
              </Select>
            </FormField>

            {selectedPoolHasNoActiveMembers && (
              <div className="flex items-start gap-2 p-2.5 rounded-lg bg-amber-50 dark:bg-amber-950/30 border border-amber-200 dark:border-amber-800/50 text-xs text-amber-800 dark:text-amber-300">
                <AlertCircle size={15} className="shrink-0 mt-0.5" />
                <span>
                  This Round-Robin pool currently has <strong>0 active members</strong>. Add sales reps to the pool in CRM Automation before assigning, or use Direct Assignee.
                </span>
              </div>
            )}
          </div>
        )}

        <FormField label="Reason / Assignment Remarks">
          <Input
            type="text"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
          />
        </FormField>

        <div className="flex items-center justify-end gap-2 pt-3 border-t border-zinc-100 dark:border-[#2A2F3D]">
          <Button
            type="button"
            variant="secondary"
            size="sm"
            onClick={onClose}
          >
            Cancel
          </Button>
          <Button
            type="submit"
            variant="primary"
            size="sm"
            loading={isLoading}
          >
            Confirm Assignment
          </Button>
        </div>
      </form>
    </Modal>
  );
}

