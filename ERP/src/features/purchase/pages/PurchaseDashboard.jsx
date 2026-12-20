
import CustomSelect from '../../../components/common/CustomSelect';
import React, { useState } from 'react'
import { Store, Plus, CheckCircle, XCircle, Users } from 'lucide-react'
import { useAppDispatch } from '../../../app/hooks'
import { addAlert } from '../../notifications/notificationSlice'
import { useRBAC } from '../../../utils/rbac'

const initialVendors = [
 { id: 'v1', name: 'Global Components Ltd', contact: 'M. Adams', category: 'Raw Materials', active: true },
 { id: 'v2', name: 'Microchip Fab Services', contact: 'K. Patel', category: 'Semiconductors', active: true },
 { id: 'v3', name: 'Mark Logistics Inc', contact: 'J. Harper', category: 'Shipping & Delivery', active: false },
]

const initialRequests = [
 { id: 'PR-900', creator: 'Liam Engineer', item: 'Replacement Server Rack CPU', qty: 2, total: 3200, status: 'pending' },
 { id: 'PR-901', creator: 'Sarah Office Manager', item: 'Ergonomic Desk Chairs', qty: 10, total: 1800, status: 'approved' },
 { id: 'PR-902', creator: 'John Lab Tech', item: 'Precision Osciloscope Probe', qty: 1, total: 1200, status: 'pending' },
]

