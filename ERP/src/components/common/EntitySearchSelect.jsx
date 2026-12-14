import React, { useState, useEffect, useRef, useCallback, useMemo } from 'react';
import { ChevronDown, Search, X, RefreshCw, Loader2 } from 'lucide-react';
import apiClient from '../../api/common/client';
import { getActiveCompanyId } from '../../api/common/interceptors';
import { extractEntityRecords } from '../../features/hr/components/hrCrudUtils';
import Input from './Input';

function extractRecords(res) {
  return extractEntityRecords(res);
}

function defaultMapOption(item) {
  if (!item || typeof item !== 'object') {
    return { value: String(item ?? ''), label: String(item ?? '') };
  }
  const code =
    item.code ||
    item.employeeCode ||
    item.warehouseCode ||
    item.cameraCode ||
    item.deviceCode ||
    item.loanCode ||
    item.payslipNumber ||
    item.accountCode ||
    item.orderNumber ||
    item.runNumber;
  const name =
    item.fullName ||
    item.name ||
    item.title ||
    item.warehouseName ||
    item.cameraName ||
    item.deviceName ||
    item.accountName ||
    (item.firstName ? `${item.firstName} ${item.lastName || ''}`.trim() : null) ||
    (item.payrollYear && item.payrollMonth ? `Payroll ${item.payrollYear}-${String(item.payrollMonth).padStart(2, '0')}` : null) ||
    (item.attendanceDate ? `Attendance ${item.attendanceDate}` : null) ||
    code ||
    item.id;
  const label = code && name && String(code) !== String(name) ? `${code} — ${name}` : String(name || item.id);
  const sublabel = [item.workEmail || item.email, item.city, item.status].filter(Boolean).join(' · ');
  const isInactive = item.isActive === false || (item.status && String(item.status).toUpperCase() === 'INACTIVE');
  return {
    value: item.id,
    label,
    sublabel,
    badge: isInactive ? 'Inactive' : undefined,
    inactive: isInactive,
    searchText: `${code || ''} ${name || ''} ${item.workEmail || item.email || ''} ${item.city || ''}`,
  };
}

