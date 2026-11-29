import React, { useState } from 'react';
import { 
  X, 
  Layers, 
  CheckCircle, 
  AlertTriangle, 
  Bookmark, 
  ArrowRight, 
  Package, 
  MapPin, 
  Hash, 
  RefreshCw 
} from 'lucide-react';
import { 
  useGetMaterialAvailabilityQuery, 
  useReserveMaterialsMutation, 
  useConsumeMaterialMutation,
  useGetProductionOrderMaterialsQuery
} from '../../../api/inventory/manufacturing.api';
import { 
  useGetWarehousesQuery, 
  useGetWarehouseLocationsQuery 
} from '../../../api/inventory';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';

export default function MaterialManagementModal({ isOpen, onClose, order, onMaterialConsumed }) {
  const dispatch = useAppDispatch();
  const companyId = order?.companyId || JSON.parse(localStorage.getItem("selected_company"))?.id;

  const { 
    data: availability = [], 
    isLoading: isLoadingAvailability, 
    refetch: refetchAvailability 
  } = useGetMaterialAvailabilityQuery(order?.id, { skip: !isOpen || !order?.id });

  const { 
    data: orderMaterials = [], 
    isLoading: isLoadingMaterials,
    refetch: refetchMaterials 
  } = useGetProductionOrderMaterialsQuery(order?.id, { skip: !isOpen || !order?.id });

  const { data: warehouses = [] } = useGetWarehousesQuery(companyId, { skip: !isOpen });

  const [reserveMaterials, { isLoading: isReserving }] = useReserveMaterialsMutation();
  const [consumeMaterial, { isLoading: isConsuming }] = useConsumeMaterialMutation();

  const [activeTab, setActiveTab] = useState('availability'); // 'availability' | 'consume'
  const [selectedMaterialId, setSelectedMaterialId] = useState('');
  const [consumedQuantity, setConsumedQuantity] = useState('');
  const [warehouseId, setWarehouseId] = useState('');
  const [locationId, setLocationId] = useState('');
  const [batchId, setBatchId] = useState('');

  const { data: locations = [] } = useGetWarehouseLocationsQuery(warehouseId, {
    skip: !warehouseId
  });

  if (!isOpen || !order) return null;

  const handleReserve = async () => {
    try {
      await reserveMaterials(order.id).unwrap();
      dispatch(addAlert({ type: 'success', message: 'Material reservations successfully allocated from inventory!' }));
      refetchAvailability();
      refetchMaterials();
    } catch (err) {
      const errMsg = err?.data?.message || err?.error || 'Failed to allocate material reservations';
      dispatch(addAlert({ type: 'error', message: errMsg }));
    }
  };

  const handleConsume = async (e) => {
    e.preventDefault();
    if (!selectedMaterialId) {
      dispatch(addAlert({ type: 'error', message: 'Please select a material component to consume' }));
      return;
    }
    if (!consumedQuantity || Number(consumedQuantity) <= 0) {
      dispatch(addAlert({ type: 'error', message: 'Please specify a valid consumed quantity' }));
      return;
    }
    if (!warehouseId) {
      dispatch(addAlert({ type: 'error', message: 'Please select a source warehouse' }));
      return;
    }

    try {
      const mat = orderMaterials.find(m => m.id === selectedMaterialId) || orderMaterials[0];
      const payload = {
        productionOrderId: order.id,
        productionOrderMaterialId: selectedMaterialId,
        productId: mat?.productId || '00000000-0000-0000-0000-000000000001',
        quantity: Number(consumedQuantity),
        uomId: mat?.uomId || '00000000-0000-0000-0000-000000000001',
        warehouseId,
        locationId: locationId || '00000000-0000-0000-0000-000000000001',
        reservationId: mat?.reservationId || '00000000-0000-0000-0000-000000000001',
        idempotencyKey: (typeof crypto !== 'undefined' && crypto.randomUUID) ? crypto.randomUUID() : `mat-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
      };

      await consumeMaterial(payload).unwrap();
      dispatch(addAlert({ type: 'success', message: 'Material consumption logged and deducted from stock!' }));
      setConsumedQuantity('');
      refetchAvailability();
      refetchMaterials();
      if (onMaterialConsumed) onMaterialConsumed();
    } catch (err) {
      const errMsg = err?.data?.message || err?.error || 'Failed to record material consumption';
      dispatch(addAlert({ type: 'error', message: errMsg }));
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
      <div className="w-full max-w-2xl rounded-2xl border border-zinc-200 dark:border-zinc-800 bg-white dark:bg-zinc-900 shadow-2xl overflow-hidden animate-in fade-in zoom-in-95 duration-150 flex flex-col max-h-[90vh]">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-zinc-100 dark:border-zinc-800 px-6 py-4 shrink-0">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-blue-50 dark:bg-blue-950/40 text-blue-600 dark:text-blue-400 flex items-center justify-center">
              <Layers size={18} />
            </div>
            <div>
              <h2 className="text-base font-bold text-zinc-900 dark:text-white">
                Production Material Management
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

        {/* Tab Navigation */}
        <div className="flex items-center border-b border-zinc-100 dark:border-zinc-800 px-6 bg-zinc-50/50 dark:bg-zinc-900/40 shrink-0">
          <button
            type="button"
            onClick={() => setActiveTab('availability')}
            className={`py-3 px-3 text-xs font-semibold border-b-2 transition-colors ${
              activeTab === 'availability'
                ? 'border-primary text-primary dark:text-blue-400'
                : 'border-transparent text-zinc-500 hover:text-zinc-700 dark:hover:text-zinc-300'
            }`}
          >
            Material Availability & Reservations
          </button>
          <button
            type="button"
            onClick={() => {
              setActiveTab('consume');
              if (orderMaterials.length > 0 && !selectedMaterialId) {
                setSelectedMaterialId(orderMaterials[0].id);
              }
              if (warehouses.length > 0 && !warehouseId) {
                setWarehouseId(warehouses[0].id);
              }
            }}
            className={`py-3 px-3 text-xs font-semibold border-b-2 transition-colors ${
              activeTab === 'consume'
                ? 'border-primary text-primary dark:text-blue-400'
                : 'border-transparent text-zinc-500 hover:text-zinc-700 dark:hover:text-zinc-300'
            }`}
          >
            Issue / Consume Materials
          </button>
        </div>

        {/* Tab Content */}
        <div className="p-6 overflow-y-auto flex-1">
          {activeTab === 'availability' && (
            <div className="space-y-4">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-zinc-700 dark:text-zinc-300">
                  Component Availability Matrix
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => { refetchAvailability(); refetchMaterials(); }}
                    className="p-1.5 rounded-lg border border-zinc-200 dark:border-zinc-700 text-zinc-500 hover:text-zinc-700 dark:hover:text-zinc-200"
                    title="Refresh status"
                  >
                    <RefreshCw size={13} className={isLoadingAvailability ? 'animate-spin' : ''} />
                  </button>
                  <button
                    type="button"
                    onClick={handleReserve}
                    disabled={isReserving}
                    className="px-3 py-1.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold shadow-xs flex items-center gap-1.5 transition-colors disabled:opacity-50"
                  >
                    <Bookmark size={13} />
                    <span>{isReserving ? 'Reserving...' : 'Reserve All Required Stock'}</span>
                  </button>
                </div>
              </div>

              {isLoadingAvailability ? (
                <div className="py-12 text-center text-xs text-zinc-400">Loading availability records...</div>
              ) : availability.length === 0 && orderMaterials.length === 0 ? (
                <div className="py-10 text-center text-xs text-zinc-400 bg-zinc-50 dark:bg-zinc-800/40 rounded-xl border border-zinc-200/60 dark:border-zinc-800">
                  No materials mapped for this production order.
                </div>
              ) : (
                <div className="overflow-x-auto rounded-xl border border-zinc-200 dark:border-zinc-800">
                  <table className="w-full text-left text-xs min-w-[500px]">
                    <thead className="bg-zinc-50 dark:bg-zinc-800/60 border-b border-zinc-200 dark:border-zinc-700 text-[10px] font-bold uppercase tracking-wider text-zinc-500 dark:text-zinc-400">
                      <tr>
                        <th className="py-2.5 px-4">Component Material</th>
                        <th className="py-2.5 px-3 text-right">Required</th>
                        <th className="py-2.5 px-3 text-right">Reserved</th>
                        <th className="py-2.5 px-3 text-right">Available</th>
                        <th className="py-2.5 px-4 text-center">Status</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-zinc-100 dark:divide-zinc-800 font-medium">
                      {(availability.length > 0 ? availability : orderMaterials).map((item, idx) => {
                        const name = item.materialName || item.productName || item.productId || `Material #${idx + 1}`;
                        const required = item.requiredQuantity || item.plannedQuantity || item.quantity || 0;
                        const reserved = item.reservedQuantity || 0;
                        const available = item.availableQuantity || 0;
                        const isSufficient = (available + reserved) >= required;

                        return (
                          <tr key={item.id || idx} className="hover:bg-zinc-50/50 dark:hover:bg-zinc-800/40">
                            <td className="py-3 px-4 font-semibold text-zinc-900 dark:text-white">
                              {name}
                            </td>
                            <td className="py-3 px-3 text-right font-mono">{required}</td>
                            <td className="py-3 px-3 text-right font-mono text-blue-600 dark:text-blue-400">{reserved}</td>
                            <td className="py-3 px-3 text-right font-mono text-emerald-600 dark:text-emerald-400">{available}</td>
                            <td className="py-3 px-4 text-center">
                              {isSufficient ? (
                                <span className="inline-flex items-center gap-1 text-[10px] font-bold text-emerald-700 dark:text-emerald-400 bg-emerald-50 dark:bg-emerald-950/40 px-2 py-0.5 rounded-full border border-emerald-200/60">
                                  <CheckCircle size={10} /> Available
                                </span>
                              ) : (
                                <span className="inline-flex items-center gap-1 text-[10px] font-bold text-amber-700 dark:text-amber-400 bg-amber-50 dark:bg-amber-950/40 px-2 py-0.5 rounded-full border border-amber-200/60">
                                  <AlertTriangle size={10} /> Shortage
                                </span>
                              )}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}

          {activeTab === 'consume' && (
            <form onSubmit={handleConsume} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5">
                  Component Material *
                </label>
                <select
                  required
                  value={selectedMaterialId}
                  onChange={(e) => setSelectedMaterialId(e.target.value)}
                  className="w-full h-9 rounded-xl border border-zinc-300 dark:border-zinc-700 bg-white dark:bg-zinc-800 px-3 text-xs text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
                >
                  <option value="">Select Material Component</option>
                  {orderMaterials.map((m, idx) => (
                    <option key={m.id || idx} value={m.id}>
                      {m.materialName || m.productName || m.productId || `Material ${idx + 1}`} ({m.requiredQuantity || m.plannedQuantity || m.quantity} required)
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5">
                  Quantity to Issue / Consume *
                </label>
                <input
                  type="number"
                  step="any"
                  min="0.000001"
                  required
                  value={consumedQuantity}
                  onChange={(e) => setConsumedQuantity(e.target.value)}
                  placeholder="0.00"
                  className="w-full h-9 rounded-xl border border-zinc-300 dark:border-zinc-700 bg-white dark:bg-zinc-800 px-3 text-xs font-medium text-zinc-900 dark:text-white focus:outline-hidden focus:ring-2 focus:ring-primary/20"
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-zinc-700 dark:text-zinc-300 mb-1.5 flex items-center gap-1">
                    <Package size={13} className="text-zinc-400" />
                    <span>Source Warehouse *</span>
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

              <div className="pt-2 flex justify-end">
                <button
                  type="submit"
                  disabled={isConsuming}
                  className="px-4 py-2 rounded-xl bg-primary hover:bg-primary-dark text-white text-xs font-semibold shadow-xs flex items-center gap-1.5 transition-colors disabled:opacity-50"
                >
                  <ArrowRight size={13} />
                  <span>{isConsuming ? 'Issuing...' : 'Issue Material to Shop Floor'}</span>
                </button>
              </div>
            </form>
          )}
        </div>
      </div>
    </div>
  );
}
