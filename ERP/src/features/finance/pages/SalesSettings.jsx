import React, { useState, useEffect } from 'react';
import { useSearchParams } from 'react-router-dom';
import { createPortal } from 'react-dom';
import { 
  useGetPaymentTermsQuery, 
  useCreatePaymentTermMutation, 
  useUpdatePaymentTermMutation, 
  useDeletePaymentTermMutation,
  useGetTermsConditionsQuery, 
  useCreateTermsConditionMutation, 
  useUpdateTermsConditionMutation, 
  useDeleteTermsConditionMutation,
  useGetDeliveryTermsQuery, 
  useCreateDeliveryTermMutation, 
  useUpdateDeliveryTermMutation, 
  useDeleteDeliveryTermMutation,
  useGetWarrantyTermsQuery, 
  useCreateWarrantyTermMutation, 
  useUpdateWarrantyTermMutation, 
  useDeleteWarrantyTermMutation
} from '../../../api/sales-crm/salesSettings.api';
import { useAppSelector } from '../../../app/hooks';
import { 
  Plus, 
  Edit2, 
  Trash2, 
  X, 
  FileText, 
  CreditCard, 
  ScrollText, 
  Truck, 
  ShieldCheck, 
  Sliders,
  CheckCircle2,
  Loader2,
  ChevronDown,
  ChevronUp
} from 'lucide-react';
import { addAlert } from '../../notifications/notificationSlice';
import { useDispatch } from 'react-redux';
import PageHeader from '../../../components/common/PageHeader';
import ConfirmModal from '../../../components/common/ConfirmModal';
import SettingsNavbar from '../../../components/settings/SettingsNavbar';
import TaxComplianceSettings from './TaxComplianceSettings';

const DOCUMENT_TYPES = [
  { value: 'QUOTATION', label: 'Quotation' },
  { value: 'SALES_ORDER', label: 'Sales Order' },
  { value: 'PROFORMA_INVOICE', label: 'Proforma Invoice' },
  { value: 'INVOICE', label: 'Sales Invoice' },
];

const SALES_SETTINGS_TABS = [
  ...DOCUMENT_TYPES,
  { value: 'TAX_COMPLIANCE', label: 'Tax & Compliance' },
];

const TAB_QUERY_ALIASES = {
  quotation: 'QUOTATION',
  sales_order: 'SALES_ORDER',
  'sales-order': 'SALES_ORDER',
  proforma_invoice: 'PROFORMA_INVOICE',
  'proforma-invoice': 'PROFORMA_INVOICE',
  invoice: 'INVOICE',
  'sales-invoice': 'INVOICE',
  tax_compliance: 'TAX_COMPLIANCE',
  'tax-compliance': 'TAX_COMPLIANCE',
  einvoice: 'TAX_COMPLIANCE',
  'e-invoice': 'TAX_COMPLIANCE',
};

