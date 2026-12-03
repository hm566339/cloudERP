import React, { useState } from 'react';
import { 
  FileText, 
  Plus, 
  Search, 
  Send, 
  Eye, 
  Edit, 
  Trash2, 
  CheckCircle, 
  Layers, 
  Calendar,
  Sparkles
} from 'lucide-react';
import { useParams } from 'react-router-dom';
import ModuleTabs, { manufacturingTabs } from '../../../components/module-tabs/ModuleTabs';
import { 
  useGetBomsQuery, 
  useCreateBomMutation, 
  useUpdateBomMutation, 
  useDeleteBomMutation, 
  useSubmitBomMutation 
} from '../../../api/inventory/manufacturing.api';
import BomFormModal from '../components/BomFormModal';
import BomDetailsModal from '../components/BomDetailsModal';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';

export default function BomPage() {
  const dispatch = useAppDispatch();
  const companyId = useParams().companyId || JSON.parse(localStorage.getItem("selected_company"))?.id;

  const { data: boms = [], isLoading, refetch } = useGetBomsQuery(companyId);
  const [createBom] = useCreateBomMutation();
  const [updateBom] = useUpdateBomMutation();
  const [deleteBom] = useDeleteBomMutation();
  const [submitBom] = useSubmitBomMutation();

  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [isFormOpen, setIsFormOpen] = useState(false);
  const [editingBom, setEditingBom] = useState(null);
  const [viewingBom, setViewingBom] = useState(null);

  const handleCreateOrUpdate = async (payload) => {
    try {
      if (editingBom) {
        await updateBom({ id: editingBom.id, ...payload }).unwrap();
        dispatch(addAlert({ type: 'success', message: 'Bill of Materials updated successfully!' }));
      } else {
        await createBom(payload).unwrap();
        dispatch(addAlert({ type: 'success', message: 'Bill of Materials created successfully!' }));
      }
      setIsFormOpen(false);
      setEditingBom(null);
      refetch();
    } catch (err) {
      const errMsg = err?.data?.message || err?.error || 'Failed to save Bill of Materials';
      dispatch(addAlert({ type: 'error', message: errMsg }));
    }
  };

  const handleSubmitApproval = async (bomId) => {
    try {
      await submitBom({ id: bomId }).unwrap();
      dispatch(addAlert({ type: 'success', message: 'BOM submitted for engineering approval!' }));
      refetch();
    } catch (err) {
      const errMsg = err?.data?.message || err?.error || 'Failed to submit BOM';
      dispatch(addAlert({ type: 'error', message: errMsg }));
    }
  };

  const handleDelete = async (bomId) => {
    if (!window.confirm('Are you sure you want to delete this Bill of Materials?')) return;
    try {
      await deleteBom(bomId).unwrap();
      dispatch(addAlert({ type: 'success', message: 'BOM deleted successfully!' }));
      refetch();
    } catch (err) {
      const errMsg = err?.data?.message || err?.error || 'Failed to delete BOM';
      dispatch(addAlert({ type: 'error', message: errMsg }));
    }
  };

  const filteredBoms = boms.filter((b) => {
    const num = b.bomNumber || b.id || '';
    const name = b.name || '';
    const prod = b.productName || b.product || '';
    const matchesSearch =
      num.toLowerCase().includes(searchTerm.toLowerCase()) ||
      name.toLowerCase().includes(searchTerm.toLowerCase()) ||
      prod.toLowerCase().includes(searchTerm.toLowerCase());
    const matchesStatus = statusFilter ? (b.status || '').toUpperCase() === statusFilter.toUpperCase() : true;
    return matchesSearch && matchesStatus;
  });

  const getStatusBadge = (status) => {
    switch ((status || '').toUpperCase()) {
      case 'ACTIVE':
      case 'APPROVED':
        return 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-400 border-emerald-200/60';
      case 'PENDING_APPROVAL':
        return 'bg-amber-50 text-amber-700 dark:bg-amber-950/40 dark:text-amber-400 border-amber-200/60';
      case 'DRAFT':
        return 'bg-zinc-100 text-zinc-700 dark:bg-zinc-800 dark:text-zinc-300 border-zinc-200';
      case 'OBSOLETE':
      case 'REJECTED':
        return 'bg-rose-50 text-rose-700 dark:bg-rose-950/40 dark:text-rose-400 border-rose-200/60';
      default:
        return 'bg-blue-50 text-blue-700 dark:bg-blue-950/40 dark:text-blue-400 border-blue-200/60';
    }
  };

  return (
    <div className="p-4 sm:p-6 max-w-[1600px] mx-auto space-y-6">
      <ModuleTabs tabs={manufacturingTabs} />
      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 mb-1">
            <span className="text-xs font-bold uppercase tracking-wider text-primary dark:text-blue-400">
              Manufacturing Engineering
            </span>
          </div>
          <h1 className="text-xl sm:text-2xl font-bold text-zinc-900 dark:text-white tracking-tight">
            Bills of Materials (BOM)
          </h1>
          <p className="text-xs sm:text-sm text-zinc-500 dark:text-zinc-400 mt-0.5">
            Manage multi-level engineering recipes, component line items, and production revisions
          </p>
        </div>

        <button
          type="button"
          onClick={() => {
            setEditingBom(null);
            setIsFormOpen(true);
          }}
          className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-primary hover:bg-primary-dark text-white text-xs font-semibold shadow-xs transition-colors self-start sm:self-auto"
        >
          <Plus size={15} />
          <span>Create New BOM</span>
        </button>
      </div>

      {/* Filter and Search Bar */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center gap-3 bg-white dark:bg-zinc-900 p-3 rounded-2xl border border-zinc-200 dark:border-zinc-800 shadow-2xs">
        <div className="relative flex-1">
          <Search size={15} className="absolute left-3 top-2.5 text-zinc-400" />
          <input
            type="text"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Search by BOM number, name or product..."
            className="w-full h-9 pl-9 pr-3 rounded-xl border border-zinc-200 dark:border-zinc-700 bg-zinc-50/50 dark:bg-zinc-800 text-xs text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
          />
        </div>

        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="h-9 px-3 rounded-xl border border-zinc-200 dark:border-zinc-700 bg-zinc-50/50 dark:bg-zinc-800 text-xs text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
        >
          <option value="">All Statuses</option>
          <option value="DRAFT">Draft</option>
          <option value="PENDING_APPROVAL">Pending Approval</option>
          <option value="APPROVED">Approved</option>
          <option value="ACTIVE">Active</option>
          <option value="OBSOLETE">Obsolete</option>
        </select>
      </div>

      {/* BOM Table */}
      <div className="bg-white dark:bg-zinc-900 rounded-2xl border border-zinc-200 dark:border-zinc-800 shadow-2xs overflow-hidden">
        {isLoading ? (
          <div className="py-20 text-center text-xs text-zinc-400">Loading Bills of Materials...</div>
        ) : filteredBoms.length === 0 ? (
          <div className="py-16 text-center text-xs text-zinc-400 space-y-2">
            <FileText size={28} className="mx-auto text-zinc-300 dark:text-zinc-600 mb-2" />
            <p className="font-semibold text-zinc-700 dark:text-zinc-300">No Bills of Materials found</p>
            <p className="text-[11px] text-zinc-400">Create your first recipe to start manufacturing production.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs min-w-[750px]">
              <thead className="bg-zinc-50/70 dark:bg-zinc-800/60 border-b border-zinc-200 dark:border-zinc-700 text-[10px] font-bold uppercase tracking-wider text-zinc-500">
                <tr>
                  <th className="py-3.5 px-5">BOM Number</th>
                  <th className="py-3.5 px-4">BOM Name</th>
                  <th className="py-3.5 px-4">Finished Product</th>
                  <th className="py-3.5 px-3">Type</th>
                  <th className="py-3.5 px-3">Revision</th>
                  <th className="py-3.5 px-3">Status</th>
                  <th className="py-3.5 px-5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100 dark:divide-zinc-800 font-medium">
                {filteredBoms.map((bom) => (
                  <tr key={bom.id} className="hover:bg-zinc-50/50 dark:hover:bg-zinc-800/40 transition-colors">
                    <td className="py-3.5 px-5">
                      <div className="flex items-center gap-2">
                        <span className="font-mono font-bold text-zinc-900 dark:text-white">
                          {bom.bomNumber || bom.id}
                        </span>
                        {bom.isDefault && (
                          <span className="text-[9px] font-bold px-1.5 py-0.2 bg-blue-50 dark:bg-blue-950/40 text-blue-600 dark:text-blue-400 rounded border border-blue-200/60">
                            Default
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="py-3.5 px-4 font-semibold text-zinc-900 dark:text-white">
                      {bom.name}
                    </td>
                    <td className="py-3.5 px-4 text-zinc-700 dark:text-zinc-300">
                      {bom.productName || bom.product || 'Standard Product'}
                    </td>
                    <td className="py-3.5 px-3 text-zinc-500">
                      {bom.bomType || bom.type || 'STANDARD'}
                    </td>
                    <td className="py-3.5 px-3 font-mono text-zinc-500">
                      Rev {bom.revision || 1}
                    </td>
                    <td className="py-3.5 px-3">
                      <span className={`inline-flex items-center text-[10px] font-bold px-2 py-0.5 rounded-full border ${getStatusBadge(bom.status)}`}>
                        {bom.status || 'DRAFT'}
                      </span>
                    </td>
                    <td className="py-3.5 px-5 text-right">
                      <div className="inline-flex items-center gap-1.5 justify-end text-zinc-400">
                        {bom.status === 'DRAFT' && (
                          <button
                            type="button"
                            onClick={() => handleSubmitApproval(bom.id)}
                            className="p-1 rounded-lg hover:bg-zinc-100 dark:hover:bg-zinc-800 text-zinc-600 dark:text-zinc-300 hover:text-primary transition-colors"
                            title="Submit for Approval"
                          >
                            <Send size={14} />
                          </button>
                        )}
                        <button
                          type="button"
                          onClick={() => setViewingBom(bom)}
                          className="p-1 rounded-lg hover:bg-zinc-100 dark:hover:bg-zinc-800 text-zinc-600 dark:text-zinc-300 hover:text-primary transition-colors"
                          title="View BOM Details"
                        >
                          <Eye size={14} />
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setEditingBom(bom);
                            setIsFormOpen(true);
                          }}
                          className="p-1 rounded-lg hover:bg-zinc-100 dark:hover:bg-zinc-800 text-zinc-600 dark:text-zinc-300 hover:text-primary transition-colors"
                          title="Edit BOM"
                        >
                          <Edit size={14} />
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDelete(bom.id)}
                          className="p-1 rounded-lg hover:bg-zinc-100 dark:hover:bg-zinc-800 text-zinc-600 dark:text-zinc-300 hover:text-red-500 transition-colors"
                          title="Delete BOM"
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Modals */}
      <BomFormModal
        isOpen={isFormOpen}
        onClose={() => {
          setIsFormOpen(false);
          setEditingBom(null);
        }}
        onSubmit={handleCreateOrUpdate}
        initialBom={editingBom}
      />

      <BomDetailsModal
        isOpen={!!viewingBom}
        onClose={() => setViewingBom(null)}
        bom={viewingBom}
      />
    </div>
  );
}
