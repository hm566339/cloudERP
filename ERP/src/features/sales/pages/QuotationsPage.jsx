import React, { useState, useMemo } from 'react';
import { TableRowSkeleton } from '../../../components/common/SkeletonLoader';
import { Search, Plus, Filter, FileText, Edit, Trash2, Ban, CheckCircle, XCircle, ArrowRightCircle, CheckSquare, RotateCcw, SlidersHorizontal, ChevronDown, ChevronUp, X, RefreshCw, Mail, Download, Send, Check, FilePlus, Eye, Clock, ShoppingCart } from 'lucide-react';
import { useParams, useLocation, useNavigate } from 'react-router-dom';
import { useGetQuotationsQuery, useCreateQuotationMutation, useDeleteQuotationMutation, useLazyGetQuotationPdfQuery, useSendQuotationMutation, useSendQuotationEmailMutation, useAcceptQuotationMutation, useRejectQuotationMutation, useCancelQuotationMutation, useGetProformaInvoicesQuery, useCreateProformaInvoiceFromQuotationMutation, useGetSalesOrdersQuery, useGetSalesInvoicesByStatusQuery, useCreateSalesOrderFromQuotationMutation } from '../../../api/sales-crm';
import QuotationFormModal from '../components/QuotationFormModal';
import PIConversionFormModal from '../components/PIConversionFormModal';
import ActionableSearchInput from '../../../components/common/ActionableSearchInput';
import FILTER_CONFIGS from '../../../constants/filterConfigs';
import useApiFilters from '../../../hooks/useApiFilters';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import { useRBAC } from '../../../utils/rbac';
import { confirmDialog } from '../../../utils/confirmDialog';
import ExportModal from '../../../components/common/ExportModal';
import PageHeader from '../../../components/common/PageHeader';
import ModuleTabs, { salesTabs } from '../../../components/module-tabs';
import DataTable from '../../../components/data-table';
import AuditLogHover from '../../../components/common/AuditLogHover';
import PermissionGuard from '../../../components/common/PermissionGuard';
import { useKeyboardShortcuts } from '../../../context/ShortcutContext';
import { evaluateQuotationPiTransferEligibility } from '../utils/salesPipelineGuards';
import {
  formatDate,
  formatCurrency,
  getItemTaxRate,
  getQuotationOutstanding,
  calculateQuotationSummary
} from '../utils/quotationDataMapping';

export { formatDate, formatCurrency, getItemTaxRate, getQuotationOutstanding, calculateQuotationSummary };

