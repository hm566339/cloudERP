import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Store, Plus, CheckCircle, XCircle, RefreshCw, ArrowRight, FileText } from 'lucide-react';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import { useRBAC } from '../../../utils/rbac';
import { useRoutePath } from '../../../hooks/useRoutePath';
import { useApiQuery } from '../../../hooks/useApi';
import { useGetVendorsQuery } from '../../../api/purchase/vendor.api';
import { useGetPurchaseOrdersQuery } from '../../../api/purchase/purchase.api';
import { purchaseRequisitionsApi } from '../../../api/account/purchaseRequisitions';
import StatusBadge from '../../../components/common/StatusBadge';
import EmptyState from '../../../components/common/EmptyState';

const extractList = (res, keys = []) => {
  if (!res) return [];
  if (Array.isArray(res)) return res;
  for (const k of keys) {
    if (Array.isArray(res?.[k])) return res[k];
    if (Array.isArray(res?.data?.[k])) return res.data[k];
  }
  if (Array.isArray(res?.data)) return res.data;
  if (Array.isArray(res?.content)) return res.content;
  if (Array.isArray(res?.data?.content)) return res.data.content;
  return [];
};

const extractTotal = (res, fallbackLen) =>
  res?.pagination?.totalElements ??
  res?.data?.pagination?.totalElements ??
  res?.totalElements ??
  res?.data?.totalElements ??
  fallbackLen;