export default function SalesSettings() {
  const dispatch = useDispatch();
  const [searchParams, setSearchParams] = useSearchParams();
  const companyId = useAppSelector(s => s.company.selectedCompany?.id);

  const resolveInitialTab = () => {
    const rawParam = searchParams.get('tab') || (typeof window !== 'undefined' ? window.location.hash.replace('#', '') : '');
    const normalized = String(rawParam || '').trim().toLowerCase();
    return TAB_QUERY_ALIASES[normalized] || 'QUOTATION';
  };

  const [docType, setDocType] = useState(resolveInitialTab);
  const isTaxComplianceTab = docType === 'TAX_COMPLIANCE';

  useEffect(() => {
    const rawParam = searchParams.get('tab');
    if (rawParam) {
      const mapped = TAB_QUERY_ALIASES[rawParam.trim().toLowerCase()];
      if (mapped && mapped !== docType) {
        setDocType(mapped);
      }
    }
  }, [searchParams]);

  const handleSelectTab = (nextTab) => {
    setDocType(nextTab);
    const nextParams = new URLSearchParams(searchParams);
    nextParams.set('tab', nextTab.toLowerCase().replace(/_/g, '-'));
    setSearchParams(nextParams, { replace: true });
  };

  // Queries (skipped when Tax & Compliance tab is active)
  const { data: ptData, isLoading: isLoadingPt } = useGetPaymentTermsQuery({ documentType: docType, companyId }, { skip: !companyId || isTaxComplianceTab });
  const { data: tcData, isLoading: isLoadingTc } = useGetTermsConditionsQuery({ documentType: docType, companyId }, { skip: !companyId || isTaxComplianceTab });
  const { data: dtData, isLoading: isLoadingDt } = useGetDeliveryTermsQuery({ documentType: docType, companyId }, { skip: !companyId || isTaxComplianceTab });
  const { data: wtData, isLoading: isLoadingWt } = useGetWarrantyTermsQuery({ documentType: docType, companyId }, { skip: !companyId || isTaxComplianceTab });

  const paymentTerms = Array.isArray(ptData) ? ptData : (ptData?.data || []);
  const termsConditions = Array.isArray(tcData) ? tcData : (tcData?.data || []);
  const deliveryTerms = Array.isArray(dtData) ? dtData : (dtData?.data || []);
  const warrantyTerms = Array.isArray(wtData) ? wtData : (wtData?.data || []);

  // Modals state
  const [ptModal, setPtModal] = useState({ open: false, mode: 'create', data: null });
  const [tcModal, setTcModal] = useState({ open: false, mode: 'create', data: null });
  const [dtModal, setDtModal] = useState({ open: false, mode: 'create', data: null });
  const [wtModal, setWtModal] = useState({ open: false, mode: 'create', data: null });

  // Delete confirmation state
  const [deleteDialog, setDeleteDialog] = useState({
    open: false,
    type: null, // 'pt' | 'tc' | 'dt' | 'wt'
    id: null,
    title: '',
    itemName: '',
    loading: false,
  });

  // Delete mutations
  const [deletePt] = useDeletePaymentTermMutation();
  const [deleteTc] = useDeleteTermsConditionMutation();
  const [deleteDt] = useDeleteDeliveryTermMutation();
  const [deleteWt] = useDeleteWarrantyTermMutation();

  const handleConfirmDelete = async () => {
    const { type, id, itemName } = deleteDialog;
    if (!id || !type) return;

    setDeleteDialog(prev => ({ ...prev, loading: true }));
    try {
      if (type === 'pt') {
        await deletePt({ id, companyId, documentType: docType }).unwrap();
        dispatch(addAlert({ type: 'success', message: `Payment Term "${itemName}" deleted successfully` }));
      } else if (type === 'tc') {
        await deleteTc({ id, companyId, documentType: docType }).unwrap();
        dispatch(addAlert({ type: 'success', message: `Terms & Conditions "${itemName}" deleted successfully` }));
      } else if (type === 'dt') {
        await deleteDt({ id, companyId, documentType: docType }).unwrap();
        dispatch(addAlert({ type: 'success', message: `Delivery Term "${itemName}" deleted successfully` }));
      } else if (type === 'wt') {
        await deleteWt({ id, companyId, documentType: docType }).unwrap();
        dispatch(addAlert({ type: 'success', message: `Warranty Term "${itemName}" deleted successfully` }));
      }
      setDeleteDialog({ open: false, type: null, id: null, title: '', itemName: '', loading: false });
    } catch (e) {
      setDeleteDialog(prev => ({ ...prev, loading: false }));
    }
  };

  const activeDocLabel = DOCUMENT_TYPES.find(d => d.value === docType)?.label || 'Quotation';

  return (
    <div className="w-full h-full flex flex-col min-h-0 bg-[#E8E9DF] dark:bg-[#0F1117]">
      <div className="p-4 sm:p-6 pb-2 shrink-0 w-full">
        <SettingsNavbar activeTab="module_account" />
      </div>
      {/* ── Page Header with Document Type Switcher ── */}
      <PageHeader
        title="Sales Settings"
        description="Configure default payment terms, terms & conditions, delivery terms, and warranty terms for sales documents."
        icon={<Sliders size={20} className="text-[#2E3D28] dark:text-zinc-200" />}
        border={true}
        className="shrink-0 bg-[#F7F7F0] dark:bg-[#161922] border-b border-[#D5D8CA] dark:border-[#2A2F3D]"
      >
        <div className="flex items-center gap-1.5 p-1 bg-[#EDEEE4] dark:bg-[#1D212C] rounded-lg border border-[#D5D8CA] dark:border-[#2A2F3D] overflow-x-auto max-w-full">
          {SALES_SETTINGS_TABS.map(dt => {
            const isSelected = docType === dt.value;
            return (
              <button
                key={dt.value}
                type="button"
                onClick={() => handleSelectTab(dt.value)}
                className={`px-3 py-1 text-xs font-semibold rounded-md transition-colors whitespace-nowrap cursor-pointer ${
                  isSelected
                    ? 'bg-[var(--color-primary)] text-white shadow-2xs'
                    : 'text-[var(--color-text-secondary)] dark:text-zinc-400 hover:text-[var(--color-text-primary)] dark:hover:text-[#E6E8EE] hover:bg-[var(--color-sidebar-hover-bg)]/60 dark:hover:bg-[#222736]'
                }`}
              >
                {dt.label}
              </button>
            );
          })}
        </div>
      </PageHeader>

      {/* ── Content Area ── */}
      <div className="flex-1 min-h-0 p-4 overflow-y-auto">
        {isTaxComplianceTab ? (
          <TaxComplianceSettings embedded />
        ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 h-full min-h-[640px]">

          {/* 1. Payment Terms Section */}
          <SectionCard
            title="Payment Terms"
            subtitle={`Default payment terms for ${activeDocLabel.toLowerCase()}s`}
            icon={<CreditCard size={17} className="text-[#2E3D28] dark:text-zinc-300" />}
            count={paymentTerms.length}
            isLoading={isLoadingPt}
            onAdd={() => setPtModal({ open: true, mode: 'create', data: null })}
            emptyMessage={`No Payment Terms configured for ${activeDocLabel}.`}
          >
            {paymentTerms.map((pt) => (
              <div 
                key={pt.id} 
                className="group border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-xl p-3.5 hover:border-[#BAC3A6] dark:hover:border-zinc-700 hover:shadow-2xs transition-colors bg-white dark:bg-[#1D212C] relative shrink-0"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center gap-2 flex-wrap">
                      <h4 className="font-semibold text-[#2E3D28] dark:text-[#E6E8EE] text-xs truncate">{pt.name}</h4>
                      {pt.isDefault && (
                        <span className="shrink-0 px-2 py-0.5 bg-[#2E3D28] text-white text-[10px] font-semibold rounded-full shadow-2xs">
                          Default
                        </span>
                      )}
                      {!pt.isActive && (
                        <span className="shrink-0 px-2 py-0.5 bg-[#EDEEE4] text-[#485942] border border-[#D5D8CA] dark:bg-rose-950/40 dark:text-rose-400 text-[10px] font-medium rounded-full">
                          Inactive
                        </span>
                      )}
                    </div>
                    {pt.description && (
                      <p className="text-xs text-[#485942] dark:text-zinc-400 mt-1 whitespace-pre-wrap leading-relaxed line-clamp-2">
                        {pt.description}
                      </p>
                    )}
                  </div>
                  <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity shrink-0 bg-white dark:bg-[#161922] shadow-2xs rounded-lg border border-[#D5D8CA] dark:border-[#2A2F3D] p-0.5">
                    <button 
                      onClick={() => setPtModal({ open: true, mode: 'edit', data: pt })} 
                      className="p-1.5 text-[#485942] dark:text-zinc-400 hover:text-[#2E3D28] dark:hover:text-[#E6E8EE] hover:bg-[#DCE2CF]/50 dark:hover:bg-[#222736] rounded-md transition-colors"
                      title="Edit"
                    >
                      <Edit2 size={13} />
                    </button>
                    <button 
                      onClick={() => setDeleteDialog({
                        open: true,
                        type: 'pt',
                        id: pt.id,
                        title: 'Delete Payment Term',
                        itemName: pt.name,
                        loading: false
                      })} 
                      className="p-1.5 text-[#485942] dark:text-zinc-400 hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 rounded-md transition-colors"
                      title="Delete"
                    >
                      <Trash2 size={13} />
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </SectionCard>

          {/* 2. Terms & Conditions Section */}
          <SectionCard
            title="Terms & Conditions"
            subtitle={`Default legal terms & conditions for ${activeDocLabel.toLowerCase()}s`}
            icon={<ScrollText size={17} className="text-[#2E3D28] dark:text-zinc-300" />}
            count={termsConditions.length}
            isLoading={isLoadingTc}
            onAdd={() => setTcModal({ open: true, mode: 'create', data: null })}
            emptyMessage={`No Terms & Conditions configured for ${activeDocLabel}.`}
          >
            {termsConditions.map((tc) => (
              <TermsConditionItem 
                key={tc.id} 
                tc={tc} 
                onEdit={(data) => setTcModal({ open: true, mode: 'edit', data })} 
                onDelete={(id, name) => setDeleteDialog({
                  open: true,
                  type: 'tc',
                  id,
                  title: 'Delete Terms & Conditions',
                  itemName: name,
                  loading: false
                })} 
              />
            ))}
          </SectionCard>

          {/* 3. Delivery Terms Section */}
          <SectionCard
            title="Delivery Terms"
            subtitle={`Default shipping and logistics terms for ${activeDocLabel.toLowerCase()}s`}
            icon={<Truck size={17} className="text-[#2E3D28] dark:text-zinc-300" />}
            count={deliveryTerms.length}
            isLoading={isLoadingDt}
            onAdd={() => setDtModal({ open: true, mode: 'create', data: null })}
            emptyMessage={`No Delivery Terms configured for ${activeDocLabel}.`}
          >
            {deliveryTerms.map((dt) => (
              <div 
                key={dt.id} 
                className="group border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-xl p-3.5 hover:border-[#BAC3A6] dark:hover:border-zinc-700 hover:shadow-2xs transition-colors bg-white dark:bg-[#1D212C] relative shrink-0"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center gap-2 flex-wrap">
                      <h4 className="font-semibold text-[#2E3D28] dark:text-[#E6E8EE] text-xs truncate">{dt.name}</h4>
                      {dt.isDefault && (
                        <span className="shrink-0 px-2 py-0.5 bg-[#2E3D28] text-white text-[10px] font-semibold rounded-full shadow-2xs">
                          Default
                        </span>
                      )}
                      {!dt.isActive && (
                        <span className="shrink-0 px-2 py-0.5 bg-[#EDEEE4] text-[#485942] border border-[#D5D8CA] dark:bg-rose-950/40 dark:text-rose-400 text-[10px] font-medium rounded-full">
                          Inactive
                        </span>
                      )}
                    </div>
                    {dt.description && (
                      <p className="text-xs text-[#485942] dark:text-zinc-400 mt-1 whitespace-pre-wrap leading-relaxed line-clamp-2">
                        {dt.description}
                      </p>
                    )}
                  </div>
                  <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity shrink-0 bg-white dark:bg-[#161922] shadow-2xs rounded-lg border border-[#D5D8CA] dark:border-[#2A2F3D] p-0.5">
                    <button 
                      onClick={() => setDtModal({ open: true, mode: 'edit', data: dt })} 
                      className="p-1.5 text-[#485942] dark:text-zinc-400 hover:text-[#2E3D28] dark:hover:text-[#E6E8EE] hover:bg-[#DCE2CF]/50 dark:hover:bg-[#222736] rounded-md transition-colors"
                      title="Edit"
                    >
                      <Edit2 size={13} />
                    </button>
                    <button 
                      onClick={() => setDeleteDialog({
                        open: true,
                        type: 'dt',
                        id: dt.id,
                        title: 'Delete Delivery Term',
                        itemName: dt.name,
                        loading: false
                      })} 
                      className="p-1.5 text-[#485942] dark:text-zinc-400 hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 rounded-md transition-colors"
                      title="Delete"
                    >
                      <Trash2 size={13} />
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </SectionCard>

          {/* 4. Warranty Terms Section */}
          <SectionCard
            title="Warranty Terms"
            subtitle={`Default warranty coverage policies for ${activeDocLabel.toLowerCase()}s`}
            icon={<ShieldCheck size={17} className="text-[#2E3D28] dark:text-zinc-300" />}
            count={warrantyTerms.length}
            isLoading={isLoadingWt}
            onAdd={() => setWtModal({ open: true, mode: 'create', data: null })}
            emptyMessage={`No Warranty Terms configured for ${activeDocLabel}.`}
          >
            {warrantyTerms.map((wt) => (
              <div 
                key={wt.id} 
                className="group border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-xl p-3.5 hover:border-[#BAC3A6] dark:hover:border-zinc-700 hover:shadow-2xs transition-colors bg-white dark:bg-[#1D212C] relative shrink-0"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center gap-2 flex-wrap">
                      <h4 className="font-semibold text-[#2E3D28] dark:text-[#E6E8EE] text-xs truncate">{wt.name}</h4>
                      {wt.isDefault && (
                        <span className="shrink-0 px-2 py-0.5 bg-[#2E3D28] text-white text-[10px] font-semibold rounded-full shadow-2xs">
                          Default
                        </span>
                      )}
                      {!wt.isActive && (
                        <span className="shrink-0 px-2 py-0.5 bg-[#EDEEE4] text-[#485942] border border-[#D5D8CA] dark:bg-rose-950/40 dark:text-rose-400 text-[10px] font-medium rounded-full">
                          Inactive
                        </span>
                      )}
                    </div>
                    {wt.description && (
                      <p className="text-xs text-[#485942] dark:text-zinc-400 mt-1 whitespace-pre-wrap leading-relaxed line-clamp-2">
                        {wt.description}
                      </p>
                    )}
                  </div>
                  <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity shrink-0 bg-white dark:bg-[#161922] shadow-2xs rounded-lg border border-[#D5D8CA] dark:border-[#2A2F3D] p-0.5">
                    <button 
                      onClick={() => setWtModal({ open: true, mode: 'edit', data: wt })} 
                      className="p-1.5 text-[#485942] dark:text-zinc-400 hover:text-[#2E3D28] dark:hover:text-[#E6E8EE] hover:bg-[#DCE2CF]/50 dark:hover:bg-[#222736] rounded-md transition-colors"
                      title="Edit"
                    >
                      <Edit2 size={13} />
                    </button>
                    <button 
                      onClick={() => setDeleteDialog({
                        open: true,
                        type: 'wt',
                        id: wt.id,
                        title: 'Delete Warranty Term',
                        itemName: wt.name,
                        loading: false
                      })} 
                      className="p-1.5 text-[#485942] dark:text-zinc-400 hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 rounded-md transition-colors"
                      title="Delete"
                    >
                      <Trash2 size={13} />
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </SectionCard>

        </div>
        )}
      </div>

      {/* ── Modals ── */}
      {ptModal.open && (
        <GenericTermModal
          title="Payment Term"
          mode={ptModal.mode}
          initialData={ptModal.data}
          documentType={docType}
          companyId={companyId}
          useCreateMutation={useCreatePaymentTermMutation}
          useUpdateMutation={useUpdatePaymentTermMutation}
          namePlaceholder="e.g. Net 30"
          descPlaceholder="Payment due within 30 calendar days from invoice date..."
          onClose={() => setPtModal({ open: false, mode: 'create', data: null })}
        />
      )}

      {tcModal.open && (
        <TermsConditionModal
          mode={tcModal.mode}
          initialData={tcModal.data}
          documentType={docType}
          companyId={companyId}
          onClose={() => setTcModal({ open: false, mode: 'create', data: null })}
        />
      )}

      {dtModal.open && (
        <GenericTermModal
          title="Delivery Term"
          mode={dtModal.mode}
          initialData={dtModal.data}
          documentType={docType}
          companyId={companyId}
          useCreateMutation={useCreateDeliveryTermMutation}
          useUpdateMutation={useUpdateDeliveryTermMutation}
          namePlaceholder="e.g. Ex-Works / FOB"
          descPlaceholder="Goods made available at the seller's location..."
          onClose={() => setDtModal({ open: false, mode: 'create', data: null })}
        />
      )}

      {wtModal.open && (
        <GenericTermModal
          title="Warranty Term"
          mode={wtModal.mode}
          initialData={wtModal.data}
          documentType={docType}
          companyId={companyId}
          useCreateMutation={useCreateWarrantyTermMutation}
          useUpdateMutation={useUpdateWarrantyTermMutation}
          namePlaceholder="e.g. 1 Year Standard Manufacturer"
          descPlaceholder="Covers all manufacturing defects and parts for 12 months..."
          onClose={() => setWtModal({ open: false, mode: 'create', data: null })}
        />
      )}

      {/* ── Reusable Confirm Delete Modal ── */}
      <ConfirmModal
        open={deleteDialog.open}
        title={deleteDialog.title}
        message={`Are you sure you want to delete "${deleteDialog.itemName}"?`}
        details="This setting will no longer appear as a preset option in future sales documents."
        confirmLabel="Delete"
        cancelLabel="Cancel"
        isDestructive={true}
        loading={deleteDialog.loading}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeleteDialog({ open: false, type: null, id: null, title: '', itemName: '', loading: false })}
      />
    </div>
  );
}

/**
 * Reusable Section Card Container for Sales Settings panels
 */
function SectionCard({ title, subtitle, icon, count, isLoading, onAdd, emptyMessage, children }) {
  return (
    <div className="bg-[var(--color-surface)] dark:bg-[#161922] border border-[var(--color-border)] dark:border-[#2A2F3D] rounded-2xl shadow-2xs flex flex-col h-full min-h-[300px] overflow-hidden">
      {/* Card Header */}
      <div className="px-5 py-3.5 border-b border-[var(--color-border)] dark:border-[#2A2F3D] flex items-center justify-between bg-[var(--color-surface-2)]/60 dark:bg-[#1D212C]/60 shrink-0">
        <div className="flex items-center gap-2.5 min-w-0">
          <div className="w-8 h-8 rounded-lg bg-[var(--color-surface-2)] dark:bg-[#161922] text-[var(--color-text-primary)] dark:text-zinc-300 flex items-center justify-center shrink-0 border border-[var(--color-border)] dark:border-[#2A2F3D]">
            {icon}
          </div>
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <h3 className="text-sm font-bold text-[var(--color-text-primary)] dark:text-[#E6E8EE] tracking-tight">{title}</h3>
              {count > 0 && (
                <span className="px-1.5 py-0.2 bg-[var(--color-surface-2)] text-[var(--color-text-primary)] border border-[var(--color-border)] dark:bg-[#2A2F3D] dark:text-zinc-300 text-[10px] font-semibold rounded-full">
                  {count}
                </span>
              )}
            </div>
            <p className="text-[11px] text-[var(--color-text-secondary)] dark:text-zinc-400 truncate mt-0.5">{subtitle}</p>
          </div>
        </div>
        <button 
          onClick={onAdd}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] active:bg-[var(--color-primary-active)] dark:bg-[#4C8DFF] dark:hover:bg-[#3A78E6] text-white text-xs font-semibold rounded-lg transition-colors cursor-pointer shadow-2xs active:scale-95 shrink-0"
        >
          <Plus size={13} strokeWidth={2.5} />
          <span>Add</span>
        </button>
      </div>

      {/* Card Content List */}
      <div className="p-4 flex-1 overflow-y-auto flex flex-col gap-2.5 bg-[#F7F7F0]/40 dark:bg-[#0F1117]/30">
        {isLoading ? (
          <div className="flex-1 flex flex-col items-center justify-center text-zinc-400 dark:text-zinc-500 gap-2 py-8">
            <Loader2 size={20} className="animate-spin text-zinc-400 dark:text-zinc-500" />
            <span className="text-xs">Loading items...</span>
          </div>
        ) : count === 0 ? (
          <div className="flex-1 flex flex-col items-center justify-center text-[#485942] dark:text-zinc-500 text-xs p-6 text-center border-2 border-dashed border-[#D5D8CA] dark:border-[#2A2F3D] rounded-xl bg-white/60 dark:bg-[#161922]/50 my-auto">
            <FileText size={28} className="mb-2 text-[#7A8A6E] dark:text-zinc-600" />
            <p className="text-[#485942] dark:text-zinc-400 font-medium">{emptyMessage}</p>
            <p className="text-[11px] text-[#7A8A6E] dark:text-zinc-500 mt-1">Click "Add" above to create your first preset.</p>
          </div>
        ) : (
          children
        )}
      </div>
    </div>
  );
}

/**
 * Expandable Terms & Conditions Item
 */
function TermsConditionItem({ tc, onEdit, onDelete }) {
  const [expanded, setExpanded] = useState(false);
  
  return (
    <div className="group border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-xl p-3.5 hover:border-[#BAC3A6] dark:hover:border-zinc-700 hover:shadow-2xs transition-colors bg-white dark:bg-[#1D212C] relative shrink-0">
      <div className="flex items-start justify-between gap-3">
        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-2 flex-wrap">
            <h4 className="font-semibold text-[#2E3D28] dark:text-[#E6E8EE] text-xs truncate">{tc.title}</h4>
            {tc.isDefault && (
              <span className="shrink-0 px-2 py-0.5 bg-[#2E3D28] text-white text-[10px] font-semibold rounded-full shadow-2xs">
                Default
              </span>
            )}
            {!tc.isActive && (
              <span className="shrink-0 px-2 py-0.5 bg-[#EDEEE4] text-[#485942] border border-[#D5D8CA] dark:bg-rose-950/40 dark:text-rose-400 text-[10px] font-medium rounded-full">
                Inactive
              </span>
            )}
          </div>
          <div className={`text-xs text-[#485942] dark:text-zinc-300 mt-2 whitespace-pre-wrap leading-relaxed bg-[#EDEEE4]/50 dark:bg-[#161922] p-2.5 rounded-lg border border-[#D5D8CA] dark:border-[#2A2F3D] ${expanded ? '' : 'line-clamp-3'}`}>
            {tc.content}
          </div>
          {tc.content && tc.content.length > 140 && (
            <button 
              type="button"
              onClick={() => setExpanded(!expanded)} 
              className="mt-1.5 text-[11px] font-semibold text-[#2E3D28] dark:text-zinc-400 hover:text-[#3C4E34] dark:hover:text-[#E6E8EE] transition-colors inline-flex items-center gap-1 focus:outline-none cursor-pointer"
            >
              {expanded ? (
                <>Show less <ChevronUp size={12} /></>
              ) : (
                <>Show full terms <ChevronDown size={12} /></>
              )}
            </button>
          )}
        </div>
        <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity shrink-0 bg-white dark:bg-[#161922] shadow-2xs rounded-lg border border-[#D5D8CA] dark:border-[#2A2F3D] p-0.5">
          <button 
            onClick={() => onEdit(tc)} 
            className="p-1.5 text-[#485942] dark:text-zinc-400 hover:text-[#2E3D28] dark:hover:text-[#E6E8EE] hover:bg-[#DCE2CF]/50 dark:hover:bg-[#222736] rounded-md transition-colors"
            title="Edit"
          >
            <Edit2 size={13} />
          </button>
          <button 
            onClick={() => onDelete(tc.id, tc.title)} 
            className="p-1.5 text-[#485942] dark:text-zinc-400 hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40 rounded-md transition-colors"
            title="Delete"
          >
            <Trash2 size={13} />
          </button>
        </div>
      </div>
    </div>
  );
}

/**
 * Generic Modal for Payment Terms, Delivery Terms, and Warranty Terms
 */
function GenericTermModal({
  title,
  mode,
  initialData,
  documentType,
  companyId,
  useCreateMutation,
  useUpdateMutation,
  namePlaceholder,
  descPlaceholder,
  onClose,
}) {
  const dispatch = useDispatch();
  const [createItem, { isLoading: isCreating }] = useCreateMutation();
  const [updateItem, { isLoading: isUpdating }] = useUpdateMutation();

  const [formData, setFormData] = useState(initialData || {
    name: '',
    description: '',
    isDefault: false,
    isActive: true,
  });

  const isSubmitting = isCreating || isUpdating;

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      const payload = { ...formData, documentType, companyId };
      if (mode === 'create') {
        await createItem(payload).unwrap();
        dispatch(addAlert({ type: 'success', message: `${title} created successfully` }));
      } else {
        await updateItem({ id: initialData.id, ...payload }).unwrap();
        dispatch(addAlert({ type: 'success', message: `${title} updated successfully` }));
      }
      onClose();
    } catch (e) {
      // Handled by baseApi
    }
  };

  const modal = (
    <div aria-hidden="true" 
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-zinc-900/50 dark:bg-black/70 backdrop-blur-xs animate-fade-in"
      onClick={(e) => {
        if (e.target === e.currentTarget && !isSubmitting) onClose();
      }}
    >
      <div className="bg-[#F7F7F0] dark:bg-[#161922] rounded-2xl shadow-sm w-full max-w-md overflow-hidden border border-[#D5D8CA] dark:border-[#2A2F3D] animate-scale-in">
        <div className="px-6 py-4 border-b border-[#D5D8CA] dark:border-[#2A2F3D] flex items-center justify-between bg-[#EDEEE4]/60 dark:bg-[#1D212C]/50">
          <h3 className="text-sm sm:text-base font-bold text-[#2E3D28] dark:text-[#E6E8EE]">
            {mode === 'create' ? `Add ${title}` : `Edit ${title}`}
          </h3>
          <button 
            type="button"
            onClick={onClose} 
            disabled={isSubmitting}
            className="p-1 text-[#485942] dark:text-zinc-500 hover:text-[#2E3D28] dark:hover:text-zinc-300 hover:bg-[#DCE2CF]/60 dark:hover:bg-[#222736] rounded-lg transition-colors cursor-pointer"
          >
            <X size={17} />
          </button>
        </div>
        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          <div>
            <label className="block text-xs font-semibold text-[#2E3D28] dark:text-zinc-300 mb-1.5">
              Name <span className="text-rose-500">*</span>
            </label>
            <input 
              required
              type="text" 
              value={formData.name} 
              onChange={e => setFormData({ ...formData, name: e.target.value })}
              className="w-full h-9 px-3 text-xs bg-white dark:bg-[#1D212C] text-[#2E3D28] dark:text-[#E6E8EE] border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2E3D28]/15 dark:focus:ring-[#4C8DFF] focus:border-[#2E3D28] dark:focus:border-[#4C8DFF] transition-colors"
              placeholder={namePlaceholder}
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-[#2E3D28] dark:text-zinc-300 mb-1.5">
              Description <span className="text-rose-500">*</span>
            </label>
            <textarea 
              required
              rows={3}
              value={formData.description} 
              onChange={e => setFormData({ ...formData, description: e.target.value })}
              className="w-full px-3 py-2 text-xs bg-white dark:bg-[#1D212C] text-[#2E3D28] dark:text-[#E6E8EE] border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2E3D28]/15 dark:focus:ring-[#4C8DFF] focus:border-[#2E3D28] dark:focus:border-[#4C8DFF] transition-colors resize-y"
              placeholder={descPlaceholder}
            />
          </div>
          <div className="flex items-center gap-6 pt-1">
            <label className="flex items-center gap-2 text-xs font-medium text-[#2E3D28] dark:text-zinc-300 cursor-pointer select-none">
              <input 
                type="checkbox" 
                checked={formData.isDefault}
                onChange={e => setFormData({ ...formData, isDefault: e.target.checked })}
                className="w-4 h-4 rounded text-[#2E3D28] accent-[#2E3D28] focus:ring-[#2E3D28] dark:text-[#4C8DFF] dark:focus:ring-[#4C8DFF] border-[#D5D8CA] dark:border-[#2A2F3D] cursor-pointer"
              />
              Set as Default
            </label>
            <label className="flex items-center gap-2 text-xs font-medium text-[#2E3D28] dark:text-zinc-300 cursor-pointer select-none">
              <input 
                type="checkbox" 
                checked={formData.isActive}
                onChange={e => setFormData({ ...formData, isActive: e.target.checked })}
                className="w-4 h-4 rounded text-[#2E3D28] accent-[#2E3D28] focus:ring-[#2E3D28] dark:text-[#4C8DFF] dark:focus:ring-[#4C8DFF] border-[#D5D8CA] dark:border-[#2A2F3D] cursor-pointer"
              />
              Active
            </label>
          </div>
          <div className="pt-3 border-t border-[#D5D8CA] dark:border-[#2A2F3D] flex justify-end gap-2.5">
            <button 
              type="button" 
              onClick={onClose} 
              disabled={isSubmitting}
              className="h-8 px-4 text-xs font-medium text-[#485942] dark:text-zinc-400 bg-white dark:bg-[#1D212C] border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-lg hover:bg-[#EDEEE4] dark:hover:bg-[#222736] transition-colors cursor-pointer"
            >
              Cancel
            </button>
            <button 
              type="submit" 
              disabled={isSubmitting} 
              className="h-8 px-4 text-xs font-semibold text-white bg-[#2E3D28] hover:bg-[#3C4E34] active:bg-[#243320] dark:bg-[#4C8DFF] dark:hover:bg-[#3A78E6] rounded-lg transition-colors disabled:opacity-50 cursor-pointer flex items-center gap-1.5 shadow-2xs"
            >
              {isSubmitting ? (
                <>
                  <Loader2 size={13} className="animate-spin" />
                  <span>Saving...</span>
                </>
              ) : (
                <span>Save</span>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );

  return typeof document !== 'undefined' && document.body ? createPortal(modal, document.body) : modal;
}

/**
 * Dedicated Terms & Conditions Modal
 */
function TermsConditionModal({ mode, initialData, documentType, companyId, onClose }) {
  const dispatch = useDispatch();
  const [createTc, { isLoading: isCreating }] = useCreateTermsConditionMutation();
  const [updateTc, { isLoading: isUpdating }] = useUpdateTermsConditionMutation();

  const [formData, setFormData] = useState(initialData || {
    title: '',
    content: '',
    isDefault: false,
    isActive: true,
  });

  const isSubmitting = isCreating || isUpdating;

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      const payload = { ...formData, documentType, companyId };
      if (mode === 'create') {
        await createTc(payload).unwrap();
        dispatch(addAlert({ type: 'success', message: 'Terms & Conditions created successfully' }));
      } else {
        await updateTc({ id: initialData.id, ...payload }).unwrap();
        dispatch(addAlert({ type: 'success', message: 'Terms & Conditions updated successfully' }));
      }
      onClose();
    } catch (e) {
      // Handled by baseApi
    }
  };

  const modal = (
    <div aria-hidden="true" 
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-zinc-900/50 dark:bg-black/70 backdrop-blur-xs animate-fade-in"
      onClick={(e) => {
        if (e.target === e.currentTarget && !isSubmitting) onClose();
      }}
    >
      <div className="bg-[#F7F7F0] dark:bg-[#161922] rounded-2xl shadow-sm w-full max-w-xl overflow-hidden border border-[#D5D8CA] dark:border-[#2A2F3D] animate-scale-in">
        <div className="px-6 py-4 border-b border-[#D5D8CA] dark:border-[#2A2F3D] flex items-center justify-between bg-[#EDEEE4]/60 dark:bg-[#1D212C]/50">
          <h3 className="text-sm sm:text-base font-bold text-[#2E3D28] dark:text-[#E6E8EE]">
            {mode === 'create' ? 'Add Terms & Conditions' : 'Edit Terms & Conditions'}
          </h3>
          <button 
            type="button"
            onClick={onClose} 
            disabled={isSubmitting}
            className="p-1 text-[#485942] dark:text-zinc-500 hover:text-[#2E3D28] dark:hover:text-zinc-300 hover:bg-[#DCE2CF]/60 dark:hover:bg-[#222736] rounded-lg transition-colors cursor-pointer"
          >
            <X size={17} />
          </button>
        </div>
        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          <div>
            <label className="block text-xs font-semibold text-[#2E3D28] dark:text-zinc-300 mb-1.5">
              Title <span className="text-rose-500">*</span>
            </label>
            <input 
              required
              type="text" 
              value={formData.title} 
              onChange={e => setFormData({ ...formData, title: e.target.value })}
              className="w-full h-9 px-3 text-xs bg-white dark:bg-[#1D212C] text-[#2E3D28] dark:text-[#E6E8EE] border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2E3D28]/15 dark:focus:ring-[#4C8DFF] focus:border-[#2E3D28] dark:focus:border-[#4C8DFF] transition-colors"
              placeholder="e.g. Standard Quotation Terms & Conditions"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-[#2E3D28] dark:text-zinc-300 mb-1.5">
              Content <span className="text-rose-500">*</span>
            </label>
            <textarea 
              required
              rows={8}
              value={formData.content} 
              onChange={e => setFormData({ ...formData, content: e.target.value })}
              className="w-full px-3 py-2 text-xs bg-white dark:bg-[#1D212C] text-[#2E3D28] dark:text-[#E6E8EE] border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-lg focus:outline-none focus:ring-2 focus:ring-[#2E3D28]/15 dark:focus:ring-[#4C8DFF] focus:border-[#2E3D28] dark:focus:border-[#4C8DFF] font-mono transition-colors resize-y"
              placeholder="1. Payment must be made within the agreed timeline.&#10;2. Delivery is subject to inventory availability.&#10;3. Goods once sold are not returnable without prior approval."
            />
          </div>
          <div className="flex items-center gap-6 pt-1">
            <label className="flex items-center gap-2 text-xs font-medium text-[#2E3D28] dark:text-zinc-300 cursor-pointer select-none">
              <input 
                type="checkbox" 
                checked={formData.isDefault}
                onChange={e => setFormData({ ...formData, isDefault: e.target.checked })}
                className="w-4 h-4 rounded text-[#2E3D28] accent-[#2E3D28] focus:ring-[#2E3D28] dark:text-[#4C8DFF] dark:focus:ring-[#4C8DFF] border-[#D5D8CA] dark:border-[#2A2F3D] cursor-pointer"
              />
              Set as Default
            </label>
            <label className="flex items-center gap-2 text-xs font-medium text-[#2E3D28] dark:text-zinc-300 cursor-pointer select-none">
              <input 
                type="checkbox" 
                checked={formData.isActive}
                onChange={e => setFormData({ ...formData, isActive: e.target.checked })}
                className="w-4 h-4 rounded text-[#2E3D28] accent-[#2E3D28] focus:ring-[#2E3D28] dark:text-[#4C8DFF] dark:focus:ring-[#4C8DFF] border-[#D5D8CA] dark:border-[#2A2F3D] cursor-pointer"
              />
              Active
            </label>
          </div>
          <div className="pt-3 border-t border-[#D5D8CA] dark:border-[#2A2F3D] flex justify-end gap-2.5">
            <button 
              type="button" 
              onClick={onClose} 
              disabled={isSubmitting}
              className="h-8 px-4 text-xs font-medium text-[#485942] dark:text-zinc-400 bg-white dark:bg-[#1D212C] border border-[#D5D8CA] dark:border-[#2A2F3D] rounded-lg hover:bg-[#EDEEE4] dark:hover:bg-[#222736] transition-colors cursor-pointer"
            >
              Cancel
            </button>
            <button 
              type="submit" 
              disabled={isSubmitting} 
              className="h-8 px-4 text-xs font-semibold text-white bg-[#2E3D28] hover:bg-[#3C4E34] active:bg-[#243320] dark:bg-[#4C8DFF] dark:hover:bg-[#3A78E6] rounded-lg transition-colors disabled:opacity-50 cursor-pointer flex items-center gap-1.5 shadow-2xs"
            >
              {isSubmitting ? (
                <>
                  <Loader2 size={13} className="animate-spin" />
                  <span>Saving...</span>
                </>
              ) : (
                <span>Save Terms</span>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );

  return typeof document !== 'undefined' && document.body ? createPortal(modal, document.body) : modal;
}

