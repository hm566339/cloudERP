import React, { useState } from 'react';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import { useGetSalesOrderV2ByIdQuery, useGenerateInvoiceFromSalesOrderMutation } from '../../../api/sales-crm';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import { 
  ArrowLeft, FileText, CheckCircle, Mail, Download, Printer, Loader2, X
} from 'lucide-react';

// ─── Helpers ────────────────────────────────────────────────────────────────
const fmt = (n) => (n ?? 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const getFormattedAddress = (addr) => {
  if (!addr) return null;
  if (typeof addr === 'string') return addr;
  const parts = [
    addr.addressLine1,
    addr.addressLine2,
    addr.city,
    addr.state || addr.stateCode,
    addr.postalCode,
    addr.country
  ].filter(Boolean);
  return parts.length > 0 ? parts.join(', ') : null;
};

const fmtDate = (d) => {
  if (!d) return '—';
  const dt = new Date(d);
  return isNaN(dt) ? d : dt.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
};

export default function InvoicePreviewPage() {
  const { salesOrderId } = useParams();
  const id = salesOrderId;
  const navigate = useNavigate();
  const location = useLocation();
  const dispatch = useAppDispatch();
  const companyId =
    (() => { try { return JSON.parse(localStorage.getItem('selected_company'))?.id; } catch { return null; } })() ||
    (() => { try { return JSON.parse(localStorage.getItem('auth_user'))?.companyCode; } catch { return null; } })();

  const getInvoiceUrl = (invId) => {
    if (location.pathname.includes('/accounts/')) {
      return invId ? `/accounts/sales/invoices/${invId}` : `/accounts/sales/invoices`;
    }
    return invId ? `/company/${companyId}/sales-crm/invoices/${invId}` : `/company/${companyId}/sales-crm/invoices`;
  };

  const getSalesOrdersUrl = () => {
    if (location.pathname.includes('/accounts/')) {
      return `/accounts/transactions/sales-orders`;
    }
    return `/company/${companyId}/sales-crm/sales-orders`;
  };

  const handleClose = () => {
    if (window.history.state && window.history.state.idx > 0) {
      navigate(-1);
    } else {
      navigate(getSalesOrdersUrl());
    }
  };

  const { data: apiResponse, isLoading, isError, error, refetch } = useGetSalesOrderV2ByIdQuery(
    { id, companyId },
    { skip: !id }
  );
  
  const [generateInvoice, { isLoading: isGenerating }] = useGenerateInvoiceFromSalesOrderMutation();

  const handleConfirmInvoice = async () => {
    try {
      const res = await generateInvoice({ salesOrderId: id, companyId }).unwrap();
      const invoiceId = res?.data?.id || res?.id;
      if (invoiceId) {
        dispatch(addAlert({ type: 'success', message: 'Invoice generated successfully!' }));
        navigate(getInvoiceUrl(invoiceId));
      }
    } catch (err) {
      if (err?.status === 409) {
        dispatch(addAlert({ type: 'info', message: 'Invoice already exists for this Sales Order.' }));
        if (err?.data?.data?.id) {
          navigate(getInvoiceUrl(err.data.data.id));
        } else {
          dispatch(addAlert({ type: 'info', message: 'Cannot find existing Invoice ID.' }));
        }
      } else {
        dispatch(addAlert({ type: 'error', message: err?.data?.message || err?.message || 'Failed to generate invoice.' }));
      }
    }
  };

  if (isLoading) {
    return (
      <div className="flex flex-col items-center justify-center h-full bg-zinc-50 dark:bg-[#0F1117] min-h-screen">
        <Loader2 className="animate-spin text-[var(--color-primary)] dark:text-[#4C8DFF] mb-4" size={48} />
        <h2 className="text-lg font-semibold text-zinc-700 dark:text-[#A0A6B5]">Loading Order Details...</h2>
      </div>
    );
  }

  const order = apiResponse?.data?.id ? apiResponse.data : (apiResponse?.id ? apiResponse : null);

  if (isError || !order) {
    const msg = error?.data?.message || 'Failed to fetch Sales Order data.';
    return (
      <div className="flex flex-col items-center justify-center h-full bg-zinc-50 dark:bg-[#0F1117] min-h-screen">
        <h2 className="text-lg font-bold text-red-600 dark:text-red-400 mb-2">{msg}</h2>
        <button
          onClick={() => navigate(getSalesOrdersUrl())}
          className="px-4 py-2 bg-zinc-900 dark:bg-[#1D212C] text-white rounded-lg text-sm font-medium hover:bg-zinc-800 dark:hover:bg-[#222736] transition-colors flex items-center gap-2"
        >
          <ArrowLeft size={16} /> Back to Sales Orders
        </button>
      </div>
    );
  }

  const currency = order.currency || 'INR';
  const fmtCurr = (val) => new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(val || 0);

  return (
    <div className="h-full w-full flex-1 flex flex-col overflow-hidden text-xs bg-white dark:bg-[#0F1117] animate-slide-up relative text-zinc-800 dark:text-[#E6E8EE] min-h-0">
      <div className="flex flex-col flex-none">
        <div className="flex flex-wrap xl:flex-nowrap items-center gap-4 p-3 border-b border-zinc-100 dark:border-[#2A2F3D] bg-zinc-50/50 dark:bg-[#161922]">
          <div className="flex flex-col flex-none min-w-0">
            <div className="flex items-center gap-2">
              <button
                onClick={handleClose}
                className="text-zinc-400 dark:text-[#6B7184] hover:text-zinc-600 dark:hover:text-[#E6E8EE] transition-colors"
                title="Back"
                aria-label="Back"
              >
                <ArrowLeft size={16} />
              </button>
              <h2 className="text-base font-bold text-zinc-800 dark:text-[#E6E8EE] truncate">Create Invoice</h2>
            </div>
            <div className="text-[8px] text-zinc-500 dark:text-[#6B7184] font-medium truncate ml-6">Create a sales invoice from Sales Order: <span className="font-semibold text-zinc-700 dark:text-[#A0A6B5]">{order.soNumber || order.id}</span></div>
          </div>
          
          <div className="flex flex-wrap items-center gap-3 flex-1 xl:justify-end">
            <div className="flex items-center gap-1.5">
              <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] whitespace-nowrap">Invoice No.</label>
              <div className="input-field w-24 h-7 text-[10px] text-zinc-400 dark:text-[#6B7184] bg-zinc-50 dark:bg-[#1D212C] flex items-center cursor-not-allowed border border-zinc-200 dark:border-[#2A2F3D] rounded px-2 select-none">
                Auto-generated
              </div>
            </div>
            <div className="flex items-center gap-1.5">
              <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] whitespace-nowrap">Date *</label>
              <div className="input-field w-28 h-7 text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-center border border-zinc-200 dark:border-[#2A2F3D] rounded px-2">
                {fmtDate(new Date())}
              </div>
            </div>
            <div className="flex items-center gap-1.5">
              <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] whitespace-nowrap">Due Date *</label>
              <div className="input-field w-28 h-7 text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-center border border-zinc-200 dark:border-[#2A2F3D] rounded px-2">
                {fmtDate(order.dueDate || new Date())}
              </div>
            </div>
            <div className="flex items-center gap-1.5">
              <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] whitespace-nowrap">Currency *</label>
              <div className="input-field w-16 h-7 text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-center border border-zinc-200 dark:border-[#2A2F3D] rounded px-2">
                {currency}
              </div>
            </div>

            <button
              type="button"
              onClick={handleClose}
              className="p-1.5 flex-none text-zinc-400 dark:text-[#6B7184] hover:text-zinc-600 dark:hover:text-[#E6E8EE] rounded-full hover:bg-zinc-100 dark:hover:bg-[#222736] transition-colors ml-auto xl:ml-0"
              aria-label="Close"
              title="Close"
            >
              <X size={16} />
            </button>
          </div>
        </div>
      </div>

      {/* ── MAIN WORKSPACE: LEFT FORM | RIGHT ITEMS ── */}
      <div className="flex-1 flex flex-col lg:flex-row overflow-hidden min-h-0 divide-y lg:divide-y-0 lg:divide-x divide-zinc-200 dark:divide-[#2A2F3D] bg-white dark:bg-[#0F1117]">
        
        {/* ── LEFT COLUMN: ALL FORM INPUTS ── */}
        <div className="w-full lg:w-[256px] flex-none p-2 bg-zinc-50/40 dark:bg-[#161922]/50 overflow-y-auto overflow-x-hidden flex flex-col gap-2">
          
          {/* 1. CUSTOMER DETAILS */}
          <div className="flex-none border border-zinc-200 dark:border-[#2A2F3D] rounded-lg p-2.5 bg-white dark:bg-[#161922] shadow-2xs space-y-1.5">
            <div className="flex items-center justify-between pb-1 border-b border-zinc-100 dark:border-[#2A2F3D]">
              <h3 className="text-[8px] font-bold text-zinc-800 dark:text-[#E6E8EE] uppercase tracking-wider">Customer Details</h3>
            </div>
            <div className="space-y-2 pt-1">
              <div>
                <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] block mb-1">Customer *</label>
                <div className="input-field w-full min-h-[25.6px] text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-center border border-zinc-200 dark:border-[#2A2F3D] rounded px-2 font-medium">
                  {order.customer?.name || order.customerName || order.customerId}
                </div>
              </div>
              <div>
                <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] block mb-1">Delivery Address</label>
                <div className="input-field w-full min-h-[38.4px] text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-start border border-zinc-200 dark:border-[#2A2F3D] rounded px-2 py-1.5 whitespace-pre-wrap">
                  {getFormattedAddress(order.addresses?.delivery) || getFormattedAddress(order.addresses?.billing) || getFormattedAddress(order.customer?.deliveryAddress) || order.shippingAddress || order.deliveryAddressSnapshot || '—'}
                </div>
              </div>
              <div>
                <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] block mb-1">Place of Supply *</label>
                <div className="input-field w-full h-8 text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-center border border-zinc-200 dark:border-[#2A2F3D] rounded px-2">
                  {order.placeOfSupply || order.placeOfSupplyStateCode || order.addresses?.delivery?.state || order.addresses?.billing?.state || '—'}
                </div>
              </div>
            </div>
          </div>

          {/* 2. INVOICE TERMS */}
          <div className="flex-none border border-zinc-200 dark:border-[#2A2F3D] rounded-lg p-2.5 bg-white dark:bg-[#161922] shadow-2xs space-y-1.5">
            <div className="flex items-center justify-between pb-1 border-b border-zinc-100 dark:border-[#2A2F3D]">
              <h3 className="text-[8px] font-bold text-zinc-800 dark:text-[#E6E8EE] uppercase tracking-wider">Invoice Terms</h3>
            </div>
            <div className="grid grid-cols-1 gap-2 pt-1">
              <div>
                <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] block mb-1 truncate">Payment Terms</label>
                <div className="input-field w-full min-h-[25.6px] text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-center border border-zinc-200 dark:border-[#2A2F3D] rounded px-2">
                  {order.commercial?.paymentTerms || order.paymentTerms || '—'}
                </div>
              </div>
              <div>
                <label className="text-[8px] font-semibold text-zinc-700 dark:text-[#A0A6B5] block mb-1 truncate">Delivery Terms</label>
                <div className="input-field w-full min-h-[25.6px] text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-center border border-zinc-200 dark:border-[#2A2F3D] rounded px-2">
                  {order.commercial?.deliveryTerms || order.deliveryTerms || '—'}
                </div>
              </div>
            </div>
          </div>

          {/* 3. NOTES */}
          <div className="flex-none border border-zinc-200 dark:border-[#2A2F3D] rounded-lg p-2.5 bg-white dark:bg-[#161922] shadow-2xs space-y-1.5 mb-2">
            <div className="flex items-center justify-between pb-1 border-b border-zinc-100 dark:border-[#2A2F3D]">
              <h3 className="text-[8px] font-bold text-zinc-800 dark:text-[#E6E8EE] uppercase tracking-wider">Notes & Conditions</h3>
            </div>
            <div className="space-y-2 pt-1">
              <div>
                <label className="text-[10px] font-semibold text-zinc-600 dark:text-[#A0A6B5] block mb-0.5">Notes</label>
                <div className="input-field w-full min-h-[38.4px] text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-start border border-zinc-200 dark:border-[#2A2F3D] rounded px-2 py-1.5 whitespace-pre-wrap">
                  {order.commercial?.notes || order.notes || '—'}
                </div>
              </div>
              <div>
                <label className="text-[10px] font-semibold text-zinc-600 dark:text-[#A0A6B5] block mb-0.5">Terms & Conditions</label>
                <div className="input-field w-full min-h-[51.2px] text-[10px] text-zinc-700 dark:text-[#E6E8EE] bg-zinc-50 dark:bg-[#1D212C] flex items-start border border-zinc-200 dark:border-[#2A2F3D] rounded px-2 py-1.5 whitespace-pre-wrap">
                  {order.commercial?.termsAndConditions || order.commercial?.terms || order.termsAndConditions || '—'}
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* ── RIGHT COLUMN: ITEMS + INVOICE SUMMARY ── */}
        <div className="w-full flex-1 flex flex-col overflow-y-auto min-h-0 bg-white dark:bg-[#0F1117]">
          
          {/* 1. Items Section Header */}
          <div className="px-4 py-2.5 bg-zinc-50/80 dark:bg-[#161922] border-b border-zinc-200 dark:border-[#2A2F3D] flex justify-between items-center flex-none sticky top-0 z-20">
            <div className="flex items-center gap-2">
              <h3 className="text-xs font-bold text-zinc-800 dark:text-[#E6E8EE] uppercase tracking-wider">Items</h3>
              <span className="text-[10px] font-medium text-zinc-500 dark:text-[#A0A6B5] bg-white dark:bg-[#1D212C] px-2 py-0.5 rounded-full border border-zinc-200 dark:border-[#2A2F3D]">
                {order.items?.length || 0} {(order.items?.length === 1) ? 'item' : 'items'}
              </span>
            </div>
          </div>

          {/* 2. Items Table with Horizontal Scroll Container */}
          <div className="overflow-x-auto min-w-0 max-w-full custom-scrollbar flex-1">
            <div className="min-w-[720px]">
              {/* Items Table Header */}
              <div className="w-full text-left bg-zinc-100 dark:bg-[#1D212C] text-zinc-600 dark:text-[#A0A6B5] border-b border-zinc-200 dark:border-[#2A2F3D] sticky top-0 z-10 flex-none pr-1">
                <div className="grid grid-cols-[18%_10%_12%_7%_10%_7%_7%_12%_12%_5%] w-full min-w-0 text-xs font-semibold">
                  <div className="p-2 truncate">Product *</div>
                  <div className="p-2 truncate">HSN / SAC</div>
                  <div className="p-2 truncate">Description</div>
                  <div className="p-2 text-center truncate">Qty *</div>
                  <div className="p-2 text-right truncate">Price *</div>
                  <div className="p-2 text-center truncate">Unit</div>
                  <div className="p-2 text-right truncate">Disc %</div>
                  <div className="p-2 truncate">GST</div>
                  <div className="p-2 truncate text-right">Amount</div>
                  <div className="p-2 text-center flex items-center justify-center">Action</div>
                </div>
              </div>

              {/* Items Table Body */}
              <div className="flex flex-col divide-y divide-zinc-100 dark:divide-[#2A2F3D] pb-12">
                {(order.items || []).map((item, idx) => {
                  const productName = item.item?.name || item.productName || item.itemName || item.productCode || item.itemCode || '—';
                  const hsnSac = item.item?.hsnCode || item.hsnSac || item.hsnSacCode || '—';
                  const unitPrice = Number(item.pricing?.unitPrice ?? item.unitPrice ?? 0);
                  const discountPct = Number(item.pricing?.discountPercent ?? item.discountPercent ?? 0);
                  const taxable = Number(item.pricing?.taxableAmount ?? (unitPrice * Number(item.quantity || 0)) ?? 0);
                  const taxAmt = Number(item.taxes?.taxAmount ?? item.taxAmount ?? 0);
                  const igstAmt = Number(item.taxes?.igstAmount ?? item.igstAmount ?? 0);
                  const cgstAmt = Number(item.taxes?.cgstAmount ?? item.cgstAmount ?? 0);
                  const sgstAmt = Number(item.taxes?.sgstAmount ?? item.sgstAmount ?? 0);
                  const igstRate = Number(item.igstPercent ?? item.igstRate ?? (taxable > 0 && igstAmt > 0 ? Math.round((igstAmt / taxable) * 100) : 0));
                  const cgstRate = Number(item.cgstPercent ?? item.cgstRate ?? (taxable > 0 && cgstAmt > 0 ? Math.round((cgstAmt / taxable) * 100) : 0));
                  const sgstRate = Number(item.sgstPercent ?? item.sgstRate ?? (taxable > 0 && sgstAmt > 0 ? Math.round((sgstAmt / taxable) * 100) : 0));
                  const totalTaxRate = Number(item.gstRate ?? (igstRate > 0 ? igstRate : (cgstRate + sgstRate > 0 ? (cgstRate + sgstRate) : (taxable > 0 && taxAmt > 0 ? Math.round((taxAmt / taxable) * 100) : 0))));
                  const isInterState = igstAmt > 0 || igstRate > 0;
                  const totalAmount = Number(item.totalAmount ?? (taxable + taxAmt) ?? 0);
                  
                  return (
                    <div key={item.id || idx} className="grid grid-cols-[18%_10%_12%_7%_10%_7%_7%_12%_12%_5%] w-full bg-white dark:bg-[#161922] hover:bg-zinc-50/50 dark:hover:bg-[#222736] min-w-0 border-b border-zinc-100 dark:border-[#2A2F3D] last:border-0 box-border text-xs">
                      <div className="p-2 min-w-0 flex items-center">
                        <div className="text-zinc-700 dark:text-[#E6E8EE] font-medium truncate" title={productName}>{productName}</div>
                      </div>
                      <div className="p-2 min-w-0 flex items-center">
                        <div className="text-zinc-600 dark:text-[#A0A6B5] truncate">{hsnSac}</div>
                      </div>
                      <div className="p-2 min-w-0 flex items-center">
                        <div className="text-zinc-600 dark:text-[#A0A6B5] truncate">{item.description || item.item?.description || '—'}</div>
                      </div>
                      <div className="p-2 min-w-0 flex items-center justify-center">
                        <div className="text-zinc-800 dark:text-[#E6E8EE] font-bold tabular-nums">{item.quantity}</div>
                      </div>
                      <div className="p-2 min-w-0 flex items-center justify-end">
                        <div className="text-zinc-800 dark:text-[#E6E8EE] tabular-nums">{fmtCurr(unitPrice)}</div>
                      </div>
                      <div className="p-2 min-w-0 flex items-center justify-center">
                        <div className="text-zinc-600 dark:text-[#A0A6B5]">{item.unit || 'Pieces'}</div>
                      </div>
                      <div className="p-2 min-w-0 flex items-center justify-end">
                        <div className="text-zinc-600 dark:text-[#A0A6B5] tabular-nums">{discountPct}%</div>
                      </div>
                      
                      <div className="p-2 min-w-0 flex flex-col justify-center leading-tight">
                        {totalTaxRate > 0 || taxAmt > 0 ? (
                          <div className="flex flex-col gap-1 w-full">
                            <div className="text-zinc-800 dark:text-[#E6E8EE] font-semibold mb-0.5 border-b border-zinc-100 dark:border-[#2A2F3D] pb-0.5">
                              {totalTaxRate > 0 ? `GST ${totalTaxRate}%` : `Tax`}
                            </div>
                            {isInterState ? (
                              <div className="flex justify-between items-center w-full">
                                <span className="text-zinc-500 dark:text-[#6B7184]">{igstRate > 0 ? `IGST ${igstRate}%` : 'IGST'}</span>
                                <span className="text-zinc-700 dark:text-[#E6E8EE] font-medium tabular-nums">{fmtCurr(igstAmt || taxAmt)}</span>
                              </div>
                            ) : (
                              <>
                                {cgstAmt > 0 && (
                                  <div className="flex justify-between items-center w-full">
                                    <span className="text-zinc-500 dark:text-[#6B7184]">{cgstRate > 0 ? `CGST ${cgstRate}%` : 'CGST'}</span>
                                    <span className="text-zinc-700 dark:text-[#E6E8EE] font-medium tabular-nums">{fmtCurr(cgstAmt)}</span>
                                  </div>
                                )}
                                {sgstAmt > 0 && (
                                  <div className="flex justify-between items-center w-full">
                                    <span className="text-zinc-500 dark:text-[#6B7184]">{sgstRate > 0 ? `SGST ${sgstRate}%` : 'SGST'}</span>
                                    <span className="text-zinc-700 dark:text-[#E6E8EE] font-medium tabular-nums">{fmtCurr(sgstAmt)}</span>
                                  </div>
                                )}
                                {cgstAmt === 0 && sgstAmt === 0 && (
                                  <div className="flex justify-between items-center w-full">
                                    <span className="text-zinc-500 dark:text-[#6B7184]">Tax</span>
                                    <span className="text-zinc-700 dark:text-[#E6E8EE] font-medium tabular-nums">{fmtCurr(taxAmt)}</span>
                                  </div>
                                )}
                              </>
                            )}
                          </div>
                        ) : (
                          <div className="text-zinc-400 dark:text-[#6B7184] text-center">-</div>
                        )}
                      </div>
                      
                      <div className="p-2 min-w-0 flex items-center justify-end">
                        <div className="font-bold text-zinc-800 dark:text-[#E6E8EE] tabular-nums">{fmtCurr(totalAmount)}</div>
                      </div>
                      
                      <div className="p-2 min-w-0 flex items-center justify-center">
                        <div className="text-zinc-300 dark:text-[#6B7184]">
                          <CheckCircle size={14} className="opacity-50" />
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
          
          {/* 4. Right-Side Bottom: INVOICE SUMMARY */}
          <div className="p-4 border-t border-zinc-200 dark:border-[#2A2F3D] bg-zinc-50/40 dark:bg-[#161922]/50 mt-auto flex-none">
            <div className="bg-white dark:bg-[#161922] p-3.5 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] flex flex-col justify-between shadow-2xs space-y-2.5">
              <div className="flex items-center justify-between pb-2 border-b border-zinc-100 dark:border-[#2A2F3D]">
                <h3 className="text-xs font-bold text-zinc-800 dark:text-[#E6E8EE] uppercase tracking-wider">Invoice Summary</h3>
              </div>
              
              <div className="space-y-2">
                <div className="flex justify-between items-center text-[11px]">
                  <span className="text-zinc-600 dark:text-[#A0A6B5] font-medium">Sub Total</span>
                  <span className="font-semibold text-zinc-800 dark:text-[#E6E8EE]">{fmtCurr(order.amounts?.subtotal ?? order.subtotal ?? order.subTotal)}</span>
                </div>
                
                <div className="flex justify-between items-center text-[11px]">
                  <span className="text-zinc-600 dark:text-[#A0A6B5] font-medium">Freight Charges</span>
                  <div className="flex items-center gap-1.5">
                    <span className="text-xs text-zinc-500 dark:text-[#6B7184] font-medium">₹</span>
                    <div className="input-field w-24 h-8 text-right font-semibold text-zinc-800 dark:text-[#E6E8EE] text-[11px] bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] flex items-center justify-end px-2">
                      {order.amounts?.freight != null ? fmt(order.amounts.freight) : (order.freightCharges || '0.00')}
                    </div>
                  </div>
                </div>

                <div className="flex justify-between items-center text-[11px]">
                  <span className="text-zinc-600 dark:text-[#A0A6B5] font-medium">Other Charges</span>
                  <div className="flex items-center gap-1.5">
                    <span className="text-xs text-zinc-500 dark:text-[#6B7184] font-medium">₹</span>
                    <div className="input-field w-24 h-8 text-right font-semibold text-zinc-800 dark:text-[#E6E8EE] text-[11px] bg-zinc-50 dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] flex items-center justify-end px-2">
                      {order.amounts?.otherCharges != null ? fmt(order.amounts.otherCharges) : (order.otherCharges || '0.00')}
                    </div>
                  </div>
                </div>

                <div className="flex justify-between items-center text-[11px]">
                  <span className="text-zinc-600 dark:text-[#A0A6B5] font-medium">Tax Amount</span>
                  <span className="text-zinc-800 dark:text-[#E6E8EE] font-semibold">{fmtCurr(order.amounts?.tax ?? order.taxAmount ?? order.totalTaxAmount)}</span>
                </div>

                {(order.amounts?.roundOff !== 0 && order.roundOff !== 0) && (
                  <div className="flex justify-between items-center text-[11px]">
                    <span className="text-zinc-600 dark:text-[#A0A6B5] font-medium">Round Off</span>
                    <span className="text-zinc-700 dark:text-[#E6E8EE] font-medium">{fmtCurr(order.amounts?.roundOff ?? order.roundOff)}</span>
                  </div>
                )}

                <div className="pt-2.5 border-t border-zinc-200 dark:border-[#2A2F3D] flex justify-between items-center">
                  <span className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">Grand Total</span>
                  <span className="text-base font-bold text-[var(--color-primary)] dark:text-[#4C8DFF]">{fmtCurr(order.amounts?.total ?? order.totalAmount ?? order.grandTotal)}</span>
                </div>
              </div>
            </div>
          </div>
          
        </div>
      </div>
      
      {/* ─ BOTTOM ACTION BAR ─ */}
      <div className="flex justify-between items-center p-3 border-t border-zinc-200 dark:border-[#2A2F3D] bg-zinc-100 dark:bg-[#161922] flex-none">
        <div className="flex items-center gap-6 px-2">
          <label className="flex items-center gap-2 cursor-not-allowed group opacity-50">
            <input type="checkbox" disabled className="w-4 h-4 rounded border-zinc-300 dark:border-[#2A2F3D] text-[var(--color-primary)] cursor-not-allowed" />
            <span className="text-xs font-medium text-zinc-600 dark:text-[#A0A6B5]">Download PDF</span>
          </label>
          <label className="flex items-center gap-2 cursor-not-allowed group opacity-50">
            <input type="checkbox" disabled className="w-4 h-4 rounded border-zinc-300 dark:border-[#2A2F3D] text-[var(--color-primary)] cursor-not-allowed" />
            <span className="text-xs font-medium text-zinc-600 dark:text-[#A0A6B5]">Send Email</span>
          </label>
          <button type="button" disabled className="flex items-center gap-1.5 text-xs font-semibold text-zinc-400 dark:text-[#6B7184] cursor-not-allowed opacity-50">
            <Printer size={14} /> Print Invoice
          </button>
        </div>
        
        <div className="flex items-center gap-2">
          <button 
            type="button" 
            onClick={handleClose} 
            className="px-4 py-2 text-xs font-semibold text-zinc-600 dark:text-[#A0A6B5] bg-white dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] rounded-md hover:bg-zinc-50 dark:hover:bg-[#222736] shadow-xs transition-colors disabled:opacity-50"
            disabled={isGenerating}
          >
            Cancel
          </button>
          <button
            type="button"
            onClick={handleConfirmInvoice}
            disabled={isGenerating}
            className="px-6 py-2 text-xs font-bold text-white bg-primary rounded-md hover:bg-primary/90 shadow-xs transition-colors disabled:opacity-50 disabled:cursor-not-allowed flex items-center gap-2"
          >
            {isGenerating ? (
              <><Loader2 size={14} className="animate-spin" /> Creating...</>
            ) : (
              <>Save Invoice</>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}
