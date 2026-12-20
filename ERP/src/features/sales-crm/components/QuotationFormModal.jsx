import React, { useState, useMemo, useEffect, useRef } from 'react';
import { Modal, FormField, Input, Select, Textarea, Button } from '../../../components/common';
import { Plus, Trash2, Calculator, AlertTriangle, FileCheck2 } from 'lucide-react';
import {
  useCreateCrmQuotationMutation,
  useGetCrmAccountsQuery,
  useGetCrmOpportunitiesQuery,
  useGetLeadByIdQuery,
  useGetLeadsQuery,
} from '../../../api/sales-crm/crm.api';

const GST_SLABS = [0, 5, 12, 18, 28];

const toArray = (res) => {
  if (Array.isArray(res)) return res;
  if (Array.isArray(res?.data)) return res.data;
  if (Array.isArray(res?.data?.content)) return res.data.content;
  return [];
};

const DEFAULT_ITEM = {
  description: '',
  hsnCode: '',
  quantity: 1,
  unitPrice: 0,
  discountPercent: 0,
  gstRate: 18,
};

export default function QuotationFormModal({
  isOpen,
  onClose,
  companyId,
  accounts = [],
  opportunities = [],
  defaultAccountId = '',
  defaultOpportunityId = '',
  defaultOpportunity = null,
  defaultTitle = '',
  defaultLeadId = '',
  onSuccess,
}) {
  const [formData, setFormData] = useState({
    accountId: '',
    opportunityId: '',
    title: '',
    validUntilDays: 30,
    isInterState: false,
    termsAndConditions: '1. Prices are valid for 30 days.\n2. Delivery within 14 business days from PO.\n3. Standard warranty applies.',
    notes: '',
  });

  const { data: fetchedAccountsRes } = useGetCrmAccountsQuery(
    { companyId, page: 0, size: 100 },
    { skip: !isOpen }
  );
  const { data: fetchedOppsRes } = useGetCrmOpportunitiesQuery(
    { companyId, page: 0, size: 100 },
    { skip: !isOpen }
  );

  const availableAccounts = useMemo(() => {
    const fromProps = toArray(accounts);
    if (fromProps.length > 0) return fromProps;
    return toArray(fetchedAccountsRes);
  }, [accounts, fetchedAccountsRes]);

  const availableOpportunities = useMemo(() => {
    const fromProps = toArray(opportunities);
    if (fromProps.length > 0) return fromProps;
    return toArray(fetchedOppsRes);
  }, [opportunities, fetchedOppsRes]);

  const [items, setItems] = useState([{ ...DEFAULT_ITEM }]);
  const [prefilledFromLead, setPrefilledFromLead] = useState(false);
  const itemsEditedRef = useRef(false);

  const [errorMsg, setErrorMsg] = useState(null);
  const [createQuotation, { isLoading }] = useCreateCrmQuotationMutation();

  useEffect(() => {
    if (!isOpen) return;
    itemsEditedRef.current = false;
    setPrefilledFromLead(false);
    setErrorMsg(null);
    const resolvedOppId = defaultOpportunityId || defaultOpportunity?.id || '';
    const resolvedAccId = defaultAccountId || defaultOpportunity?.accountId || '';
    const oppName = defaultOpportunity?.opportunityName || defaultOpportunity?.title || '';
    const resolvedTitle = defaultTitle || (oppName ? `Quotation - ${oppName}` : '');
    setFormData({
      accountId: resolvedAccId,
      opportunityId: resolvedOppId,
      title: resolvedTitle,
      validUntilDays: 30,
      isInterState: false,
      termsAndConditions: '1. Prices are valid for 30 days.\n2. Delivery within 14 business days from PO.\n3. Standard warranty applies.',
      notes: '',
    });
    setItems([{ ...DEFAULT_ITEM }]);
  }, [isOpen, defaultAccountId, defaultOpportunityId, defaultOpportunity?.id, defaultOpportunity?.accountId, defaultOpportunity?.opportunityName, defaultOpportunity?.title, defaultTitle]);

  const activeOpportunity = useMemo(() => {
    if (defaultOpportunity && (!formData.opportunityId || formData.opportunityId === defaultOpportunity.id)) {
      return defaultOpportunity;
    }
    if (!formData.opportunityId) return null;
    return availableOpportunities.find((o) => o.id === formData.opportunityId) || null;
  }, [defaultOpportunity, formData.opportunityId, availableOpportunities]);

  const directLeadId = defaultLeadId || activeOpportunity?.originLeadId || '';

  const { data: leadsLookupRes } = useGetLeadsQuery(
    { companyId, page: 0, size: 100 },
    { skip: !isOpen || Boolean(directLeadId) || (!formData.opportunityId && !formData.accountId) }
  );

  const fallbackLeadId = useMemo(() => {
    if (directLeadId) return directLeadId;
    const leads = toArray(leadsLookupRes);
    const match = leads.find(
      (l) =>
        (formData.opportunityId && l.convertedOpportunityId === formData.opportunityId) ||
        (formData.accountId && l.convertedAccountId === formData.accountId)
    );
    return match?.id || '';
  }, [directLeadId, leadsLookupRes, formData.opportunityId, formData.accountId]);

  const { data: leadDetailRes } = useGetLeadByIdQuery(
    { id: fallbackLeadId, companyId },
    { skip: !isOpen || !fallbackLeadId }
  );

  useEffect(() => {
    if (!isOpen || itemsEditedRef.current) return;
    const leadData = leadDetailRes?.data || leadDetailRes;
    const inquired = Array.isArray(leadData?.inquiredProducts) ? leadData.inquiredProducts : [];
    if (inquired.length === 0) return;
    const mapped = inquired
      .filter((p) => p?.productName || p?.specifications)
      .map((p) => ({
        description: p.productName || p.specifications || '',
        hsnCode: '',
        quantity: Number(p.quantity) > 0 ? Number(p.quantity) : 1,
        unitPrice: 0,
        discountPercent: 0,
        gstRate: 18,
      }));
    if (mapped.length > 0) {
      setItems(mapped);
      setPrefilledFromLead(true);
    }
  }, [isOpen, leadDetailRes]);

  const handleItemChange = (index, field, value) => {
    itemsEditedRef.current = true;
    const updated = [...items];
    updated[index] = { ...updated[index], [field]: value };
    setItems(updated);
  };

  const addItem = () => {
    itemsEditedRef.current = true;
    setItems([
      ...items,
      { ...DEFAULT_ITEM },
    ]);
  };

  const removeItem = (index) => {
    if (items.length <= 1) return;
    itemsEditedRef.current = true;
    setItems(items.filter((_, i) => i !== index));
  };

  // Calculations
  const calculations = items.map((item) => {
    const qty = Number(item.quantity) || 0;
    const price = Number(item.unitPrice) || 0;
    const disc = Number(item.discountPercent) || 0;
    const rate = Number(item.gstRate) || 0;

    const baseAmount = qty * price;
    const discountAmount = (baseAmount * disc) / 100;
    const taxableAmount = Math.max(0, baseAmount - discountAmount);
    const taxAmount = (taxableAmount * rate) / 100;
    const totalAmount = taxableAmount + taxAmount;

    return {
      baseAmount,
      discountAmount,
      taxableAmount,
      taxAmount,
      totalAmount,
    };
  });

  const subtotal = calculations.reduce((acc, c) => acc + c.baseAmount, 0);
  const totalDiscount = calculations.reduce((acc, c) => acc + c.discountAmount, 0);
  const taxableTotal = calculations.reduce((acc, c) => acc + c.taxableAmount, 0);
  const totalTax = calculations.reduce((acc, c) => acc + c.taxAmount, 0);
  const grandTotal = taxableTotal + totalTax;
  const overallDiscountPercent = subtotal > 0 ? (totalDiscount / subtotal) * 100 : 0;
  const requiresSpecialApproval = overallDiscountPercent > 15;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!formData.accountId) {
      setErrorMsg('Please select an Account for this quotation.');
      return;
    }
    if (items.some((it) => !it.description.trim() || it.unitPrice <= 0)) {
      setErrorMsg('All line items must have a description and unit price greater than 0.');
      return;
    }

    try {
      setErrorMsg(null);
      const quotationDate = new Date().toISOString().split('T')[0];
      const validDays = Number(formData.validUntilDays) || 30;
      const validUntilDate = new Date(Date.now() + validDays * 86400000).toISOString().split('T')[0];
      const placeOfSupply = formData.isInterState ? '99' : '27';

      const payload = {
        accountId: formData.accountId,
        opportunityId: formData.opportunityId || null,
        title: formData.title?.trim() || 'Commercial Quotation',
        quotationDate,
        validUntil: validUntilDate,
        validityDays: validDays,
        placeOfSupplyStateCode: placeOfSupply,
        isInterState: Boolean(formData.isInterState),
        discountPct: Number(overallDiscountPercent.toFixed(2)),
        termsAndConditions: formData.termsAndConditions,
        customerNotes: formData.notes,
        notes: formData.notes,
        items: items.map((it, idx) => {
          const qty = Number(it.quantity) || 1;
          const price = Number(it.unitPrice) || 0;
          const disc = Number(it.discountPercent) || 0;
          const gst = Number(it.gstRate) || 0;
          return {
            lineNumber: idx + 1,
            productName: it.description?.trim() || `Item ${idx + 1}`,
            description: it.description?.trim() || '',
            hsnSacCode: it.hsnCode?.trim() || '998313',
            quantity: qty,
            unitPrice: price,
            discountPct: disc,
            discountPercent: disc,
            taxRatePercent: gst,
            cgstRate: formData.isInterState ? 0 : gst / 2,
            sgstRate: formData.isInterState ? 0 : gst / 2,
            igstRate: formData.isInterState ? gst : 0,
          };
        }),
      };

      await createQuotation({ companyId, data: payload }).unwrap();
      onSuccess?.();
      onClose();
    } catch (err) {
      setErrorMsg(err?.data?.message || err.message || 'Failed to create quotation');
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Create Commercial Quotation"
      maxWidth="max-w-5xl"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {errorMsg && (
          <div className="p-3 bg-rose-50 dark:bg-rose-950/20 border border-rose-200 dark:border-rose-800 rounded-lg text-xs text-rose-700 dark:text-rose-400">
            {errorMsg}
          </div>
        )}

        {prefilledFromLead && (
          <div className="p-2.5 bg-emerald-50 dark:bg-emerald-950/20 border border-emerald-200 dark:border-emerald-800/40 rounded-lg text-xs text-emerald-700 dark:text-emerald-300 flex items-center gap-2">
            <FileCheck2 size={14} className="shrink-0" />
            <span>Product line items were pre-filled from the converted lead&apos;s inquiry. Enter unit prices, HSN codes, and GST rates as needed.</span>
          </div>
        )}

        <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
          <FormField label="Account / Client" required>
            <Select
              required
              value={formData.accountId}
              onChange={(e) => setFormData({ ...formData, accountId: e.target.value })}
            >
              <option value="">Select Account...</option>
              {availableAccounts.map((acc) => (
                <option key={acc.id} value={acc.id}>
                  {acc.accountName || acc.name}
                </option>
              ))}
            </Select>
          </FormField>

          <FormField label="Linked Opportunity (Optional)">
            <Select
              value={formData.opportunityId}
              onChange={(e) => setFormData({ ...formData, opportunityId: e.target.value })}
            >
              <option value="">None / Direct Quotation</option>
              {availableOpportunities.map((opp) => (
                <option key={opp.id} value={opp.id}>
                  {opp.opportunityName || opp.title} ({opp.stageName || 'Active'})
                </option>
              ))}
            </Select>
          </FormField>

          <FormField label="Quotation Title / Subject">
            <Input
              type="text"
              placeholder="e.g. Q4 Cloud Infrastructure Supply"
              value={formData.title}
              onChange={(e) => setFormData({ ...formData, title: e.target.value })}
            />
          </FormField>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 px-3 py-2.5 bg-[var(--color-surface-2)]/50 border border-[var(--color-border)] rounded-lg">
          <div className="flex items-center gap-2">
            <input
              type="checkbox"
              id="isInterState"
              checked={formData.isInterState}
              onChange={(e) => setFormData({ ...formData, isInterState: e.target.checked })}
              className="rounded border-[var(--color-border)] text-[var(--color-primary)] cursor-pointer"
            />
            <label htmlFor="isInterState" className="text-xs text-[var(--color-text-secondary)] cursor-pointer">
              Inter-State Transaction (Apply IGST instead of CGST + SGST)
            </label>
          </div>
          <div className="flex items-center gap-2">
            <label htmlFor="validUntilDays" className="text-xs text-[var(--color-text-muted)]">Validity:</label>
            <input
              id="validUntilDays"
              type="number"
              min="1"
              max="180"
              value={formData.validUntilDays}
              onChange={(e) => setFormData({ ...formData, validUntilDays: e.target.value })}
              className="w-16 h-7 px-2 text-xs rounded border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] text-center tabular-nums"
            />
            <span className="text-xs text-[var(--color-text-muted)]">Days</span>
          </div>
        </div>

        {/* Line Items Table */}
        <div>
          <div className="flex items-center justify-between mb-2">
            <label className="text-xs font-semibold text-zinc-700 dark:text-[#E6E8EE] flex items-center gap-1.5">
              <Calculator size={14} /> Line Items & Taxes ({items.length})
            </label>
            <button
              type="button"
              onClick={addItem}
              className="text-xs text-primary font-medium hover:underline flex items-center gap-1"
            >
              <Plus size={13} /> Add Item
            </button>
          </div>

          <div className="border border-[var(--color-border)] rounded-lg overflow-hidden">
            <div className="erp-table-container">
            <table className="w-full min-w-[820px] text-left text-xs">
              <thead className="bg-[var(--color-surface-2)]/70 text-[var(--color-text-muted)] uppercase text-[11px] font-semibold border-b border-[var(--color-border)]">
                <tr>
                  <th className="px-2.5 py-2 w-10 text-center">#</th>
                  <th className="px-2.5 py-2 min-w-[220px]">Description *</th>
                  <th className="px-2.5 py-2 w-28">HSN / SAC</th>
                  <th className="px-2.5 py-2 w-20 text-center">Qty</th>
                  <th className="px-2.5 py-2 w-28 text-right">Price (₹)</th>
                  <th className="px-2.5 py-2 w-20 text-center">Disc %</th>
                  <th className="px-2.5 py-2 w-28 text-center">GST</th>
                  <th className="px-2.5 py-2 w-28 text-right">Total (₹)</th>
                  <th className="px-2 py-2 w-10 text-center"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--color-border)] bg-[var(--color-surface)]">
                {items.map((it, idx) => (
                  <tr key={idx} className="hover:bg-[var(--color-surface-2)]/40 transition-colors">
                    <td className="px-2.5 py-2 text-center text-[var(--color-text-muted)] font-mono text-[11px]">{idx + 1}</td>
                    <td className="px-2.5 py-2">
                      <input
                        type="text"
                        required
                        placeholder="Product / Service description"
                        value={it.description}
                        onChange={(e) => handleItemChange(idx, 'description', e.target.value)}
                        className="w-full h-8 px-2.5 text-xs rounded border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] focus:outline-none focus:ring-1 focus:ring-[var(--color-primary)]"
                      />
                    </td>
                    <td className="px-2.5 py-2">
                      <input
                        type="text"
                        placeholder="e.g. 998313"
                        value={it.hsnCode}
                        onChange={(e) => handleItemChange(idx, 'hsnCode', e.target.value)}
                        className="w-full h-8 px-2 text-xs rounded border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] font-mono focus:outline-none focus:ring-1 focus:ring-[var(--color-primary)]"
                      />
                    </td>
                    <td className="px-2.5 py-2 text-center">
                      <input
                        type="number"
                        min="1"
                        value={it.quantity}
                        onChange={(e) => handleItemChange(idx, 'quantity', e.target.value)}
                        className="w-full h-8 px-2 text-xs rounded border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] text-center tabular-nums focus:outline-none focus:ring-1 focus:ring-[var(--color-primary)]"
                      />
                    </td>
                    <td className="px-2.5 py-2 text-right">
                      <input
                        type="number"
                        step="0.01"
                        min="0"
                        value={it.unitPrice}
                        onChange={(e) => handleItemChange(idx, 'unitPrice', e.target.value)}
                        className="w-full h-8 px-2 text-xs rounded border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] text-right font-mono tabular-nums focus:outline-none focus:ring-1 focus:ring-[var(--color-primary)]"
                      />
                    </td>
                    <td className="px-2.5 py-2 text-center">
                      <input
                        type="number"
                        min="0"
                        max="100"
                        value={it.discountPercent}
                        onChange={(e) => handleItemChange(idx, 'discountPercent', e.target.value)}
                        className="w-full h-8 px-2 text-xs rounded border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] text-center tabular-nums focus:outline-none focus:ring-1 focus:ring-[var(--color-primary)]"
                      />
                    </td>
                    <td className="px-2.5 py-2 text-center">
                      <select
                        value={it.gstRate}
                        onChange={(e) => handleItemChange(idx, 'gstRate', Number(e.target.value))}
                        className="w-full h-8 px-2 text-xs rounded border border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-primary)] focus:outline-none focus:ring-1 focus:ring-[var(--color-primary)]"
                      >
                        {GST_SLABS.map((slab) => (
                          <option key={slab} value={slab}>
                            {slab}% {formData.isInterState ? 'IGST' : 'GST'}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td className="px-2.5 py-2 text-right font-mono font-semibold text-[var(--color-text-primary)] whitespace-nowrap tabular-nums">
                      ₹{calculations[idx].totalAmount.toLocaleString('en-IN', { minimumFractionDigits: 2 })}
                    </td>
                    <td className="px-2 py-2 text-center">
                      <button
                        type="button"
                        onClick={() => removeItem(idx)}
                        disabled={items.length <= 1}
                        aria-label={`Remove line item ${idx + 1}`}
                        className="p-1 rounded text-[var(--color-text-muted)] hover:text-rose-500 disabled:opacity-30 transition-colors"
                      >
                        <Trash2 size={14} />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            </div>
          </div>
        </div>

        {/* Calculation Summary Card */}
        <div className="flex flex-col md:flex-row items-stretch justify-between gap-4 p-3.5 bg-[var(--color-surface-2)]/50 border border-[var(--color-border)] rounded-lg">
          <div className="w-full md:flex-1 space-y-2">
            {requiresSpecialApproval && (
              <div className="p-2 bg-amber-50 dark:bg-amber-950/20 border border-amber-200 dark:border-amber-800 rounded-md text-[11px] text-amber-700 dark:text-amber-400 flex items-center gap-2">
                <AlertTriangle size={15} className="shrink-0" />
                <span>
                  High Discount Alert: Overall discount is {overallDiscountPercent.toFixed(1)}% (&gt; 15%). This quotation will require Finance Manager workflow approval before sending.
                </span>
              </div>
            )}
            <FormField label="Terms & Conditions">
              <Textarea
                rows={3}
                placeholder="Enter quotation terms & conditions..."
                value={formData.termsAndConditions}
                onChange={(e) => setFormData({ ...formData, termsAndConditions: e.target.value })}
              />
            </FormField>
          </div>

          <div className="w-full md:w-72 shrink-0 md:border-l md:border-[var(--color-border)] md:pl-4 flex flex-col justify-center space-y-1.5 text-xs">
            <div className="flex justify-between text-[var(--color-text-muted)]">
              <span>Subtotal:</span>
              <span className="font-mono tabular-nums">₹{subtotal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
            </div>
            {totalDiscount > 0 && (
              <div className="flex justify-between text-emerald-600 dark:text-emerald-400">
                <span>Total Discount:</span>
                <span className="font-mono tabular-nums">-₹{totalDiscount.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
              </div>
            )}
            <div className="flex justify-between text-[var(--color-text-muted)]">
              <span>Taxable Value:</span>
              <span className="font-mono tabular-nums">₹{taxableTotal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
            </div>
            <div className="flex justify-between text-[var(--color-text-muted)]">
              <span>{formData.isInterState ? 'IGST Total:' : 'CGST + SGST Total:'}</span>
              <span className="font-mono tabular-nums">₹{totalTax.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
            </div>
            <div className="flex justify-between font-bold text-sm text-[var(--color-text-primary)] pt-2 border-t border-[var(--color-border)]">
              <span>Grand Total:</span>
              <span className="font-mono text-[var(--color-primary)] tabular-nums">₹{grandTotal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
            </div>
          </div>
        </div>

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
            icon={FileCheck2}
          >
            Create Quotation
          </Button>
        </div>
      </form>
    </Modal>
  );
}