export const renderStatusBadge = (status) => {
  const s = (status || 'DRAFT').toUpperCase();
  if (s === 'ACCEPTED' || s === 'CUSTOMER_ACCEPTED') return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-500/10 dark:text-emerald-400 dark:border-emerald-500/20">{s.replace(/_/g, ' ')}</span>;
  if (s === 'APPROVED') return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-500/10 dark:text-emerald-400 dark:border-emerald-500/20">APPROVED</span>;
  if (s === 'PENDING_APPROVAL') return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-500/10 dark:text-[#F5B544] dark:border-amber-500/20">PENDING APPROVAL</span>;
  if (s === 'CHANGES_REQUESTED') return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-orange-50 text-orange-700 border-orange-200 dark:bg-orange-500/10 dark:text-orange-400 dark:border-orange-500/20">CHANGES REQUESTED</span>;
  if (s === 'CONVERTED') return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-indigo-50 text-indigo-700 border-indigo-200 dark:bg-indigo-500/10 dark:text-indigo-400 dark:border-indigo-500/20">CONVERTED</span>;
  if (s === 'SENT') return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-500/10 dark:text-[#4C8DFF] dark:border-blue-500/20">{s}</span>;
  if (s === 'EXPIRED' || s === 'REJECTED' || s === 'CANCELLED') return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-red-50 text-red-700 border-red-200 dark:bg-red-500/10 dark:text-[#F0616D] dark:border-red-500/20">{s}</span>;
  if (s === 'DRAFT') return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-500/10 dark:text-[#F5B544] dark:border-amber-500/20">{s}</span>;
  return <span className="px-2.5 py-1 text-xs font-semibold rounded-md border bg-zinc-50 text-zinc-700 border-zinc-200 dark:bg-[#1D212C] dark:text-[#A0A6B5] dark:border-[#2A2F3D]">{s.replace(/_/g, ' ')}</span>;
};

export const QuotationOverview = ({ quote }) => {
  const curr = quote.quotationCurrency || quote.currency || 'INR';
  const cust = quote.customerInformation || quote.customer || {};
  const lineItems = quote.items || quote.lineItems || [];
  const terms = typeof quote.termsAndConditions === 'object' && quote.termsAndConditions !== null
    ? quote.termsAndConditions
    : {};
  const audit = quote.audit || {};

  const {
    subtotal,
    discountAmount,
    taxableAmount,
    cgst,
    sgst,
    igst,
    totalTax,
    otherCharges,
    roundOff,
    totalAmount,
    paidAmount,
    outstandingAmount,
    paymentPercentage,
    itemCount,
    daysOutstandingText,
    agingBucket: agingBucketText
  } = calculateQuotationSummary(quote);

  return (
    <div className="p-5 bg-white dark:bg-[#1D212C] border border-zinc-100 dark:border-[#2A2F3D] rounded-xl shadow-sm m-4 mb-2 animate-in fade-in slide-in-from-top-2 cursor-default" onClick={(e) => e.stopPropagation()}>
      <div className="flex items-center justify-between mb-4 pb-4 border-b border-zinc-100 dark:border-[#2A2F3D]">
        <div className="flex items-center gap-3">
          <span className="font-mono text-xs font-bold px-2.5 py-1 bg-zinc-100 dark:bg-[#161922] text-zinc-800 dark:text-[#E6E8EE] rounded border border-zinc-200 dark:border-[#2A2F3D]">
            {quote.quotationNumber || quote.quoteNo || '—'}
          </span>
          <div>
            <h3 className="text-lg font-bold text-zinc-900 dark:text-[#E6E8EE]">{cust.customerName || cust.companyName || quote.customerName || '—'} {(cust.customerCode || quote.customerCode) ? <span className="text-sm font-medium text-zinc-500 dark:text-[#6B7184]">({cust.customerCode || quote.customerCode})</span> : ''}</h3>
            <p className="text-xs text-zinc-500 dark:text-[#6B7184] mt-0.5">Date: {formatDate(quote.quotationDate)} | Valid Until: {formatDate(quote.validUntil)}</p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          {renderStatusBadge(quote.status)}
        </div>
      </div>
      <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 xl:grid-cols-7 gap-4 sm:gap-6 mb-6">
        <div>
          <p className="text-[8px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184]">Grand Total</p>
          <p className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE] mt-1">{formatCurrency(totalAmount, curr)}</p>
        </div>
        <div>
          <p className="text-[8px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184]">Outstanding</p>
          <p className="text-sm font-bold text-amber-600 dark:text-amber-400 mt-1">{formatCurrency(outstandingAmount, curr)}</p>
        </div>
        <div>
          <p className="text-[8px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184]">Payment %</p>
          <p className="text-sm font-bold text-emerald-600 dark:text-emerald-400 mt-1">{paymentPercentage}</p>
        </div>
        <div>
          <p className="text-[8px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184]">Item Count</p>
          <p className="text-sm font-medium text-zinc-900 dark:text-[#E6E8EE] mt-1">{itemCount}</p>
        </div>
        <div>
          <p className="text-[8px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184]">Days Outstanding</p>
          <p className="text-sm font-medium text-zinc-900 dark:text-[#E6E8EE] mt-1">{daysOutstandingText}</p>
        </div>
        <div>
          <p className="text-[8px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184]">Aging Bucket</p>
          <p className="text-sm font-medium text-zinc-900 dark:text-[#E6E8EE] mt-1">{agingBucketText}</p>
        </div>
        <div>
          <p className="text-[8px] font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184]">Currency</p>
          <p className="text-sm font-medium text-zinc-900 dark:text-[#E6E8EE] mt-1">{curr}</p>
        </div>
      </div>

      <div className="mb-6">
        <h4 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184] mb-3">Items</h4>
        <div className="border border-zinc-200 dark:border-[#2A2F3D] rounded-lg overflow-x-auto min-w-0 custom-scrollbar">
          <table className="w-full min-w-[750px] text-left text-sm">
            <thead className="bg-zinc-50 dark:bg-[#161922] border-b border-zinc-200 dark:border-[#2A2F3D]">
              <tr>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184]">Item/Product</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184]">HSN Code</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184]">Description</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184] text-right">Qty</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184]">Unit</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184] text-right">Rate</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184] text-right">Discount</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184] text-right">Tax</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184] text-right">Tax %</th>
                <th className="px-4 py-2 font-medium text-zinc-500 dark:text-[#6B7184] text-right">Line Total</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-100 dark:divide-[#2A2F3D]">
              {lineItems.length > 0 ? lineItems.map((it, i) => (
                <tr key={i} className="hover:bg-zinc-50/50 dark:hover:bg-[#222736]">
                  <td className="px-4 py-2 font-medium text-zinc-900 dark:text-[#E6E8EE]">{it.itemName || it.productName || it.name || '—'}</td>
                  <td className="px-4 py-2 font-mono text-xs text-zinc-600 dark:text-[#A0A6B5]">{it.hsnSacMaster?.code || it.hsnSacCode || it.hsnCode || '—'}</td>
                  <td className="px-4 py-2 text-zinc-500 dark:text-[#6B7184] truncate max-w-[120px]">{it.description || it.hsnSacMaster?.description || '—'}</td>
                  <td className="px-4 py-2 text-right text-zinc-900 dark:text-[#E6E8EE]">{it.quantity ?? 0}</td>
                  <td className="px-4 py-2 text-zinc-700 dark:text-[#A0A6B5]">{it.unit || it.uom || '—'}</td>
                  <td className="px-4 py-2 text-right text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(it.unitPrice || it.rate || 0, curr)}</td>
                  <td className="px-4 py-2 text-right text-zinc-700 dark:text-[#A0A6B5]">{formatCurrency(it.discountAmount || 0, curr)}</td>
                  <td className="px-4 py-2 text-right text-zinc-700 dark:text-[#A0A6B5]">{formatCurrency(it.taxAmount || 0, curr)}</td>
                  <td className="px-4 py-2 text-right text-zinc-700 dark:text-[#A0A6B5]">{getItemTaxRate(it)}</td>
                  <td className="px-4 py-2 text-right font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(it.totalAmount || it.lineTotal || 0, curr)}</td>
                </tr>
              )) : (
                <tr><td colSpan={10} className="px-4 py-4 text-center text-zinc-400 dark:text-[#6B7184]">No items available</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
        <div>
          <h4 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184] mb-3">Additional Details</h4>
          <div className="space-y-3 text-sm">
            <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Payment Terms</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE] text-right">{quote.paymentTerms || terms.paymentTerms || '—'}</span></div>
            <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Delivery Terms</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE] text-right">{quote.deliveryTerms || terms.deliveryTerms || '—'}</span></div>
            <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Warranty Terms</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE] text-right">{quote.warrantyTerms || terms.warrantyTerms || '—'}</span></div>
            <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Created By</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE] text-right">{audit.created?.by?.username || audit.createdBy || quote.createdByName || (typeof quote.createdBy === 'string' ? quote.createdBy : '—')}</span></div>
            <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Created Date</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE] text-right">{formatDate(audit.created?.at || quote.createdAt)}</span></div>
            <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Updated Date</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE] text-right">{formatDate(audit.updated?.at || quote.updatedAt)}</span></div>
            <div>
              <span className="text-zinc-500 dark:text-[#6B7184] block mb-1">Notes</span>
              <p className="text-zinc-800 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#161922] p-2 rounded border border-zinc-100 dark:border-[#2A2F3D] text-xs min-h-[32px] whitespace-pre-wrap">{quote.notes || (typeof quote.termsAndConditions === 'string' ? '' : terms.notes) || '—'}</p>
            </div>
            <div>
              <span className="text-zinc-500 dark:text-[#6B7184] block mb-1">Terms & Conditions</span>
              <p className="text-zinc-800 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#161922] p-2 rounded border border-zinc-100 dark:border-[#2A2F3D] text-xs min-h-[32px] whitespace-pre-wrap">{typeof quote.termsAndConditions === 'string' ? quote.termsAndConditions : (terms.termsAndConditions || '—')}</p>
            </div>
          </div>
        </div>
        <div>
          <h4 className="text-xs font-bold uppercase tracking-wider text-zinc-500 dark:text-[#6B7184] mb-3">Amount Summary</h4>
          <div className="space-y-2 text-sm bg-zinc-50 dark:bg-[#161922] p-4 rounded-lg border border-zinc-200 dark:border-[#2A2F3D]">
            <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Subtotal</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(subtotal, curr)}</span></div>
            {discountAmount > 0 && (
              <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Discount</span><span className="font-medium text-red-600 dark:text-red-400">-{formatCurrency(discountAmount, curr)}</span></div>
            )}
            <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Taxable Amount</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(taxableAmount, curr)}</span></div>
            {cgst > 0 && (
              <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">CGST</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(cgst, curr)}</span></div>
            )}
            {sgst > 0 && (
              <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">SGST</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(sgst, curr)}</span></div>
            )}
            {igst > 0 && (
              <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">IGST</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(igst, curr)}</span></div>
            )}
            {cgst === 0 && sgst === 0 && igst === 0 && totalTax > 0 && (
              <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Tax</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(totalTax, curr)}</span></div>
            )}
            {otherCharges > 0 && (
              <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Other Charges</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(otherCharges, curr)}</span></div>
            )}
            {roundOff !== 0 && (
              <div className="flex justify-between"><span className="text-zinc-500 dark:text-[#6B7184]">Round Off</span><span className="font-medium text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(roundOff, curr)}</span></div>
            )}
            <div className="pt-2 mt-2 border-t border-zinc-200 dark:border-[#2A2F3D] flex justify-between items-center">
              <span className="font-bold text-zinc-900 dark:text-[#E6E8EE]">Grand Total</span>
              <span className="font-bold text-lg text-zinc-900 dark:text-[#E6E8EE]">{formatCurrency(totalAmount, curr)}</span>
            </div>
            {paidAmount > 0 && (
              <div className="flex justify-between mt-1"><span className="text-zinc-500 dark:text-[#6B7184]">Paid Amount</span><span className="font-medium text-emerald-600 dark:text-emerald-400">{formatCurrency(paidAmount, curr)}</span></div>
            )}
            <div className="flex justify-between mt-1"><span className="text-zinc-500 dark:text-[#6B7184] font-bold">Outstanding Amount</span><span className="font-bold text-amber-600 dark:text-amber-400">{formatCurrency(outstandingAmount, curr)}</span></div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default function QuotationsPage() {
  const companyId = useParams().companyId || JSON.parse(localStorage.getItem("selected_company"))?.id || JSON.parse(localStorage.getItem("auth_user"))?.companyCode;

  const { filterBarProps, paginationProps, sortBy, setSortBy, sortOrder, setSortOrder, filters, page, pageSize, handleColumnSort, apiParams } = useApiFilters(FILTER_CONFIGS.quotations || {}, { defaultPageSize: 10, defaultSortBy: 'createdAt,desc' });
  const rbac = useRBAC();
  const { canCreate, canEdit, canDelete, canApprove } = rbac;

  const { data: apiResponse, isLoading, isFetching, refetch } = useGetQuotationsQuery({ companyId, ...apiParams });
  const [createQuotation, { isLoading: isCreating }] = useCreateQuotationMutation();
  const [deleteQuotation] = useDeleteQuotationMutation();
  const dispatch = useAppDispatch();
  const navigate = useNavigate();

  const [downloadPdf] = useLazyGetQuotationPdfQuery();
  const [sendEmail] = useSendQuotationMutation();
  const [sendQuotationEmail, { isLoading: isSendingEmail }] = useSendQuotationEmailMutation();
  const [acceptQuotation] = useAcceptQuotationMutation();
  const [rejectQuotation] = useRejectQuotationMutation();
  const [cancelQuotation] = useCancelQuotationMutation();

  const [isFormOpen, setIsFormOpen] = useState(false);
  const [editQuoteId, setEditQuoteId] = useState(null);

  const [isSendEmailModalOpen, setIsSendEmailModalOpen] = useState(false);
  const [quotationToSendEmail, setQuotationToSendEmail] = useState(null);

  // PI Creation Modal state
  const [isPIModalOpen, setIsPIModalOpen] = useState(false);
  const [targetQuotation, setTargetQuotation] = useState(null);
  // Map: quotationId -> { piId, piNumber } for quotations that already have a PI
  const [createdPiMap, setCreatedPiMap] = useState({});

  // Direct SO state
  const [createdSoMap, setCreatedSoMap] = useState({});
  const [createSalesOrderFromQuotation, { isLoading: isCreatingSO }] = useCreateSalesOrderFromQuotationMutation();

  // Custom states matching Sales Invoices
  const [selectedQuotations, setSelectedQuotations] = useState([]);
  const [isDownloadingBulk, setIsDownloadingBulk] = useState(false);
  const [isEmailingBulk, setIsEmailingBulk] = useState(false);
  const [isExportModalOpen, setIsExportModalOpen] = useState(false);
  const [showAdvancedFilters, setShowAdvancedFilters] = useState(false);

  const [expandedRowId, setExpandedRowId] = useState(null);
  const toggleRow = (id) => {
    setExpandedRowId(prev => prev === id ? null : id);
  };
  const quotesShortcuts = useMemo(() => ({
    EXPORT_CURRENT: () => setIsExportModalOpen(true),
    PRINT_CURRENT: () => window.print(),
    TOGGLE_REPORT_DETAIL: () => {
      setExpandedRowId((prev) => {
        if (prev) return null;
        const list = Array.isArray(apiResponse) ? apiResponse : (apiResponse?.content || apiResponse?.data || []);
        return list[0]?.id || null;
      });
    },
  }), [apiResponse]);
  useKeyboardShortcuts(quotesShortcuts);

  const quotes = Array.isArray(apiResponse)
    ? apiResponse
    : (apiResponse?.data?.content || apiResponse?.content || (Array.isArray(apiResponse?.data) ? apiResponse.data : []));
  const serverPagination = apiResponse?.pagination || apiResponse?.page || (apiResponse?.data && !Array.isArray(apiResponse.data) ? apiResponse.data : {});
  const totalElements = apiResponse?.data?.totalElements ?? apiResponse?.totalElements ?? serverPagination.totalElements ?? serverPagination.totalCount ?? quotes.length;
  const totalPages = apiResponse?.data?.totalPages ?? apiResponse?.totalPages ?? serverPagination.totalPages ?? Math.max(1, Math.ceil(totalElements / (pageSize || 10)));

  const finalFilterBarProps = {
    ...filterBarProps,
    filters: (filterBarProps.filters || []).map(f => {
      if (f.key === 'customerName') {
        const uniqueCustomers = Array.from(new Set(quotes.map(q => q.customer?.customerName || q.customerName).filter(Boolean)));
        return { ...f, options: uniqueCustomers.map(c => ({ label: c, value: c })) };
      }
      return f;
    })
  };

  const activeAdvancedFilterCount = React.useMemo(() => {
    const keys = ['validUntilFrom', 'validUntilTo', 'customerName'];
    return keys.filter(k => {
      const val = (filterBarProps.filters || []).find(f => f.key === k)?.value;
      return val !== undefined && val !== null && String(val).trim() !== '';
    }).length;
  }, [filterBarProps.filters]);

  const handleCreateQuote = async (data) => {
    try {
      await createQuotation({ companyId, ...data }).unwrap();
      setIsFormOpen(false);
      dispatch(addAlert({ type: 'success', message: 'Quotation created successfully' }));
      refetch();
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: err?.data?.message || 'Failed to create quotation' }));
    }
  };

  const handleSend = async (id) => {
    if (await confirmDialog({ message: 'Are you sure you want to mark this quotation as SENT?' })) {
      try {
        await sendEmail({ id, companyId }).unwrap();
        dispatch(addAlert({ type: 'success', message: `Quotation marked as SENT` }));
        refetch();
      } catch (err) {
        dispatch(addAlert({ type: 'error', message: err?.data?.message || `Failed to mark as SENT` }));
      }
    }
  };

  const handleAccept = async (id) => {
    if (await confirmDialog({ message: 'Are you sure you want to accept this quotation? This will lock it from further editing.' })) {
      try {
        await acceptQuotation({ id, companyId }).unwrap();
        dispatch(addAlert({ type: 'success', message: `Quotation marked as ACCEPTED` }));
        refetch();
      } catch (err) {
        dispatch(addAlert({ type: 'error', message: err?.data?.message || `Failed to accept quotation` }));
      }
    }
  };

  const handleReject = async (id) => {
    if (await confirmDialog({ message: 'Are you sure you want to reject this quotation?' })) {
      try {
        await rejectQuotation({ id, companyId }).unwrap();
        dispatch(addAlert({ type: 'success', message: `Quotation marked as REJECTED` }));
        refetch();
      } catch (err) {
        dispatch(addAlert({ type: 'error', message: err?.data?.message || `Failed to reject quotation` }));
      }
    }
  };

  const handleCancel = async (id) => {
    if (await confirmDialog({ message: 'Are you sure you want to cancel this quotation?' })) {
      try {
        await cancelQuotation({ id, companyId }).unwrap();
        dispatch(addAlert({ type: 'success', message: `Quotation marked as CANCELLED` }));
        refetch();
      } catch (err) {
        dispatch(addAlert({ type: 'error', message: err?.data?.message || `Failed to cancel quotation` }));
      }
    }
  };

  const handleSendEmail = async () => {
    try {
      const response = await sendQuotationEmail({ id: quotationToSendEmail.id, companyId }).unwrap();
      if (response?.success && response?.data?.emailStatus === 'SENT') {
        dispatch(addAlert({ type: 'success', message: 'Quotation email sent successfully' }));
      } else {
        dispatch(addAlert({ type: 'error', message: response?.message || 'Failed to send quotation email.' }));
      }
    } catch (err) {
      dispatch(addAlert({ type: 'error', message: err?.data?.message || 'Failed to send quotation email.' }));
    } finally {
      setIsSendEmailModalOpen(false);
      setQuotationToSendEmail(null);
    }
  };

  // Fetch PIs and SOs to determine which ACCEPTED quotations already have a PI or SO.
  const acceptedQuotationIds = useMemo(() =>
    quotes.filter(q => q.status === 'ACCEPTED' || q.status === 'CUSTOMER_ACCEPTED').map(q => q.id),
    [quotes]
  );

  const { data: piListData } = useGetProformaInvoicesQuery(
    { companyId, size: 200 },
    { skip: !companyId || acceptedQuotationIds.length === 0 }
  );

  const { data: soListData } = useGetSalesOrdersQuery(
    { companyId, size: 200 },
    { skip: !companyId || acceptedQuotationIds.length === 0 }
  );

  const { data: fullyPaidInvoicesData } = useGetSalesInvoicesByStatusQuery(
    { companyId, status: 'FULLY_PAID' },
    { skip: !companyId || acceptedQuotationIds.length === 0 }
  );

  // Set of customer IDs who have at least one fully paid invoice
  const eligibleCustomerIds = useMemo(() => {
    const list = Array.isArray(fullyPaidInvoicesData)
      ? fullyPaidInvoicesData
      : fullyPaidInvoicesData?.content || fullyPaidInvoicesData?.data || [];
    const ids = new Set();
    list.forEach(inv => {
      if (inv.customerId) ids.add(inv.customerId);
    });
    return ids;
  }, [fullyPaidInvoicesData]);

  // Build a sourceQuotationId -> PI map
  const quotationToPiMap = useMemo(() => {
    const piList = Array.isArray(piListData)
      ? piListData
      : piListData?.content || piListData?.data || [];
    const map = {};
    piList.forEach(pi => {
      if (pi.sourceQuotationId) {
        map[pi.sourceQuotationId] = { piId: pi.id, piNumber: pi.piNumber };
      }
    });
    return { ...map, ...createdPiMap };
  }, [piListData, createdPiMap]);

  // Build a sourceQuotationId -> SO map
  const quotationToSoMap = useMemo(() => {
    const soList = Array.isArray(soListData)
      ? soListData
      : soListData?.content || soListData?.data || [];
    const map = {};
    soList.forEach(so => {
      if (so.sourceQuotationId) {
        map[so.sourceQuotationId] = { soId: so.id, soNumber: so.soNumber };
      }
    });
    return { ...map, ...createdSoMap };
  }, [soListData, createdSoMap]);

  const handleCreateSO = async (quotation) => {
    if (isCreatingSO) return;
    if (await confirmDialog({
      title: "Create Sales Order?",
      message: 'Create a Sales Order directly from this accepted quotation?',
      confirmText: 'Create Sales Order'
    })) {
      try {
        const res = await createSalesOrderFromQuotation({ quotationId: quotation.id, companyId }).unwrap();
        const soNum = res?.data?.soNumber ? ` ${res.data.soNumber}` : '';
        dispatch(addAlert({ type: 'success', message: `Sales Order created successfully${soNum}` }));
        if (res?.data?.id) {
          setCreatedSoMap(prev => ({
            ...prev,
            [quotation.id]: { soId: res.data.id, soNumber: res.data.soNumber || '' }
          }));
          navigate(`/accounts/transactions/sales-orders/${res.data.id}`);
        }
        refetch();
      } catch (err) {
        let msg = 'Unable to create Sales Order. Please try again.';
        if (err?.status === 400 && err?.data?.message) {
          msg = err.data.message;
        } else if (err?.status === 404) {
          msg = 'Quotation not found.';
        } else if (err?.data?.message) {
          msg = err.data.message;
        }
        dispatch(addAlert({ type: 'error', message: msg }));
      }
    }
  };

  const handleCreatePI = (quotation) => {
    if (quotation.status !== 'ACCEPTED') {
      dispatch(addAlert({ type: 'error', message: 'Only ACCEPTED quotations can be converted into a Proforma Invoice.' }));
      return;
    }
    setTargetQuotation(quotation);
    setIsPIModalOpen(true);
  };

  const handlePISuccess = (piId, piNumber) => {
    setIsPIModalOpen(false);
    setTargetQuotation(null);
    if (piId && targetQuotation) {
      setCreatedPiMap(prev => ({
        ...prev,
        [targetQuotation.id]: { piId, piNumber: piNumber || '' }
      }));
    }
    refetch();
  };
  const handleDelete = async (id) => {
    if (await confirmDialog({ message: 'Are you sure you want to delete this quotation?' })) {
      try {
        await deleteQuotation({ id, companyId }).unwrap();
        dispatch(addAlert({ type: 'success', message: 'Quotation deleted successfully' }));
        refetch();
      } catch (err) {
        dispatch(addAlert({ type: 'error', message: err?.data?.message || 'Failed to delete quotation' }));
      }
    }
  };

  const handleSelectAll = (e) => {
    if (e.target.checked) {
      setSelectedQuotations(quotes.map(q => q.id));
    } else {
      setSelectedQuotations([]);
    }
  };

  const handleSelectOne = (e, id) => {
    if (e.target.checked) {
      setSelectedQuotations(prev => [...prev, id]);
    } else {
      setSelectedQuotations(prev => prev.filter(item => item !== id));
    }
  };

  const handleBulkDownload = async () => {
    setIsDownloadingBulk(true);
    let successCount = 0;
    for (const id of selectedQuotations) {
      try {
        const response = await downloadPdf({ id, companyId }).unwrap();
        const blob = response instanceof Blob ? response : new Blob([response?.data || response], { type: 'application/pdf' });
        const url = window.URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.setAttribute('download', `Sales_Quotation_${id}.pdf`);
        document.body.appendChild(link);
        link.click();
        link.remove();
        window.URL.revokeObjectURL(url);
        successCount++;
      } catch (err) {
        console.error(`Failed to download PDF for quotation ${id}`, err);
      }
    }
    setIsDownloadingBulk(false);
    if (successCount > 0) {
      dispatch(addAlert({ type: 'success', message: `Successfully downloaded ${successCount} PDF(s)` }));
    }
    if (successCount < selectedQuotations.length) {
      dispatch(addAlert({ type: 'error', message: `Failed to download ${selectedQuotations.length - successCount} PDF(s)` }));
    }
  };

  const handleBulkEmail = async () => {
    if (await confirmDialog({ message: `Are you sure you want to email ${selectedQuotations.length} quotation(s)?` })) {
      setIsEmailingBulk(true);
      let successCount = 0;
      for (const id of selectedQuotations) {
        try {
          await sendEmail({ id, companyId }).unwrap();
          successCount++;
        } catch (err) {
          console.error(`Failed to email quotation ${id}`, err);
        }
      }
      setIsEmailingBulk(false);
      if (successCount > 0) {
        dispatch(addAlert({ type: 'success', message: `Successfully emailed ${successCount} quotation(s)` }));
      }
      if (successCount < selectedQuotations.length) {
        dispatch(addAlert({ type: 'error', message: `Failed to email ${selectedQuotations.length - successCount} quotation(s)` }));
      }
    }
  };

  const columns = useMemo(() => [
    {
      key: 'quotationNumber',
      label: 'QUOTE NO.',
      sortable: true,
      render: (val, row) => (
        <div className="flex items-center gap-2">
          <FileText size={14} className="text-zinc-400" />
          <span className="font-mono text-xs font-semibold text-primary">{row.quotationNumber || row.quoteNo || '—'}</span>
        </div>
      )
    },
    {
      key: 'customerName',
      label: 'CUSTOMER',
      sortable: true,
      render: (val, row) => (
        <div>
          <div className="font-semibold text-zinc-900 dark:text-[#E6E8EE]">{row.customer?.customerName || row.customerName || '—'}</div>
          {(row.customer?.customerCode || row.customerCode) && (
            <div className="text-[8.8px] text-zinc-500 dark:text-[#6B7184] mt-0.5">{row.customer?.customerCode || row.customerCode}</div>
          )}
        </div>
      )
    },
    {
      key: 'quotationDate',
      label: 'DATE',
      sortable: true,
      render: (val, row) => formatDate(row.quotationDate || val)
    },
    {
      key: 'validUntil',
      label: 'VALID UNTIL',
      render: (val, row) => formatDate(row.validUntil || val)
    },
    {
      key: 'totalAmount',
      label: 'TOTAL AMOUNT',
      sortable: true,
      align: 'right',
      render: (val, row) => (
        <span className="font-medium text-zinc-800 dark:text-[#E6E8EE]">{formatCurrency(row.totalAmount ?? val, row.quotationCurrency || row.currency)}</span>
      )
    },
    {
      key: 'outstanding',
      label: 'OUTSTANDING',
      align: 'right',
      render: (val, row) => (
        <span className="font-medium text-amber-600 dark:text-amber-400">{formatCurrency(getQuotationOutstanding(row), row.quotationCurrency || row.currency)}</span>
      )
    },
    {
      key: 'status',
      label: 'STATUS',
      sortable: true,
      align: 'center',
      render: (val, row) => renderStatusBadge(row.status || val)
    }
  ], []);

  const basicFilters = useMemo(() => [
    {
      key: 'status',
      label: 'Status',
      type: 'select',
      hideAllOption: true,
      options: ((finalFilterBarProps.filters || []).find(f => f.key === 'status')?.options || [
        { label: 'All Statuses', value: '' },
        { label: 'Draft', value: 'DRAFT' },
        { label: 'Pending Approval', value: 'PENDING_APPROVAL' },
        { label: 'Approved', value: 'APPROVED' },
        { label: 'Changes Requested', value: 'CHANGES_REQUESTED' },
        { label: 'Customer Accepted', value: 'CUSTOMER_ACCEPTED' },
        { label: 'Sent', value: 'SENT' },
        { label: 'Accepted', value: 'ACCEPTED' },
        { label: 'Converted', value: 'CONVERTED' },
        { label: 'Rejected', value: 'REJECTED' },
        { label: 'Expired', value: 'EXPIRED' },
        { label: 'Cancelled', value: 'CANCELLED' }
      ])
    },
    {
      key: 'quotationDateFrom',
      label: 'Date From',
      type: 'date'
    },
    {
      key: 'quotationDateTo',
      label: 'Date To',
      type: 'date'
    }
  ], [finalFilterBarProps.filters]);

  const advancedFilters = useMemo(() => [
    {
      title: 'Date Filters',
      fields: [
        {
          key: 'validUntilFrom',
          label: 'Valid Until From',
          type: 'date'
        },
        {
          key: 'validUntilTo',
          label: 'Valid Until To',
          type: 'date'
        }
      ]
    },
    {
      title: 'Customer Filters',
      fields: [
        {
          key: 'customerName',
          label: 'Customer',
          type: 'select',
          options: [
            { label: 'All Customers', value: '' },
            ...((finalFilterBarProps.filters || []).find(f => f.key === 'customerName')?.options || [])
          ]
        }
      ]
    }
  ], [finalFilterBarProps.filters]);

  const filterValues = useMemo(() => {
    const obj = {};
    (filterBarProps.filters || []).forEach(f => {
      if (f.value !== undefined && f.value !== null) {
        obj[f.key] = f.value;
      }
    });
    return obj;
  }, [filterBarProps.filters]);

  const getRowActions = (q) => [
    {
      key: 'view',
      label: 'View Quotation',
      tooltip: 'View Quotation',
      'aria-label': 'View Quotation',
      icon: <Eye size={14} />,
      onClick: () => navigate(q.id),
      className: 'text-zinc-600 hover:text-indigo-600'
    },
    {
      key: 'audit',
      component: ({ row }) => <AuditLogHover audit={row.audit} />
    },
    ...(canEdit() ? [
      {
        key: 'edit',
        label: 'Edit Quotation',
        tooltip: 'Edit Quotation',
        'aria-label': 'Edit Quotation',
        icon: <Edit size={14} />,
        onClick: () => { setEditQuoteId(q.id); setIsFormOpen(true); },
        className: 'text-zinc-600 hover:text-blue-600'
      }
    ] : []),
    ...(canDelete() ? [
      {
        key: 'delete',
        label: 'Delete Quotation',
        tooltip: 'Delete Quotation',
        'aria-label': 'Delete Quotation',
        icon: <Trash2 size={14} />,
        danger: true,
        onClick: () => handleDelete(q.id),
        className: 'text-red-600 hover:text-red-700'
      }
    ] : []),
    ...(q.status === 'DRAFT' && canEdit() ? [
      {
        key: 'send',
        label: 'Send Quotation',
        tooltip: 'Send Quotation to Customer',
        'aria-label': 'Send Quotation to Customer',
        icon: <Send size={14} />,
        onClick: () => handleSend(q.id),
        className: 'text-zinc-900 hover:text-zinc-700'
      }
    ] : []),
    {
      key: 'email',
      label: 'Send Email',
      tooltip: q.customer?.email || q.customerEmail ? 'Send Quotation via Email' : 'No customer email available',
      'aria-label': 'Send Quotation via Email',
      icon: <Mail size={14} />,
      disabled: !q.customer?.email && !q.customerEmail,
      onClick: () => {
        if (!q.customer?.email && !q.customerEmail) return;
        setQuotationToSendEmail(q);
        setIsSendEmailModalOpen(true);
      },
      className: 'text-zinc-900 hover:text-zinc-700'
    },
    ...(q.status === 'SENT' && canApprove() ? [
      {
        key: 'accept',
        label: 'Accept Quotation',
        tooltip: 'Mark Quotation as Accepted',
        'aria-label': 'Mark Quotation as Accepted',
        icon: <Check size={14} />,
        onClick: () => handleAccept(q.id),
        className: 'text-emerald-600 hover:text-emerald-700'
      },
      {
        key: 'reject',
        label: 'Reject Quotation',
        tooltip: 'Mark Quotation as Rejected',
        'aria-label': 'Mark Quotation as Rejected',
        icon: <XCircle size={14} />,
        danger: true,
        onClick: () => handleReject(q.id),
        className: 'text-red-600 hover:text-red-700'
      }
    ] : []),
        ...((q.status === 'ACCEPTED' || q.status === 'CUSTOMER_ACCEPTED') ? (() => {
          const piElig = evaluateQuotationPiTransferEligibility(q, rbac);
          const canCreateSo = canCreate('SALES_ORDERS');
          return [
            {
          key: 'convert-pi',
          label: 'Create PI',
        tooltip: piElig.allowed ? 'Convert to Proforma Invoice' : piElig.reason,
        'aria-label': 'Convert to Proforma Invoice',
        icon: <FilePlus size={14} />,
        disabled: !piElig.allowed,
        onClick: () => {
          if (!piElig.allowed) {
            dispatch(addAlert({ type: 'warning', message: piElig.reason }));
            return;
          }
          handleCreatePI(q);
        },
        className: piElig.allowed ? 'text-emerald-600 hover:text-emerald-700' : 'text-zinc-400 cursor-not-allowed'
        },
        ...(!quotationToSoMap[q.id] && canCreateSo ? [
  {
    key: 'convert-so',
    label: 'Create Sales Order',
    tooltip: piElig.allowed ? 'Convert to Sales Order' : piElig.reason,
    'aria-label': 'Convert to Sales Order',
    icon: <ArrowRightCircle size={14} />,
    disabled: !piElig.allowed,
    onClick: () => {
      if (!piElig.allowed) {
        dispatch(addAlert({ type: 'warning', message: piElig.reason }));
        return;
      }
      handleCreateSO(q);
    },
    className: 'text-zinc-900 hover:text-zinc-700'
  }
] : []),
      ...(quotationToPiMap[q.id] ? [
  {
    key: 'view-pi',
    label: `View PI: ${quotationToPiMap[q.id].piNumber || ''}`,
    tooltip: `View Linked Proforma Invoice (${quotationToPiMap[q.id].piNumber || ''})`,
    'aria-label': `View Linked Proforma Invoice ${quotationToPiMap[q.id].piNumber || ''}`,
    icon: <Clock size={14} />,
    onClick: () => navigate(`/accounts/transactions/proforma-invoices/${quotationToPiMap[q.id].piId}`),
    className: 'text-violet-600 hover:text-violet-700'
  }
] : []),
      ...(quotationToSoMap[q.id] ? [
  {
    key: 'view-so',
    label: `View SO: ${quotationToSoMap[q.id].soNumber || ''}`,
    tooltip: `View Linked Sales Order (${quotationToSoMap[q.id].soNumber || ''})`,
    'aria-label': `View Linked Sales Order ${quotationToSoMap[q.id].soNumber || ''}`,
    icon: <ShoppingCart size={14} />,
    onClick: () => navigate(`/accounts/transactions/sales-orders/${quotationToSoMap[q.id].soId}`),
    className: 'text-zinc-900 hover:text-zinc-700'
  }
] : [])
    ];
    }) (): []),
    ...(['DRAFT', 'SENT'].includes(q.status) && canEdit() ? [
  {
    key: 'cancel',
    label: 'Cancel Quotation',
    tooltip: 'Cancel Quotation',
    'aria-label': 'Cancel Quotation',
    icon: <Ban size={14} />,
    danger: true,
    onClick: () => handleCancel(q.id),
    className: 'text-red-600 hover:text-red-700'
  }
] : [])
  ];