export default function PurchaseDashboard() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const { buildPath } = useRoutePath();
  const { canCreate, canViewModule, canApprove } = useRBAC();
  const [actioningId, setActioningId] = useState(null);

  const {
    data: vendorsRes,
    isLoading: vendorsLoading,
    isFetching: vendorsFetching,
    refetch: refetchVendors,
  } = useGetVendorsQuery({ page: 0, pageSize: 10 });

  const {
    data: requisitionsRes,
    isLoading: reqsLoading,
    isFetching: reqsFetching,
    refetch: refetchReqs,
  } = useApiQuery(
    () => purchaseRequisitionsApi.getList({}, { page: 0, size: 10 }),
    []
  );

  const { data: posRes } = useGetPurchaseOrdersQuery({ page: 0, size: 1 });

  const vendors = useMemo(
    () => extractList(vendorsRes, ['vendors', 'records']),
    [vendorsRes]
  );
  const requests = useMemo(
    () => extractList(requisitionsRes, ['requisitions', 'purchaseRequisitions', 'records']),
    [requisitionsRes]
  );

  const totalVendors = extractTotal(vendorsRes, vendors.length);
  const activeVendors = vendors.filter((v) => v.isActive !== false && !v.deleted).length;
  const pendingReqs = requests.filter((r) =>
    ['SUBMITTED', 'PENDING', 'PENDING_APPROVAL'].includes(String(r.status || '').toUpperCase())
  ).length;
  const totalPOs = extractTotal(posRes, 0);

  const handleRefresh = () => {
    refetchVendors();
    refetchReqs();
  };

  const handleRequestApproval = async (req, approved) => {
    setActioningId(req.id);
    try {
      if (approved) {
        await purchaseRequisitionsApi.approve(req.id);
      } else {
        await purchaseRequisitionsApi.reject(req.id, { rejectionReason: 'Rejected from Purchase Dashboard' });
      }
      dispatch(
        addAlert({
          type: approved ? 'success' : 'info',
          message: `Purchase Requisition ${req.requisitionNumber || req.id} ${approved ? 'approved' : 'rejected'}.`,
        })
      );
      refetchReqs();
    } catch (err) {
      dispatch(
        addAlert({
          type: 'error',
          message: err?.response?.data?.message || err?.message || 'Failed to update requisition status.',
        })
      );
    } finally {
      setActioningId(null);
    }
  };

  return (
    <div className="min-h-full flex flex-col bg-[var(--color-surface)] animate-fade-in">
      <div className="px-4 py-3 border-b border-[var(--color-border)] bg-[var(--color-surface)] flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
            Purchase &amp; Procurement
          </h1>
          <p className="text-xs text-[var(--color-text-muted)] mt-0.5">
            Manage supply vendors, handle purchase request workflows, track quotations and process supplier bills
          </p>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={handleRefresh}
            disabled={vendorsFetching || reqsFetching}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-md border border-[var(--color-border)] bg-[var(--color-surface)] text-xs font-semibold text-[var(--color-text-primary)] hover:bg-[var(--color-surface-2)] transition-colors disabled:opacity-50 cursor-pointer"
          >
            <RefreshCw size={13} className={vendorsFetching || reqsFetching ? 'animate-spin' : ''} />
            Refresh
          </button>
          {canCreate() && (
            <button
              type="button"
              onClick={() => navigate(buildPath('/accounts/masters/vendors'))}
              className="btn-primary shrink-0"
            >
              <Plus size={15} />
              Register Supplier
            </button>
          )}
        </div>
      </div>

      {/* KPI Summary Strip */}
      <div className="grid grid-cols-2 sm:grid-cols-4 divide-y sm:divide-y-0 sm:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)] bg-[var(--color-surface)]">
        <div className="px-4 py-3">
          <div className="text-[11px] font-medium text-[var(--color-text-muted)]">Total Vendors</div>
          <div className="text-lg font-bold tabular-nums text-[var(--color-text-primary)] mt-0.5">{totalVendors}</div>
        </div>
        <div className="px-4 py-3">
          <div className="text-[11px] font-medium text-[var(--color-text-muted)]">Active Suppliers</div>
          <div className="text-lg font-bold tabular-nums text-emerald-600 dark:text-emerald-400 mt-0.5">{activeVendors}</div>
        </div>
        <div className="px-4 py-3">
          <div className="text-[11px] font-medium text-[var(--color-text-muted)]">Pending Requisitions</div>
          <div className="text-lg font-bold tabular-nums text-amber-600 dark:text-amber-400 mt-0.5">{pendingReqs}</div>
        </div>
        <div className="px-4 py-3">
          <div className="text-[11px] font-medium text-[var(--color-text-muted)]">Purchase Orders</div>
          <div className="text-lg font-bold tabular-nums text-[var(--color-text-primary)] mt-0.5">{totalPOs}</div>
        </div>
      </div>

      <div className="flex-1 grid grid-cols-1 lg:grid-cols-3 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)]">
        {/* Vendor directory */}
        {(canViewModule('pur_vendors') || canViewModule('purchases') || canViewModule('vendors')) && (
          <div className="lg:col-span-2 flex flex-col bg-[var(--color-surface)]">
            <div className="px-4 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
              <h3 className="text-xs font-bold text-[var(--color-text-secondary)] uppercase tracking-wider">
                Registered Vendor Directory
              </h3>
              <button
                type="button"
                onClick={() => navigate(buildPath('/accounts/masters/vendors'))}
                className="inline-flex items-center gap-1 text-[11px] font-semibold text-[var(--color-primary)] hover:underline cursor-pointer"
              >
                <span>View All ({totalVendors})</span>
                <ArrowRight size={12} />
              </button>
            </div>

            <div className="overflow-x-auto flex-1">
              {vendorsLoading ? (
                <div className="p-6 text-xs text-[var(--color-text-muted)]">Loading vendors...</div>
              ) : vendors.length === 0 ? (
                <EmptyState
                  icon={Store}
                  title="No Vendors Registered"
                  description="Register your first supplier vendor to manage purchase orders and bills."
                />
              ) : (
                <table className="w-full text-left border-collapse text-sm">
                  <thead>
                    <tr className="text-[11px] font-bold uppercase tracking-wider text-[var(--color-text-muted)] border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/30">
                      <th className="w-12 py-2.5 px-3 text-center">S.No.</th>
                      <th className="py-2.5 px-3">Vendor Name</th>
                      <th className="py-2.5 px-3">Contact</th>
                      <th className="py-2.5 px-3">Location</th>
                      <th className="py-2.5 px-3 text-center">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--color-border)] text-[var(--color-text-primary)]">
                    {vendors.map((v, index) => {
                      const isActive = v.isActive !== false && !v.deleted;
                      return (
                        <tr
                          key={v.id}
                          onClick={() => navigate(buildPath(`/accounts/masters/vendors/${v.id}`))}
                          className="hover:bg-[var(--color-surface-2)]/40 transition-colors cursor-pointer"
                        >
                          <td className="py-2.5 px-3 text-center font-medium text-[var(--color-text-muted)] tabular-nums">{index + 1}</td>
                          <td className="py-2.5 px-3 font-semibold">
                            <div className="flex items-center gap-2">
                              <Store size={14} className="text-[var(--color-text-muted)] shrink-0" />
                              <span className="hover:text-[var(--color-primary)] hover:underline">
                                {v.vendorName || v.name || '-'}
                              </span>
                            </div>
                          </td>
                          <td className="py-2.5 px-3 text-[var(--color-text-secondary)] text-xs">
                            <div>{v.email || v.contactPerson || '-'}</div>
                            {v.phone && <div className="text-[11px] text-[var(--color-text-muted)]">{v.phone}</div>}
                          </td>
                          <td className="py-2.5 px-3 text-xs text-[var(--color-text-secondary)]">
                            {[v.city, v.state].filter(Boolean).join(', ') || '-'}
                          </td>
                          <td className="py-2.5 px-3 text-center">
                            <StatusBadge isActive={isActive} />
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        )}

        {/* Purchase Request Approval Panel */}
        {(canViewModule('pur_approve') || canViewModule('purchases') || canViewModule('pur_requests')) && (
          <div className="lg:col-span-1 flex flex-col bg-[var(--color-surface)]">
            <div className="px-4 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
              <h3 className="text-xs font-bold text-[var(--color-text-secondary)] uppercase tracking-wider">
                Requisition Approvals Workflow
              </h3>
              <button
                type="button"
                onClick={() => navigate(buildPath('/purchase/requests'))}
                className="inline-flex items-center gap-1 text-[11px] font-semibold text-[var(--color-primary)] hover:underline cursor-pointer"
              >
                <span>View All</span>
                <ArrowRight size={12} />
              </button>
            </div>

            {reqsLoading ? (
              <div className="p-6 text-xs text-[var(--color-text-muted)]">Loading requisitions...</div>
            ) : requests.length === 0 ? (
              <EmptyState
                icon={FileText}
                title="No Purchase Requisitions"
                description="Submitted purchase requisitions awaiting approval will appear here."
              />
            ) : (
              <div className="divide-y divide-[var(--color-border)]">
                {requests.map((req) => {
                  const statusUpper = String(req.status || '').toUpperCase();
                  const isPending = ['SUBMITTED', 'PENDING', 'PENDING_APPROVAL'].includes(statusUpper);
                  const totalAmt = req.totalAmount ?? req.estimatedAmount ?? req.total ?? 0;

                  return (
                    <div
                      key={req.id}
                      className="p-3 hover:bg-[var(--color-surface-2)]/30 transition-colors space-y-2"
                    >
                      <div className="flex justify-between items-start gap-2">
                        <div className="min-w-0">
                          <button
                            type="button"
                            onClick={() => navigate(buildPath(`/purchase/requests/${req.id}`))}
                            className="font-mono text-xs font-bold text-[var(--color-primary)] hover:underline cursor-pointer"
                          >
                            {req.requisitionNumber || req.id}
                          </button>
                          <p className="text-xs font-semibold text-[var(--color-text-primary)] mt-0.5 truncate">
                            {req.requisitionName || req.purpose || 'Purchase Requisition'}
                          </p>
                          <p className="text-[11px] text-[var(--color-text-muted)] mt-0.5">
                            Requested by: {req.requesterName || req.createdBy || 'Team Member'}
                          </p>
                        </div>
                        <StatusBadge status={req.status} />
                      </div>

                      <div className="flex justify-between items-center pt-1.5 border-t border-[var(--color-border)]/60">
                        <span className="text-xs font-bold text-[var(--color-text-primary)] tabular-nums">
                          {totalAmt > 0 ? `₹${Number(totalAmt).toLocaleString('en-IN', { minimumFractionDigits: 2 })}` : `${req.items?.length || 0} item(s)`}
                        </span>

                        {isPending && canApprove() && (
                          <div className="flex gap-1.5">
                            <button
                              type="button"
                              disabled={actioningId === req.id}
                              onClick={() => handleRequestApproval(req, true)}
                              className="p-1 hover:bg-emerald-50 dark:hover:bg-emerald-950/40 text-emerald-600 dark:text-emerald-400 rounded transition-colors disabled:opacity-50 cursor-pointer"
                              title="Approve purchase request"
                            >
                              <CheckCircle size={16} />
                            </button>
                            <button
                              type="button"
                              disabled={actioningId === req.id}
                              onClick={() => handleRequestApproval(req, false)}
                              className="p-1 hover:bg-rose-50 dark:hover:bg-rose-950/40 text-rose-600 dark:text-rose-400 rounded transition-colors disabled:opacity-50 cursor-pointer"
                              title="Reject purchase request"
                            >
                              <XCircle size={16} />
                            </button>
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
