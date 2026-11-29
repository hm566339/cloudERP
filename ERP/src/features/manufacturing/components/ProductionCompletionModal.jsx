import React, { useState, useEffect } from 'react';
import { X, CheckCircle, Package, MapPin, Layers, Hash } from 'lucide-react';
import { 
  useCompleteProductionOrderMutation, 
  useGetProductionOrderOutputsQuery 
} from '../../../api/inventory/manufacturing.api';
import { 
  useGetWarehousesQuery, 
  useGetWarehouseLocationsQuery 
} from '../../../api/inventory';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';

export default function ProductionCompletionModal({ isOpen, onClose, order, onSuccess }) {
  const dispatch = useAppDispatch();
  const companyId = order?.companyId || JSON.parse(localStorage.getItem("selected_company"))?.id;

  const { data: outputs = [], isLoading: isLoadingOutputs } = useGetProductionOrderOutputsQuery(order?.id, {
    skip: !isOpen || !order?.id
  });

  const { data: warehouses = [] } = useGetWarehousesQuery(companyId, { skip: !isOpen });

  const [selectedOutputId, setSelectedOutputId] = useState('');
  const [quantity, setQuantity] = useState('');
  const [warehouseId, setWarehouseId] = useState('');
  const [locationId, setLocationId] = useState('');
  const [batchNumber, setBatchNumber] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const { data: locations = [] } = useGetWarehouseLocationsQuery(warehouseId, {
    skip: !warehouseId
  });

  const [completeProductionOrder] = useCompleteProductionOrderMutation();

  useEffect(() => {
    if (order) {
      const remaining = Math.max(0, (order.plannedQuantity || 0) - (order.producedQuantity || 0));
      setQuantity(remaining > 0 ? String(remaining) : String(order.plannedQuantity || 1));
      setBatchNumber(order.productionOrderNo ? `BATCH-${order.productionOrderNo}` : '');
    }
  }, [order]);

  useEffect(() => {
    if (outputs.length > 0 && !selectedOutputId) {
      setSelectedOutputId(outputs[0].id);
    }
  }, [outputs, selectedOutputId]);

  useEffect(() => {
    if (warehouses.length > 0 && !warehouseId) {
      setWarehouseId(warehouses[0].id);
    }
  }, [warehouses, warehouseId]);

  useEffect(() => {
    if (locations.length > 0) {
      setLocationId(locations[0].id);
    } else {
      setLocationId('');
    }
  }, [locations]);

  if (!isOpen || !order) return null;

  const selectedOutput = outputs.find(o => o.id === selectedOutputId) || outputs[0];

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!quantity || Number(quantity) <= 0) {
      dispatch(addAlert({ type: 'error', message: 'Please enter a valid positive quantity' }));
      return;
    }
    if (!warehouseId) {
      dispatch(addAlert({ type: 'error', message: 'Please select a destination warehouse' }));
      return;
    }

    setIsSubmitting(true);
    try {
      const outputIdToUse = selectedOutputId || selectedOutput?.id || order.id;
      const uomIdToUse = selectedOutput?.uomId || order.uomId || '00000000-0000-0000-0000-000000000001';
      const locIdToUse = locationId || '00000000-0000-0000-0000-000000000001';

      const payload = {
        productionOrderId: order.id,
        productionOrderOutputId: outputIdToUse,
        quantity: Number(quantity),
        uomId: uomIdToUse,
        warehouseId,
        locationId: locIdToUse,
        idempotencyKey: (typeof crypto !== 'undefined' && crypto.randomUUID) ? crypto.randomUUID() : `cmp-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
      };

      if (batchNumber?.trim()) {
        payload.batchNumber = batchNumber.trim();
      }

      await completeProductionOrder(payload).unwrap();
      dispatch(addAlert({ type: 'success', message: 'Production completion recorded successfully! Goods received into inventory.' }));
      if (onSuccess) onSuccess();
      onClose();
    } catch (err) {
      const errMsg = err?.data?.message || err?.error || 'Failed to complete production order';
      dispatch(addAlert({ type: 'error', message: errMsg }));
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
      <div className="w-full max-w-lg rounded-2xl border border-zinc-200 dark:border-zinc-800 bg-white dark:bg-zinc-900 shadow-2xl overflow-hidden animate-in fade-in zoom-in-95 duration-150">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-zinc-100 dark:border-zinc-800 px-6 py-4">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-emerald-50 dark:bg-emerald-950/40 text-emerald-600 dark:text-emerald-400 flex items-center justify-center">
              <CheckCircle size={18} />
            </div>
            <div>
              <h2 className="text-base font-bold text-zinc-900 dark:text-white">
                Record Production Completion
              </h2>
              <p className="text-xs text-zinc-500 dark:text-zinc-400">
                Order: <span className="font-mono font-semibold">{order.productionOrderNo || order.id}</span>
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded-lg text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200 hover:bg-zinc-100 dark:hover:bg-zinc-800 transition-colors"
          >
            <X size={18} />
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          {/* Order Summary Pill */}
          <div className="p-3 rounded-xl bg-zinc-50 dark:bg-zinc-800/50 border border-zinc-200/60 dark:border-zinc-700/60 grid grid-cols-3 gap-2 text-center text-xs">
            <div>
              <span className="text-[10px] uppercase font-semibold text-zinc-400">Planned Qty</span>
              <p className="font-bold text-zinc-800 dark:text-zinc-200">{order.plannedQuantity || 0}</p>
            </div>
            <div>
              <span className="text-[10px] uppercase font-semibold text-zinc-400">Produced Qty</span>
              <p className="font-bold text-zinc-800 dark:text-zinc-200">{order.producedQuantity || 0}</p>
            </div>
            <div>
              <span className="text-[10px] uppercase font-semibold text-zinc-400">Remaining</span>
              <p className="font-bold text-emerald-600 dark:text-emerald-400">
                {Math.max(0, (order.plannedQuantity || 0) - (order.producedQuantity || 0))}
              </p>
            </div>
          </div>

          {/* Output Product Selection */}
          {outputs.length > 1 && (
            <div>
              <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5">
                Output Product
              </label>
              <select
                value={selectedOutputId}
                onChange={(e) => setSelectedOutputId(e.target.value)}
                className="w-full h-9 rounded-xl border border-zinc-300 dark:border-zinc-700 bg-white dark:bg-zinc-800 px-3 text-xs text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
              >
                {outputs.map((out) => (
                  <option key={out.id} value={out.id}>
                    {out.productName || out.productId || 'Primary Finished Product'} ({out.plannedQuantity || out.quantity} planned)
                  </option>
                ))}
              </select>
            </div>
          )}

          {/* Completion Quantity */}
          <div>
            <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5">
              Completed Quantity to Receive *
            </label>
            <div className="relative">
              <input
                type="number"
                step="any"
                min="0.000001"
                required
                value={quantity}
                onChange={(e) => setQuantity(e.target.value)}
                placeholder="0.00"
                className="w-full h-9 rounded-xl border border-zinc-300 dark:border-zinc-700 bg-white dark:bg-zinc-800 pl-3 pr-12 text-xs font-medium text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
              />
              <span className="absolute right-3 top-2.5 text-[11px] font-semibold text-zinc-400">
                {selectedOutput?.uomName || 'Units'}
              </span>
            </div>
          </div>

          {/* Destination Warehouse & Location */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5 flex items-center gap-1">
                <Package size={13} className="text-zinc-400" />
                <span>Warehouse *</span>
              </label>
              <select
                required
                value={warehouseId}
                onChange={(e) => setWarehouseId(e.target.value)}
                className="w-full h-9 rounded-xl border border-zinc-300 dark:border-zinc-700 bg-white dark:bg-zinc-800 px-3 text-xs text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
              >
                <option value="">Select Warehouse</option>
                {warehouses.map((wh) => (
                  <option key={wh.id} value={wh.id}>
                    {wh.name || wh.warehouseName || wh.code}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5 flex items-center gap-1">
                <MapPin size={13} className="text-zinc-400" />
                <span>Location</span>
              </label>
              <select
                value={locationId}
                onChange={(e) => setLocationId(e.target.value)}
                className="w-full h-9 rounded-xl border border-zinc-300 dark:border-zinc-700 bg-white dark:bg-zinc-800 px-3 text-xs text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
              >
                <option value="">Default Location</option>
                {locations.map((loc) => (
                  <option key={loc.id} value={loc.id}>
                    {loc.name || loc.code || loc.locationName}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* Batch Number */}
          <div>
            <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5 flex items-center gap-1">
              <Hash size={13} className="text-zinc-400" />
              <span>Batch / Lot Reference</span>
            </label>
            <input
              type="text"
              value={batchNumber}
              onChange={(e) => setBatchNumber(e.target.value)}
              placeholder="e.g. BATCH-2026-001"
              className="w-full h-9 rounded-xl border border-zinc-300 dark:border-zinc-700 bg-white dark:bg-zinc-800 px-3 text-xs text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
            />
          </div>

          {/* Modal Actions */}
          <div className="pt-3 border-t border-zinc-100 dark:border-zinc-800 flex items-center justify-end gap-2.5">
            <button
              type="button"
              onClick={onClose}
              disabled={isSubmitting}
              className="px-4 py-2 rounded-xl border border-zinc-200 dark:border-zinc-700 text-xs font-semibold text-zinc-600 dark:text-zinc-300 hover:bg-zinc-50 dark:hover:bg-zinc-800 transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-semibold shadow-xs flex items-center gap-1.5 transition-colors disabled:opacity-50"
            >
              {isSubmitting ? (
                <>
                  <span className="w-3.5 h-3.5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                  <span>Recording...</span>
                </>
              ) : (
                <>
                  <CheckCircle size={14} />
                  <span>Confirm Completion</span>
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