export default function PurchaseDashboard() {
 const dispatch = useAppDispatch()
 const { canCreate, canViewModule, canApprove } = useRBAC()
 const [vendors, setVendors] = useState(initialVendors)
 const [requests, setRequests] = useState(initialRequests)

 const [showAddVendor, setShowAddVendor] = useState(false)
 const [name, setName] = useState('')
 const [contact, setContact] = useState('')
 const [category, setCategory] = useState('Raw Materials')

 const handleCreateVendor = (e) => {
 e.preventDefault()
 if (!name || !contact) return

 const newVendor = {
 id: (vendors.length + 1).toString(),
 name,
 contact,
 category,
 active: true,
 }

 setVendors([...vendors, newVendor])
 setShowAddVendor(false)
 setName('')
 setContact('')
 dispatch(addAlert({ type: 'success', message: `Vendor"${name}" registered successfully` }))
 }

 const handleRequestApproval = (id, approved) => {
 setRequests((prev) =>
 prev.map((req) => (req.id === id ? { ...req, status: approved ? 'approved' : 'rejected' } : req))
 )
 dispatch(
 addAlert({
 type: approved ? 'success' : 'error',
 message: `Purchase Requisition ${id} has been ${approved ? 'approved for billing' : 'rejected'}.`,
 })
 )
 }

  return (
    <div className="min-h-full flex flex-col bg-[var(--color-surface)] animate-fade-in">
      <div className="px-3 py-2.5 border-b border-[var(--color-border)] bg-[var(--color-surface)] flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-lg font-bold text-[var(--color-text-primary)] tracking-tight">
            Purchase &amp; Procurement
          </h1>
          <p className="text-xs text-[var(--color-text-muted)] mt-0.5">
            Manage supply vendors, handle purchase request workflows, track quotations and process supplier bills
          </p>
        </div>

        {canCreate() && (
          <button
            type="button"
            onClick={() => setShowAddVendor(true)}
            className="btn-primary shrink-0"
          >
            <Plus size={15} />
            Register Supplier
          </button>
        )}
      </div>

      <div className="flex-1 grid grid-cols-1 lg:grid-cols-3 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)]">
        {/* Vendor directory */}
        {(canViewModule('pur_vendors') || canViewModule('purchases') || canViewModule('vendors')) && (
          <div className="lg:col-span-2 flex flex-col bg-[var(--color-surface)]">
            <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
              <h3 className="text-xs font-bold text-[var(--color-text-secondary)] uppercase tracking-wider">
                Registered Vendor Directory
              </h3>
              <span className="text-[11px] text-[var(--color-text-muted)] tabular-nums">
                {vendors.length} vendors
              </span>
            </div>

            <div className="overflow-x-auto flex-1">
              <table className="w-full text-left border-collapse text-sm">
                <thead>
                  <tr className="text-[11px] font-bold uppercase tracking-wider text-[var(--color-text-muted)] border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/30">
                    <th className="w-12 py-2.5 px-3 text-center">S.No.</th>
                    <th className="py-2.5 px-3">Vendor Name</th>
                    <th className="py-2.5 px-3">Contact</th>
                    <th className="py-2.5 px-3">Supply Category</th>
                    <th className="py-2.5 px-3 text-center">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--color-border)] text-[var(--color-text-primary)]">
                  {vendors.map((v, index) => (
                    <tr key={v.id} className="hover:bg-[var(--color-surface-2)]/40 transition-colors">
                      <td className="py-2.5 px-3 text-center font-medium text-[var(--color-text-muted)] tabular-nums">{index + 1}</td>
                      <td className="py-2.5 px-3 font-semibold flex items-center gap-2">
                        <Store size={14} className="text-[var(--color-text-muted)] shrink-0" />
                        {v.name}
                      </td>
                      <td className="py-2.5 px-3 text-[var(--color-text-secondary)] font-medium">
                        {v.contact}
                      </td>
                      <td className="py-2.5 px-3 text-xs font-mono text-[var(--color-text-secondary)]">
                        {v.category}
                      </td>
                      <td className="py-2.5 px-3 text-center">
                        <span className={`badge font-semibold text-[11px] ${v.active ? 'badge-success' : 'bg-zinc-100 dark:bg-[#1D212C] text-zinc-500 dark:text-[#A0A6B5]'}`}>
                          {v.active ? 'Active Supplier' : 'Suspended'}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {/* Purchase Request Approval Panel */}
        {(canViewModule('pur_approve') || canViewModule('purchases') || canViewModule('pur_requests')) && (
          <div className="lg:col-span-1 flex flex-col bg-[var(--color-surface)]">
            <div className="px-3 py-2 border-b border-[var(--color-border)] bg-[var(--color-surface-2)]/60 flex items-center justify-between">
              <h3 className="text-xs font-bold text-[var(--color-text-secondary)] uppercase tracking-wider">
                Requisition Approvals Workflow
              </h3>
              <span className="text-[11px] text-[var(--color-text-muted)] tabular-nums">
                {requests.length} requests
              </span>
            </div>

            <div className="divide-y divide-[var(--color-border)]">
              {requests.map((req) => {
                const isPending = req.status === 'pending';
                return (
                  <div
                    key={req.id}
                    className="p-3 hover:bg-[var(--color-surface-2)]/30 transition-colors space-y-2"
                  >
                    <div className="flex justify-between items-start gap-2">
                      <div className="min-w-0">
                        <span className="font-mono text-xs font-bold text-[var(--color-primary)]">{req.id}</span>
                        <p className="text-xs font-semibold text-[var(--color-text-primary)] mt-0.5">{req.item}</p>
                        <p className="text-[11px] text-[var(--color-text-muted)] mt-0.5">Created by: {req.creator}</p>
                      </div>
                      <span className={`badge text-[10px] font-bold capitalize shrink-0 ${
                        req.status === 'approved' ? 'badge-success' : req.status === 'rejected' ? 'badge-danger' : 'badge-warning'
                      }`}>
                        {req.status}
                      </span>
                    </div>

                    <div className="flex justify-between items-center pt-1.5 border-t border-[var(--color-border)]/60">
                      <span className="text-xs font-bold text-[var(--color-text-primary)] tabular-nums">
                        Value: ${req.total.toLocaleString()}
                      </span>

                      {isPending && (
                        <div className="flex gap-1.5">
                          <button
                            type="button"
                            onClick={() => handleRequestApproval(req.id, true)}
                            className="p-1 hover:bg-emerald-50 dark:hover:bg-emerald-950/40 text-emerald-600 dark:text-emerald-400 rounded transition-colors"
                            title="Approve purchase request"
                          >
                            <CheckCircle size={16} />
                          </button>
                          <button
                            type="button"
                            onClick={() => handleRequestApproval(req.id, false)}
                            className="p-1 hover:bg-rose-50 dark:hover:bg-rose-950/40 text-rose-600 dark:text-rose-400 rounded transition-colors"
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
          </div>
        )}
      </div>

 {/* Register Vendor Modal */}
 {showAddVendor && (
 <div className="fixed inset-0 z-50 flex items-center justify-center bg-zinc-950/60 backdrop-blur-sm">
 <div className="card max-w-md w-full p-4 space-y-4 animate-slide-up bg-white dark:bg-[#161922] border border-zinc-200 dark:border-[#2A2F3D]">
 <div className="flex justify-between items-center">
 <h3 className="text-lg font-bold text-zinc-900 dark:text-[#E6E8EE]">
 Register Supplier Vendor
 </h3>
 <button onClick={() => setShowAddVendor(false)} className="text-zinc-400 dark:text-[#6B7184] hover:text-zinc-650 dark:hover:text-[#E6E8EE]">✕</button>
 </div>

 <form onSubmit={handleCreateVendor} className="space-y-4">
 <div className="space-y-1">
 <label className="text-xs font-bold text-zinc-500 dark:text-[#A0A6B5] block">Vendor Company Name</label>
 <input
 type="text"
 placeholder="e.g. Apex Logistical supplies"
 value={name}
 onChange={(e) => setName(e.target.value)}
 className="input-field"
 required
 />
 </div>

 <div className="space-y-1">
 <label className="text-xs font-bold text-zinc-500 dark:text-[#A0A6B5] block">Contact Representative</label>
 <input
 type="text"
 placeholder="Meredith Grey"
 value={contact}
 onChange={(e) => setContact(e.target.value)}
 className="input-field"
 required
 />
 </div>

 <div className="space-y-1">
 <label className="text-xs font-bold text-zinc-500 dark:text-[#A0A6B5] block">Supply category</label>
 <CustomSelect
 value={category}
 onChange={(e) => setCategory(e.target.value)}
 className="input-field"
 >
 <option value="Raw Materials">Raw Materials</option>
 <option value="Semiconductors">Semiconductors</option>
 <option value="Shipping & Delivery">Shipping & Delivery</option>
 <option value="IT Equipment">IT Equipment</option>
 </CustomSelect>
 </div>

 <button type="submit" className="w-full btn-primary justify-center">
 Register Supplier
 </button>
 </form>
 </div>
 </div>
 )}
 </div>
 )
}