const DEFAULT_COLUMNS = ['quotationNumber', 'customerName', 'quotationDate', 'validUntil', 'totalAmount', 'outstanding', 'status', 'actions'];
const [visibleColumns, setVisibleColumns] = useState(() => {
  try {
    const saved = localStorage.getItem('quotations_visible_columns');
    return saved ? JSON.parse(saved) : DEFAULT_COLUMNS;
  } catch {
    return DEFAULT_COLUMNS;
  }
});

return (
  <div className="flex flex-col h-full bg-[var(--color-bg-base)] dark:bg-[var(--color-bg-base)] animate-in fade-in">
    {/* Top Header */}
    <PageHeader
      title="Quotations"
      description="Manage sales quotations"
      icon={FileText}
    >
      <PermissionGuard permission="QUOTATIONS:CREATE">
        <button
          onClick={() => { setEditQuoteId(null); setIsFormOpen(true); }}
          className="btn-primary flex items-center gap-2"
        >
          <Plus size={16} /> <span>New Quotation</span>
        </button>
      </PermissionGuard>
    </PageHeader>

    {/* ── Module Tabs ── */}
    <ModuleTabs tabs={salesTabs} />

    {/* Main Content Area */}
    <div className="flex-1 p-6 overflow-hidden flex flex-col">
      <DataTable
        permissionFeature="QUOTATIONS"
        selectable
        rowKey="id"
        selectedRows={selectedQuotations}
        onSelectionChange={setSelectedQuotations}
        bulkActions={[
          {
            key: 'email',
            label: isEmailingBulk ? 'Emailing...' : 'Email',
            icon: isEmailingBulk ? <RefreshCw size={14} className="animate-spin" /> : <Mail size={14} />,
            disabled: isEmailingBulk || isDownloadingBulk,
            onClick: handleBulkEmail
          },
          {
            key: 'download',
            label: isDownloadingBulk ? 'Downloading...' : 'Download PDF',
            icon: isDownloadingBulk ? <RefreshCw size={14} className="animate-spin" /> : <Download size={14} />,
            disabled: isEmailingBulk || isDownloadingBulk,
            onClick: handleBulkDownload
          }
        ]}
        columns={columns}
        data={quotes}
        loading={isLoading}
        isRefreshing={isFetching}

        // Search
        searchable
        searchValue={filterBarProps.searchTerm || ''}
        searchPlaceholder="Search Quotations..."
        onSearchChange={(val) => filterBarProps.onSearchChange(val)}

        // Filters
        filters={basicFilters}
        filterValues={filterValues}
        onFilterChange={(key, val) => filterBarProps.onFilterChange(key, val)}

        // Advanced Filters
        advancedFilters={advancedFilters}

        // Reset, Refresh, Export
        onReset={() => {
          filterBarProps.onClearAll();
          setSelectedQuotations([]);
        }}
        onRefresh={refetch}
        onExport={() => setIsExportModalOpen(true)}

        // Column Visibility
        visibleColumns={visibleColumns}
        onVisibleColumnsChange={(cols) => {
          setVisibleColumns(cols);
          localStorage.setItem('quotations_visible_columns', JSON.stringify(cols));
        }}

        // Sorting
        sort={{ key: sortBy, direction: sortOrder }}
        onSortChange={({ key }) => handleColumnSort(key)}

        // Row Actions
        rowActions={getRowActions}

        // Expandable Sub-rows
        expandedRowId={expandedRowId}
        onToggleExpand={toggleRow}
        renderExpandedRow={(q) => <QuotationOverview quote={q} />}

        // Pagination
        pagination={{
          page: paginationProps.page,
          pageSize: paginationProps.pageSize,
          totalPages,
          totalElements
        }}
        pageIndexBase={0}
        onPageChange={paginationProps.onPageChange}
        onPageSizeChange={paginationProps.onPageSizeChange}
        itemName="quotations"

        // Empty State
        emptyMessage="No quotations found"
        emptyDescription="Try adjusting your filters or create a new quotation."
      />
    </div>

    {isFormOpen && (
      <QuotationFormModal
        isOpen={isFormOpen}
        onClose={() => { setIsFormOpen(false); setEditQuoteId(null); }}
        quotationId={editQuoteId}
        companyId={companyId}
        onSuccess={(savedId) => {
          if (savedId) {
            setEditQuoteId(savedId);
          }
          refetch();
          dispatch(addAlert({ type: 'success', message: `Quotation saved successfully` }));
        }}
      />
    )}

    {isPIModalOpen && targetQuotation && (
      <PIConversionFormModal
        isOpen={isPIModalOpen}
        onClose={() => { setIsPIModalOpen(false); setTargetQuotation(null); }}
        companyId={companyId}
        sourceQuotation={targetQuotation}
        onSuccess={(piId, piNumber) => handlePISuccess(piId, piNumber)}
      />
    )}

    {isExportModalOpen && (
      <ExportModal
        isOpen={isExportModalOpen}
        onClose={() => setIsExportModalOpen(false)}
        reportName="sales-quotation"
        defaultFilters={Object.fromEntries((filterBarProps.filters || []).filter(f => f.value).map(f => [f.key, f.value]))}
        selectedIds={selectedQuotations}
        selectedCount={selectedQuotations.length}
      />
    )}

    {isSendEmailModalOpen && quotationToSendEmail && (
      <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 animate-in fade-in" style={{ zIndex: 9999 }}>
        <div className="bg-white dark:bg-[#1D212C] rounded-xl shadow-xl w-full max-w-md mx-4 animate-in zoom-in-95 border border-zinc-200 dark:border-[#2A2F3D]" onClick={e => e.stopPropagation()}>
          <div className="flex items-center justify-between p-4 border-b border-zinc-100 dark:border-[#2A2F3D]">
            <h3 className="text-base font-bold text-zinc-900 dark:text-[#E6E8EE] flex items-center gap-2"><Mail size={18} className="text-zinc-500 dark:text-[#6B7184]" /> Send Quotation Email</h3>
            <button onClick={() => { setIsSendEmailModalOpen(false); setQuotationToSendEmail(null); }} className="text-zinc-400 hover:text-zinc-600 dark:hover:text-[#E6E8EE] transition-colors">
              <X size={20} />
            </button>
          </div>
          <div className="p-5">
            <p className="text-sm text-zinc-600 dark:text-[#A0A6B5] mb-4">Are you sure you want to send this quotation again?</p>
            <div className="bg-zinc-50 dark:bg-[#161922] border border-zinc-100 dark:border-[#2A2F3D] rounded-lg p-3 space-y-2 mb-4">
              <div className="flex justify-between">
                <span className="text-[8.8px] font-semibold text-zinc-500 dark:text-[#6B7184] uppercase">Quotation</span>
                <span className="text-sm font-medium text-zinc-900 dark:text-[#E6E8EE]">{quotationToSendEmail.quotationNumber || '—'}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-[8.8px] font-semibold text-zinc-500 dark:text-[#6B7184] uppercase">Customer</span>
                <span className="text-sm font-medium text-zinc-900 dark:text-[#E6E8EE]">{quotationToSendEmail.customer?.customerName || quotationToSendEmail.customerName || '—'}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-[8.8px] font-semibold text-zinc-500 dark:text-[#6B7184] uppercase">Email</span>
                <span className="text-sm font-medium text-zinc-900 dark:text-[#E6E8EE]">{quotationToSendEmail.customer?.email || quotationToSendEmail.customerEmail || '—'}</span>
              </div>
            </div>
            <p className="text-xs text-zinc-500 dark:text-[#6B7184] text-center">The quotation PDF will be attached to the email.</p>
          </div>
          <div className="flex items-center justify-end gap-3 p-4 border-t border-zinc-100 dark:border-[#2A2F3D] bg-zinc-50/50 dark:bg-[#161922] rounded-b-xl">
            <button
              type="button"
              onClick={() => { setIsSendEmailModalOpen(false); setQuotationToSendEmail(null); }}
              className="btn-secondary px-4 h-9"
            >
              Cancel
            </button>
            <button
              type="button"
              onClick={handleSendEmail}
              disabled={isSendingEmail}
              className="btn-primary px-4 h-9 min-w-[80px]"
            >
              {isSendingEmail ? 'Sending...' : 'Send Email'}
            </button>
          </div>
        </div>
      </div>
    )}
  </div>
);
}