export default function EntitySearchSelect({
  label,
  required = false,
  optionalLabel,
  value = null,
  onChange,
  fetchOptions,
  endpoint,
  companyId,
  params,
  mapOption = defaultMapOption,
  placeholder = 'Select record...',
  searchPlaceholder = 'Search by code or name...',
  emptyText,
  helperText,
  excludeIds = [],
  disabled = false,
  allowManualFallback = true,
  options: staticOptions,
  name,
}) {
  const [isOpen, setIsOpen] = useState(false);
  const [search, setSearch] = useState('');
  const [manualMode, setManualMode] = useState(false);
  const [fetchedOptions, setFetchedOptions] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const containerRef = useRef(null);
  const searchInputRef = useRef(null);

  const loadOptions = useCallback(async () => {
    if (Array.isArray(staticOptions)) return;
    if (!fetchOptions && !endpoint) return;
    setIsLoading(true);
    setErrorMsg('');
    try {
      let rawList = [];
      const resolvedCompanyId = companyId || getActiveCompanyId();
      if (typeof fetchOptions === 'function') {
        const res = await fetchOptions({ companyId: resolvedCompanyId, search });
        rawList = extractRecords(res);
      } else if (endpoint) {
        const baseParams = params?.pageSize !== undefined
          ? { page: 0, ...params }
          : { page: 1, size: 200, ...(params || {}) };
        const queryParams = { ...baseParams };
        if (resolvedCompanyId) queryParams.companyId = resolvedCompanyId;
        const headers = resolvedCompanyId ? { 'X-Company-Id': resolvedCompanyId } : undefined;
        const res = await apiClient.get(endpoint, { params: queryParams, headers });
        rawList = extractRecords(res);
      }
      const mapped = rawList
        .filter((item) => item && item.isDeleted !== true)
        .map(mapOption)
        .filter((opt) => opt && opt.value);
      setFetchedOptions(mapped);
    } catch (err) {
      const status = err?.response?.status;
      const apiMsg = err?.response?.data?.message;
      setErrorMsg(
        apiMsg
          ? `Couldn't load list (${status || 'error'}): ${apiMsg}`
          : status === 403
            ? "Permission denied (403) — couldn't load list"
            : "Couldn't load list"
      );
    } finally {
      setIsLoading(false);
    }
  }, [staticOptions, fetchOptions, endpoint, companyId, params, mapOption, search]);

  useEffect(() => {
    loadOptions();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [endpoint, companyId, staticOptions]);

  useEffect(() => {
    if (!isOpen) return;
    const handleOutside = (e) => {
      if (containerRef.current && !containerRef.current.contains(e.target)) {
        setIsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, [isOpen]);

  useEffect(() => {
    if (isOpen && searchInputRef.current) {
      searchInputRef.current.focus();
    }
  }, [isOpen]);

  const excludeSet = useMemo(() => new Set((excludeIds || []).filter(Boolean).map(String)), [excludeIds]);
  const allOptions = useMemo(() => {
    const base = Array.isArray(staticOptions) ? staticOptions : fetchedOptions;
    return base.filter((opt) => !excludeSet.has(String(opt.value)));
  }, [staticOptions, fetchedOptions, excludeSet]);

  const selectedOption = useMemo(
    () => allOptions.find((o) => String(o.value) === String(value)) || null,
    [allOptions, value]
  );

  const visibleOptions = useMemo(() => {
    const activeOnly = allOptions.filter((o) => !o.inactive || String(o.value) === String(value));
    const q = search.trim().toLowerCase();
    if (!q) return activeOnly;
    return activeOnly.filter((opt) => {
      const hay = `${opt.label || ''} ${opt.sublabel || ''} ${opt.searchText || ''}`.toLowerCase();
      return hay.includes(q);
    });
  }, [allOptions, search, value]);

  if (manualMode) {
    return (
      <div className="space-y-1">
        {label && (
          <div className="flex items-center justify-between gap-2">
            <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
              {label}
              {required && <span className="text-rose-500 ml-0.5">*</span>}
            </label>
            <button
              type="button"
              onClick={() => setManualMode(false)}
              className="text-[11px] font-medium text-emerald-700 dark:text-emerald-400 hover:underline whitespace-nowrap"
            >
              Back to dropdown
            </button>
          </div>
        )}
        <Input
          type="text"
          name={name}
          value={value ?? ''}
          disabled={disabled}
          onChange={(e) => {
            const next = e.target.value.trim();
            onChange?.(next ? next : null);
          }}
          placeholder="Enter UUID manually"
          className="font-mono text-xs"
        />
        {helperText && <p className="text-[11px] text-zinc-500 dark:text-[#8E95A5]">{helperText}</p>}
      </div>
    );
  }

  return (
    <div ref={containerRef} className="relative space-y-1">
      {label && (
        <div className="flex items-center justify-between gap-2">
          <label className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
            {label}
            {required && <span className="text-rose-500 ml-0.5">*</span>}
            {!required && optionalLabel && (
              <span className="ml-1 text-[11px] font-normal text-zinc-400 dark:text-[#8E95A5]">
                ({optionalLabel})
              </span>
            )}
          </label>
        </div>
      )}

      <div className="relative">
        <button
          type="button"
          disabled={disabled}
          onClick={() => !disabled && setIsOpen((prev) => !prev)}
          aria-expanded={isOpen}
          className={`w-full flex items-center justify-between gap-2 rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] px-3 py-2 text-left text-xs transition-colors focus:outline-none focus:ring-2 focus:ring-primary/30 ${
            disabled
              ? 'opacity-60 cursor-not-allowed bg-zinc-50 dark:bg-[#1D212C]'
              : 'hover:border-zinc-300 dark:hover:border-[#3A4154]'
          }`}
        >
          <span
            className={`truncate ${
              selectedOption || value
                ? 'text-zinc-900 dark:text-[#E6E8EE]'
                : 'text-zinc-400 dark:text-[#6B7184]'
            }`}
          >
            {selectedOption
              ? `${selectedOption.label}${selectedOption.badge ? ` (${selectedOption.badge})` : ''}`
              : value
                ? `Selected (${String(value).slice(0, 8)}...)`
                : placeholder}
          </span>
          <span className="flex items-center gap-1 shrink-0">
            {isLoading && <Loader2 size={13} className="animate-spin text-zinc-400" />}
            {value && !disabled && (
              <span
                role="button"
                tabIndex={0}
                aria-label="Clear selection"
                onClick={(e) => {
                  e.stopPropagation();
                  onChange?.(null, null);
                  setSearch('');
                }}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    e.stopPropagation();
                    onChange?.(null, null);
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
                placeholder={searchPlaceholder}
                className="w-full bg-transparent text-xs text-zinc-900 dark:text-[#E6E8EE] placeholder:text-zinc-400 focus:outline-none"
              />
              {!Array.isArray(staticOptions) && (
                <button
                  type="button"
                  onClick={loadOptions}
                  title="Refresh options"
                  aria-label="Refresh options"
                  className="p-1 rounded hover:bg-zinc-100 dark:hover:bg-[#222736] text-zinc-400 hover:text-zinc-600 dark:hover:text-[#E6E8EE] shrink-0"
                >
                  <RefreshCw size={12} className={isLoading ? 'animate-spin' : ''} />
                </button>
              )}
            </div>

            <div className="max-h-48 overflow-y-auto py-1">
              {isLoading ? (
                <div className="px-3 py-2.5 text-xs text-zinc-500 dark:text-[#8E95A5] flex items-center gap-2">
                  <Loader2 size={13} className="animate-spin" /> Loading...
                </div>
              ) : errorMsg ? (
                <div className="px-3 py-2.5 text-xs text-amber-700 dark:text-amber-300 flex items-center justify-between gap-2">
                  <span className="truncate">{errorMsg}</span>
                  <button
                    type="button"
                    onClick={loadOptions}
                    className="inline-flex items-center gap-1 font-medium hover:underline shrink-0"
                  >
                    <RefreshCw size={11} /> Retry
                  </button>
                </div>
              ) : visibleOptions.length === 0 ? (
                <div className="px-3 py-2.5 text-xs text-zinc-500 dark:text-[#8E95A5] flex items-center justify-between gap-2">
                  <span>
                    {allOptions.length === 0
                      ? (emptyText || (label ? `No ${label.toLowerCase()}s found` : 'No records found'))
                      : 'No matching records'}
                  </span>
                  {!Array.isArray(staticOptions) && allOptions.length === 0 && (
                    <button
                      type="button"
                      onClick={loadOptions}
                      className="inline-flex items-center gap-1 font-medium text-emerald-700 dark:text-emerald-400 hover:underline shrink-0"
                    >
                      <RefreshCw size={11} /> Refresh
                    </button>
                  )}
                </div>
              ) : (
                visibleOptions.map((opt) => {
                  const isSelected = String(opt.value) === String(value);
                  return (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() => {
                        onChange?.(opt.value, opt);
                        setIsOpen(false);
                        setSearch('');
                      }}
                      className={`w-full px-3 py-2 text-left transition-colors hover:bg-zinc-50 dark:hover:bg-[#222736] ${
                        isSelected ? 'bg-emerald-50/70 dark:bg-emerald-950/30' : ''
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-xs font-medium text-zinc-900 dark:text-[#E6E8EE] truncate">
                          {opt.label}
                        </span>
                        {opt.badge && (
                          <span className="text-[10px] px-1.5 py-0.5 rounded bg-zinc-100 dark:bg-[#2A2F3D] text-zinc-500 shrink-0">
                            {opt.badge}
                          </span>
                        )}
                      </div>
                      {opt.sublabel && (
                        <div className="text-[11px] text-zinc-500 dark:text-[#8E95A5] truncate">
                          {opt.sublabel}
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

      {errorMsg && (
        <div className="flex flex-wrap items-center justify-between gap-2 pt-0.5 text-[11px] text-amber-700 dark:text-amber-300">
          <span>{errorMsg}</span>
          <span className="inline-flex items-center gap-2 shrink-0">
            <button type="button" onClick={loadOptions} className="inline-flex items-center gap-1 font-medium hover:underline">
              <RefreshCw size={10} /> Retry
            </button>
            {allowManualFallback && (
              <button
                type="button"
                onClick={() => {
                  setIsOpen(false);
                  setManualMode(true);
                }}
                className="font-medium hover:underline"
              >
                Enter UUID manually
              </button>
            )}
          </span>
        </div>
      )}

      {!errorMsg && helperText && (
        <p className="text-[11px] text-zinc-500 dark:text-[#8E95A5]">{helperText}</p>
      )}
    </div>
  );
}
