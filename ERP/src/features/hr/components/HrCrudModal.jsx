import React, { useState, useEffect, useRef } from 'react';
import { MapPin, RotateCcw, Sparkles, Edit3, AlertCircle, X, ChevronDown, Search, RefreshCw } from 'lucide-react';
import { Modal, FormField, Input, Select, Button, EntitySearchSelect } from '../../../components/common';
import { useLazyPreviewHrCodeQuery } from '../../../api/hr';

const CODE_REGEX = /^[A-Z0-9][A-Z0-9_-]{1,59}$/;

function SearchableSelectField({ field, value, onChange }) {
  const [isOpen, setIsOpen] = useState(false);
  const [search, setSearch] = useState('');
  const [manualMode, setManualMode] = useState(false);
  const containerRef = useRef(null);
  const searchInputRef = useRef(null);

  const allOptions = field.options || [];
  const inactiveOptions = field.inactiveOptions || [];
  const selectedOption =
    allOptions.find((o) => o.value === value) ||
    inactiveOptions.find((o) => o.value === value) ||
    null;

  useEffect(() => {
    if (!isOpen) return;
    const handleClickOutside = (e) => {
      if (containerRef.current && !containerRef.current.contains(e.target)) {
        setIsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [isOpen]);

  useEffect(() => {
    if (isOpen && searchInputRef.current) {
      searchInputRef.current.focus();
    }
  }, [isOpen]);

  const query = search.trim().toLowerCase();
  const visibleOptions = allOptions.filter((opt) => {
    if (!query) return true;
    const hay = `${opt.label || ''} ${opt.subtext || ''} ${opt.searchText || ''}`.toLowerCase();
    return hay.includes(query);
  });

  if (manualMode) {
    return (
      <div className="space-y-1.5">
        <div className="flex items-center justify-between gap-2">
          <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
            {field.label}
            {field.optionalLabel && (
              <span className="ml-1 text-[11px] font-normal text-zinc-400 dark:text-[#8E95A5]">
                ({field.optionalLabel})
              </span>
            )}
          </label>
          <button
            type="button"
            onClick={() => setManualMode(false)}
            className="text-[11px] font-medium text-emerald-700 dark:text-emerald-400 hover:underline whitespace-nowrap"
          >
            Back to dropdown
          </button>
        </div>
        <Input
          type="text"
          name={field.name}
          value={value ?? ''}
          onChange={(e) => onChange(e.target.value.trim())}
          placeholder="Enter Warehouse UUID (optional)"
          className="font-mono text-xs"
        />
        {field.helperText && (
          <p className="text-[11px] text-zinc-500 dark:text-[#8E95A5]">{field.helperText}</p>
        )}
      </div>
    );
  }

  return (
    <div ref={containerRef} className="relative space-y-1">
      <div className="flex items-center justify-between gap-2">
        <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
          {field.label}
          {field.required && <span className="text-rose-500 ml-0.5">*</span>}
          {!field.required && field.optionalLabel && (
            <span className="ml-1 text-[11px] font-normal text-zinc-400 dark:text-[#8E95A5]">
              ({field.optionalLabel})
            </span>
          )}
        </label>
      </div>

      <div className="relative">
        <button
          type="button"
          onClick={() => setIsOpen((o) => !o)}
          aria-expanded={isOpen}
          className="w-full flex items-center justify-between gap-2 rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] px-3 py-2 text-left text-xs text-zinc-900 dark:text-[#E6E8EE] hover:border-zinc-300 dark:hover:border-[#3A4154] focus:outline-none focus:ring-2 focus:ring-primary/30 transition-colors"
        >
          <span className={`truncate ${selectedOption || value ? 'text-zinc-900 dark:text-[#E6E8EE]' : 'text-zinc-400 dark:text-[#6B7184]'}`}>
            {selectedOption
              ? `${selectedOption.label}${selectedOption.inactive ? ' (Inactive)' : ''}`
              : value
                ? `Warehouse (${String(value).slice(0, 8)}...)`
                : (field.placeholder || `Select ${field.label}...`)}
          </span>
          <span className="flex items-center gap-1 shrink-0">
            {value && (
              <span
                role="button"
                tabIndex={0}
                aria-label="Clear warehouse selection"
                onClick={(e) => {
                  e.stopPropagation();
                  onChange('');
                  setSearch('');
                }}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    e.stopPropagation();
                    onChange('');
                    setSearch('');
                  }
                }}
                className="p-0.5 rounded hover:bg-zinc-100 dark:hover:bg-[#222736] text-zinc-400 hover:text-zinc-600 dark:hover:text-[#E6E8EE]"
              >
                <X size={13} />
              </span>
            )}
            <ChevronDown size={14} className={`text-zinc-400 transition-transform ${isOpen ? 'rotate-180' : ''}`} />
          </span>
        </button>

        {isOpen && (
          <div className="absolute z-50 mt-1 w-full rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#1D212C] shadow-lg overflow-hidden">
            <div className="p-2 border-b border-zinc-100 dark:border-[#2A2F3D] flex items-center gap-1.5">
              <Search size={13} className="text-zinc-400 shrink-0" />
              <input
                ref={searchInputRef}
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder={field.searchPlaceholder || 'Search by code or name...'}
                className="w-full bg-transparent text-xs text-zinc-900 dark:text-[#E6E8EE] placeholder:text-zinc-400 focus:outline-none"
              />
            </div>

            <div className="max-h-48 overflow-y-auto py-1">
              {field.isLoading ? (
                <div className="px-3 py-2.5 text-xs text-zinc-500 dark:text-[#8E95A5]">
                  {field.loadingText || 'Loading options...'}
                </div>
              ) : visibleOptions.length === 0 ? (
                <div className="px-3 py-2.5 text-xs text-zinc-500 dark:text-[#8E95A5]">
                  {field.emptyText || 'No active options found'}
                </div>
              ) : (
                visibleOptions.map((opt) => {
                  const isSelected = opt.value === value;
                  return (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() => {
                        onChange(opt.value);
                        setIsOpen(false);
                        setSearch('');
                      }}
                      className={`w-full px-3 py-2 text-left transition-colors hover:bg-zinc-50 dark:hover:bg-[#222736] ${
                        isSelected ? 'bg-emerald-50/70 dark:bg-emerald-950/30' : ''
                      }`}
                    >
                      <div className="text-xs font-medium text-zinc-900 dark:text-[#E6E8EE] truncate">
                        {opt.label}
                      </div>
                      {opt.subtext && (
                        <div className="text-[11px] text-zinc-500 dark:text-[#8E95A5] truncate">
                          {opt.subtext}
                        </div>
                      )}
                    </button>
                  );
                })
              )}
            </div>
          </div>
        )}
      </div>

      {field.isError && (
        <div className="flex flex-wrap items-center justify-between gap-2 pt-0.5 text-[11px] text-amber-700 dark:text-amber-300">
          <span>{field.errorText || "Couldn't load options right now."}</span>
          <span className="inline-flex items-center gap-2 shrink-0">
            {field.onRetry && (
              <button
                type="button"
                onClick={field.onRetry}
                className="inline-flex items-center gap-1 font-medium hover:underline"
              >
                <RefreshCw size={10} /> Retry
              </button>
            )}
            {field.allowManualUuidFallback && (
              <button
                type="button"
                onClick={() => {
                  setIsOpen(false);
                  setManualMode(true);
                }}
                className="font-medium hover:underline"
              >
                Enter Warehouse UUID manually
              </button>
            )}
          </span>
        </div>
      )}

      {!field.isError && field.helperText && (
        <p className="text-[11px] text-zinc-500 dark:text-[#8E95A5]">{field.helperText}</p>
      )}
    </div>
  );
}

function createIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `hr-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export function extractHrApiError(err, fallback = 'Operation failed.') {
  if (!err) return fallback;
  const data = err?.data || err?.response?.data;
  if (data?.message) return data.message;
  if (err?.message) return err.message;
  return fallback;
}

export default function HrCrudModal({
  isOpen,
  onClose,
  title,
  fields = [],
  initialData = null,
  companyId,
  onSubmit,
  isSubmitting = false,
  maxWidth = 'max-w-xl',
}) {
  const [formData, setFormData] = useState({});
  const [formError, setFormError] = useState('');
  const [geoNotice, setGeoNotice] = useState('');
  const [isLocating, setIsLocating] = useState(false);
  const [autoCodeFlags, setAutoCodeFlags] = useState({});
  const [previewCodes, setPreviewCodes] = useState({});
  const idempotencyKeyRef = useRef('');
  const [triggerPreview] = useLazyPreviewHrCodeQuery();

  const isEditMode = Boolean(initialData?.id);

  useEffect(() => {
    if (!isOpen) return;
    setFormError('');
    setGeoNotice('');
    idempotencyKeyRef.current = !initialData?.id ? createIdempotencyKey() : '';
    const next = {};
    const nextAuto = {};
    fields.forEach((f) => {
      const raw = initialData?.[f.name];
      if (raw !== undefined && raw !== null) {
        next[f.name] = f.type === 'json' && typeof raw === 'object' ? JSON.stringify(raw, null, 2) : raw;
      } else if (f.defaultValue !== undefined) {
        next[f.name] = f.defaultValue;
      } else if (f.type === 'checkbox') {
        next[f.name] = false;
      } else {
        next[f.name] = '';
      }
      if (f.autoCodeEntity) {
        nextAuto[f.name] = !initialData?.id;
      }
    });
    setFormData(next);
    setAutoCodeFlags(nextAuto);
    setPreviewCodes({});
  }, [isOpen, initialData, fields]);

  const autoCodeFields = fields.filter((f) => f.autoCodeEntity);
  const scopeHintKey = autoCodeFields
    .map((f) => (f.scopeHintField ? `${f.name}:${formData[f.scopeHintField] || ''}` : f.name))
    .join('|');

  useEffect(() => {
    if (!isOpen || isEditMode || !companyId || autoCodeFields.length === 0) return;
    const timer = setTimeout(() => {
      autoCodeFields.forEach(async (f) => {
        if (!autoCodeFlags[f.name]) return;
        try {
          const scopeHint = f.scopeHintField ? formData[f.scopeHintField] : undefined;
          const res = await triggerPreview(
            { companyId, entityType: f.autoCodeEntity, scopeHint },
            true
          ).unwrap();
          const preview = res?.data?.previewCode || res?.previewCode;
          if (preview) {
            setPreviewCodes((prev) => ({ ...prev, [f.name]: preview }));
          }
        } catch {
          // Non-blocking: backend still generates authoritative code on save
        }
      });
    }, 220);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, isEditMode, companyId, scopeHintKey, JSON.stringify(autoCodeFlags)]);

  const handleChange = (field, value) => {
    setFormData((prev) => ({ ...prev, [field.name]: value }));
  };

  const handleFormSubmit = async (e) => {
    e.preventDefault();
    setFormError('');

    const payload = {};
    for (const f of fields) {
      if (f.type === 'geolocate') continue;
      if (f.autoCodeEntity) {
        if (isEditMode) {
          payload[f.name] = formData[f.name];
          continue;
        }
        const isAuto = Boolean(autoCodeFlags[f.name]);
        if (isAuto) {
          payload.autoGenerateCode = true;
          payload[f.name] = null;
          continue;
        }
        const normalized = String(formData[f.name] || '').trim().toUpperCase();
        if (!normalized) {
          setFormError(`${f.label} is required when Auto-generate is turned off.`);
          return;
        }
        if (!CODE_REGEX.test(normalized)) {
          setFormError(`${f.label} must be 2-60 characters (A-Z, 0-9, '-' or '_').`);
          return;
        }
        payload.autoGenerateCode = false;
        payload[f.name] = normalized;
        continue;
      }
      let val = formData[f.name];
      if (f.required && (val === '' || val === null || val === undefined)) {
        setFormError(`${f.label} is required.`);
        return;
      }
      if (f.type === 'entity-select' || f.type === 'searchable-select') {
        payload[f.name] = val ? val : null;
        continue;
      }
      if (val === '' || val === undefined) {
        if (f.omitWhenEmpty !== false) continue;
        payload[f.name] = null;
        continue;
      }
      if (f.type === 'number') {
        const num = Number(val);
        if (!Number.isFinite(num)) {
          setFormError(`${f.label} must be a valid number.`);
          return;
        }
        payload[f.name] = num;
      } else if (f.type === 'checkbox') {
        payload[f.name] = Boolean(val);
      } else if (f.type === 'json') {
        try {
          payload[f.name] = typeof val === 'string' ? JSON.parse(val) : val;
        } catch {
          setFormError(`${f.label} must be valid JSON.`);
          return;
        }
      } else if (f.type === 'csv-numbers') {
        payload[f.name] = String(val)
          .split(',')
          .map((s) => Number(s.trim()))
          .filter((n) => Number.isFinite(n));
      } else {
        payload[f.name] = val;
      }
    }

    try {
      await onSubmit(payload, { idempotencyKey: idempotencyKeyRef.current || undefined });
    } catch (err) {
      setFormError(extractHrApiError(err, 'Failed to save record.'));
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={title}
      maxWidth={maxWidth}
      bodyClassName="flex-1 min-h-0 flex flex-col overflow-hidden bg-white dark:bg-[#1D212C]"
    >
      <form onSubmit={handleFormSubmit} className="flex-1 min-h-0 flex flex-col">
        <div className="flex-1 min-h-0 overflow-y-auto overscroll-contain px-4 py-4 sm:px-6 space-y-4">
          {formError && (
            <div className="p-3 rounded-lg border border-rose-200 bg-rose-50 text-rose-700 dark:border-rose-900/50 dark:bg-rose-950/30 dark:text-rose-300 text-xs font-medium">
              {formError}
            </div>
          )}

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 pb-2">
            {fields.map((f) => {
              const colSpan = f.fullWidth || f.type === 'textarea' || f.type === 'json' ? 'md:col-span-2' : '';
              if (f.type === 'geolocate') {
                const handleUseCurrentLocation = () => {
                  if (typeof navigator === 'undefined' || !navigator.geolocation) {
                    setGeoNotice('Browser geolocation is unavailable on this device/context. Please enter Latitude and Longitude manually.');
                    return;
                  }
                  setIsLocating(true);
                  setGeoNotice('');
                  navigator.geolocation.getCurrentPosition(
                    (pos) => {
                      setFormData((prev) => ({
                        ...prev,
                        [f.latField || 'latitude']: Number(pos.coords.latitude.toFixed(6)),
                        [f.lngField || 'longitude']: Number(pos.coords.longitude.toFixed(6)),
                      }));
                      setGeoNotice('');
                      setIsLocating(false);
                    },
                    (err) => {
                      const denied = err?.code === 1;
                      setGeoNotice(
                        denied
                          ? 'Location access was denied by your browser. Allow location permission in site settings to auto-fill, or enter Latitude and Longitude manually.'
                          : (err?.message || 'Unable to capture current GPS location. You can still enter Latitude and Longitude manually.')
                      );
                      setIsLocating(false);
                    },
                    { enableHighAccuracy: true, timeout: 8000, maximumAge: 60000 }
                  );
                };
                return (
                  <div key={f.name} className={`space-y-2 ${colSpan}`}>
                    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 p-3 rounded-lg border border-dashed border-zinc-300 dark:border-[#2A2F3D] bg-zinc-50/70 dark:bg-[#1D212C]/50">
                      <span className="text-xs text-zinc-600 dark:text-[#A0A6B5] leading-relaxed">
                        {f.helperText || 'Capture branch/factory GPS coordinates from your current device.'}
                      </span>
                      <Button
                        type="button"
                        size="sm"
                        variant="secondary"
                        onClick={handleUseCurrentLocation}
                        disabled={isLocating}
                        className="whitespace-nowrap shrink-0 self-start sm:self-center inline-flex items-center justify-center gap-1.5 px-3"
                      >
                        <MapPin size={14} className="shrink-0" />
                        <span>{isLocating ? 'Locating...' : (f.label || 'Use Current Location')}</span>
                      </Button>
                    </div>
                    {geoNotice && (
                      <div className="flex items-start justify-between gap-2 p-2.5 rounded-lg border border-amber-200 bg-amber-50/80 text-amber-800 dark:border-amber-900/50 dark:bg-amber-950/30 dark:text-amber-300 text-xs">
                        <div className="flex items-start gap-2">
                          <AlertCircle size={14} className="shrink-0 mt-0.5" />
                          <span>{geoNotice}</span>
                        </div>
                        <button
                          type="button"
                          onClick={() => setGeoNotice('')}
                          aria-label="Dismiss location notice"
                          className="p-0.5 rounded hover:bg-amber-100 dark:hover:bg-amber-900/40 shrink-0"
                        >
                          <X size={13} />
                        </button>
                      </div>
                    )}
                  </div>
                );
              }
              if (f.type === 'checkbox') {
                return (
                  <div key={f.name} className={`flex items-center gap-2.5 py-1 ${colSpan}`}>
                    <input
                      id={`hr-field-${f.name}`}
                      type="checkbox"
                      checked={Boolean(formData[f.name])}
                      onChange={(e) => handleChange(f, e.target.checked)}
                      className="h-4 w-4 rounded border-zinc-300 text-primary focus:ring-primary shrink-0"
                    />
                    <label htmlFor={`hr-field-${f.name}`} className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE] cursor-pointer">
                      {f.label}
                    </label>
                  </div>
                );
              }

              if (f.autoCodeEntity) {
                const isAuto = !isEditMode && Boolean(autoCodeFlags[f.name]);
                const previewValue = previewCodes[f.name];
                return (
                  <div key={f.name} className={colSpan}>
                    <div className="flex items-center justify-between gap-2 mb-1">
                      <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE] truncate">
                        {f.label}
                        {!isAuto && !isEditMode && <span className="text-rose-500 ml-0.5">*</span>}
                      </label>
                      {!isEditMode && (
                        <button
                          type="button"
                          onClick={() => {
                            const nextAuto = !isAuto;
                            setAutoCodeFlags((prev) => ({ ...prev, [f.name]: nextAuto }));
                            if (nextAuto) {
                              setFormData((prev) => ({ ...prev, [f.name]: '' }));
                            }
                          }}
                          className="inline-flex items-center gap-1 text-[11px] font-medium text-emerald-700 dark:text-emerald-400 hover:underline whitespace-nowrap shrink-0"
                        >
                          {isAuto ? (
                            <>
                              <Edit3 size={11} /> Edit manually
                            </>
                          ) : (
                            <>
                              <RotateCcw size={11} /> Reset to Auto
                            </>
                          )}
                        </button>
                      )}
                    </div>
                    <div className="relative">
                      <Input
                        type="text"
                        name={f.name}
                        value={isAuto ? (previewValue ? `${previewValue}` : 'Auto-generated on save') : (formData[f.name] ?? '')}
                        disabled={isAuto || isEditMode}
                        onChange={(e) => handleChange(f, e.target.value.toUpperCase())}
                        placeholder={isAuto ? 'Auto-generated on save' : (f.placeholder || 'e.g. BR-HQ-001')}
                        className={isAuto || isEditMode ? 'bg-zinc-50 dark:bg-[#1D212C] text-zinc-500 font-mono pr-16' : 'font-mono uppercase'}
                      />
                      {isAuto && (
                        <span className="absolute right-2.5 top-1/2 -translate-y-1/2 inline-flex items-center gap-1 px-1.5 py-0.5 rounded bg-emerald-50 dark:bg-emerald-950/50 text-emerald-700 dark:text-emerald-300 text-[10px] font-semibold pointer-events-none">
                          <Sparkles size={10} /> Auto
                        </span>
                      )}
                    </div>
                    <p className="mt-1 text-[11px] text-zinc-500 dark:text-[#8E95A5]">
                      {isEditMode
                        ? 'Business code is locked after creation.'
                        : isAuto
                          ? 'Preview only — final unique code is assigned atomically on save.'
                          : 'Uppercase A-Z, 0-9, hyphens or underscores (2-60 chars).'}
                    </p>
                  </div>
                );
              }

              if (f.type === 'entity-select') {
                return (
                  <div key={f.name} className={colSpan}>
                    <EntitySearchSelect
                      name={f.name}
                      label={f.label}
                      required={f.required}
                      optionalLabel={f.optionalLabel}
                      value={formData[f.name] || null}
                      onChange={(val) => handleChange(f, val || '')}
                      fetchOptions={f.fetchOptions}
                      endpoint={f.endpoint}
                      companyId={companyId}
                      params={f.params}
                      mapOption={f.mapOption}
                      placeholder={f.placeholder || `Select ${f.label}...`}
                      searchPlaceholder={f.searchPlaceholder}
                      helperText={f.helperText}
                      excludeIds={f.excludeSelf && initialData?.id ? [initialData.id] : f.excludeIds}
                      disabled={f.disabled}
                      allowManualFallback={f.allowManualFallback !== false}
                    />
                  </div>
                );
              }

              if (f.type === 'searchable-select') {
                return (
                  <div key={f.name} className={colSpan}>
                    <SearchableSelectField
                      field={f}
                      value={formData[f.name] ?? ''}
                      onChange={(val) => handleChange(f, val)}
                    />
                  </div>
                );
              }

              return (
                <div key={f.name} className={colSpan}>
                  <FormField label={f.label} required={f.required} helperText={f.helperText}>
                    {f.type === 'select' ? (
                      <Select
                        name={f.name}
                        value={formData[f.name] ?? ''}
                        onChange={(e) => handleChange(f, e.target.value)}
                        required={f.required}
                      >
                        <option value="">{f.placeholder || `Select ${f.label}`}</option>
                        {(f.options || []).map((opt) => (
                          <option key={opt.value} value={opt.value}>
                            {opt.label}
                          </option>
                        ))}
                      </Select>
                    ) : f.type === 'textarea' || f.type === 'json' ? (
                      <textarea
                        name={f.name}
                        rows={f.rows || 3}
                        value={formData[f.name] ?? ''}
                        onChange={(e) => handleChange(f, e.target.value)}
                        placeholder={f.placeholder}
                        required={f.required}
                        className="w-full rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] px-3 py-2 text-xs text-zinc-900 dark:text-[#E6E8EE] focus:outline-none focus:ring-2 focus:ring-primary/30 font-mono"
                      />
                    ) : (
                      <Input
                        type={f.type || 'text'}
                        name={f.name}
                        step={f.step}
                        value={formData[f.name] ?? ''}
                        onChange={(e) => handleChange(f, e.target.value)}
                        placeholder={f.placeholder}
                        required={f.required}
                      />
                    )}
                  </FormField>
                </div>
              );
            })}
          </div>
        </div>

        <div className="shrink-0 border-t border-zinc-200 dark:border-[#2A2F3D] px-4 py-3 sm:px-6 flex items-center justify-end gap-3 bg-white dark:bg-[#1D212C]">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isSubmitting}>
            Cancel
          </Button>
          <Button type="submit" disabled={isSubmitting}>
            {isSubmitting ? 'Saving...' : (initialData?.id ? 'Update' : 'Create')}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
