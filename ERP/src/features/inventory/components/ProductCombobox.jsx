import React, { useState, useEffect, useLayoutEffect, useRef, useMemo } from 'react';
import { createPortal } from 'react-dom';
import { Check, Search, Package, Loader2, X, Tag } from 'lucide-react';
import { useProductList, useProductDetail } from '../../../api/inventory/hooks/useProduct';
import useDebounce from '../../../hooks/useDebounce';

/**
 * Searchable, debounced Product selector modeled after CustomerCombobox.
 * Loads all products on open (page size 1000) and merges with debounced server-side search.
 */
export default function ProductCombobox({
  value,
  onChange,
  filter = {},
  placeholder = 'Search or select product...',
  disabled = false,
  error = false,
  autoFocus = false,
  className = '',
  inputClassName = '',
}) {
  const [isOpen, setIsOpen] = useState(false);
  const [searchTerm, setSearchTerm] = useState('');
  const [activeIndex, setActiveIndex] = useState(-1);
  const [dropdownCoords, setDropdownCoords] = useState({ top: 0, left: 0, width: 280, openUpward: false });
  const dropdownRef = useRef(null);
  const portalMenuRef = useRef(null);

  const debouncedSearch = useDebounce(searchTerm, 300);

  // Load full product list when dropdown is opened or when a value needs its label resolved
  const { products: allProducts = [], isFetching: isFetchingAll } = useProductList(
    filter,
    { page: 0, size: 1000, sort: ['productName,asc'] },
    { skip: !isOpen && !value }
  );

  // Debounced server-side search when user types
  const { products: searchResults = [], isFetching: isSearching } = useProductList(
    { ...filter, searchKey: debouncedSearch.trim() },
    { page: 0, size: 100 },
    { skip: !isOpen || debouncedSearch.trim() === '' }
  );

  // Fallback detail lookup if value is not in the loaded list
  const matchedInLists = useMemo(() => {
    if (!value) return null;
    return allProducts.find((p) => p.id === value) || searchResults.find((p) => p.id === value) || null;
  }, [value, allProducts, searchResults]);

  const { product: detailProduct } = useProductDetail(value, {
    enabled: Boolean(value) && !matchedInLists,
  });

  const selectedProduct = matchedInLists || detailProduct || null;

  const getProductLabel = (p) => {
    if (!p) return '';
    const code = p.sku || p.productCode;
    return code ? `${p.productName} (${code})` : (p.productName || p.id || '');
  };

  // Merge local filtering + server search results (deduplicated)
  const displayProducts = useMemo(() => {
    const term = debouncedSearch.trim().toLowerCase();
    if (!term) return allProducts;

    const localFiltered = allProducts.filter((p) => {
      const name = (p.productName || '').toLowerCase();
      const sku = (p.sku || '').toLowerCase();
      const code = (p.productCode || '').toLowerCase();
      const barcode = (p.barcode || '').toLowerCase();
      return name.includes(term) || sku.includes(term) || code.includes(term) || barcode.includes(term);
    });

    const map = new Map();
    [...localFiltered, ...searchResults].forEach((p) => {
      if (p && p.id) map.set(p.id, p);
    });
    return Array.from(map.values());
  }, [allProducts, searchResults, debouncedSearch]);

  const isFetching = isSearching || (debouncedSearch.trim() === '' && isFetchingAll);

  // Position portal dropdown relative to trigger input
  useLayoutEffect(() => {
    if (!isOpen || !dropdownRef.current) return;
    const updatePosition = () => {
      if (!dropdownRef.current) return;
      const rect = dropdownRef.current.getBoundingClientRect();
      const spaceBelow = window.innerHeight - rect.bottom;
      const upward = spaceBelow < 260 && rect.top > spaceBelow;
      const width = Math.min(Math.max(rect.width, 280), window.innerWidth - 24);
      const left = Math.min(rect.left, window.innerWidth - width - 12);
      setDropdownCoords({
        top: upward ? rect.top - 6 : rect.bottom + 4,
        left: Math.max(12, left),
        width,
        openUpward: upward,
      });
    };
    updatePosition();
    window.addEventListener('resize', updatePosition);
    window.addEventListener('scroll', updatePosition, true);
    return () => {
      window.removeEventListener('resize', updatePosition);
      window.removeEventListener('scroll', updatePosition, true);
    };
  }, [isOpen]);

  // Click outside to close
  useEffect(() => {
    function handleClickOutside(event) {
      const inTrigger = dropdownRef.current && dropdownRef.current.contains(event.target);
      const inMenu = portalMenuRef.current && portalMenuRef.current.contains(event.target);
      if (!inTrigger && !inMenu) {
        setIsOpen(false);
        if (selectedProduct) {
          setSearchTerm(getProductLabel(selectedProduct));
        } else if (!value) {
          setSearchTerm('');
        }
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [selectedProduct, value]);

  // Sync display text when closed
  useEffect(() => {
    if (!isOpen) {
      if (selectedProduct) {
        setSearchTerm(getProductLabel(selectedProduct));
      } else if (!value) {
        setSearchTerm('');
      } else {
        setSearchTerm(String(value));
      }
    }
  }, [selectedProduct, value, isOpen]);

  useEffect(() => {
    setActiveIndex(-1);
  }, [debouncedSearch, displayProducts.length]);

  const handleSelect = (product) => {
    onChange(product.id, product);
    setSearchTerm(getProductLabel(product));
    setIsOpen(false);
  };

  const handleKeyDown = (e) => {
    if (disabled) return;
    if (!isOpen) {
      if (e.key === 'Enter' || e.key === 'ArrowDown') {
        e.preventDefault();
        setIsOpen(true);
      }
      return;
    }

    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setActiveIndex((prev) => (prev < displayProducts.length - 1 ? prev + 1 : prev));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setActiveIndex((prev) => (prev > 0 ? prev - 1 : 0));
    } else if (e.key === 'Enter') {
      e.preventDefault();
      if (activeIndex >= 0 && activeIndex < displayProducts.length) {
        handleSelect(displayProducts[activeIndex]);
      }
    } else if (e.key === 'Escape') {
      e.preventDefault();
      setIsOpen(false);
    }
  };

  return (
    <div className={`relative w-full group ${isOpen ? 'z-50' : 'z-10'} ${className}`} ref={dropdownRef}>
      <div className="relative">
        <Search size={14} className="absolute left-2.5 top-1/2 -translate-y-1/2 text-zinc-400 dark:text-[#6B7184] pointer-events-none" />
        <input
          type="text"
          placeholder={placeholder}
          value={searchTerm}
          disabled={disabled}
          autoFocus={autoFocus}
          onChange={(e) => {
            setSearchTerm(e.target.value);
            if (!isOpen) setIsOpen(true);
            if (e.target.value === '') {
              onChange('', null);
            }
          }}
          onFocus={() => {
            if (!disabled) {
              setIsOpen(true);
              if (selectedProduct && searchTerm === getProductLabel(selectedProduct)) {
                setSearchTerm('');
              }
            }
          }}
          onKeyDown={handleKeyDown}
          className={
            inputClassName ||
            `w-full h-9 pl-8 pr-8 rounded-md border text-xs bg-white dark:bg-[#1D212C] text-zinc-900 dark:text-[#E6E8EE] placeholder-zinc-400 dark:placeholder-[#6B7184] outline-none transition-colors ${
              error
                ? 'border-rose-300 focus:border-rose-500 focus:ring-2 focus:ring-rose-500/20'
                : 'border-zinc-200 dark:border-[#2A2F3D] focus:border-primary focus:ring-2 focus:ring-primary/20'
            } ${disabled ? 'bg-zinc-100 dark:bg-[#161922] text-zinc-500 cursor-not-allowed opacity-75' : ''}`
          }
        />

        {isFetching && (
          <div className="absolute right-8 top-1/2 -translate-y-1/2 pointer-events-none">
            <Loader2 className="h-3.5 w-3.5 animate-spin text-zinc-400" />
          </div>
        )}

        {searchTerm && !disabled && (
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              onChange('', null);
              setSearchTerm('');
              setIsOpen(true);
            }}
            className="absolute right-2.5 top-1/2 -translate-y-1/2 text-zinc-400 dark:text-[#6B7184] hover:text-zinc-600 dark:hover:text-[#E6E8EE] transition-colors focus:outline-none"
            title="Clear selection"
          >
            <X size={14} />
          </button>
        )}
      </div>

      {isOpen && !disabled && typeof document !== 'undefined' && createPortal(
        <div
          ref={portalMenuRef}
          style={{
            position: 'fixed',
            top: dropdownCoords.openUpward ? 'auto' : dropdownCoords.top,
            bottom: dropdownCoords.openUpward ? window.innerHeight - dropdownCoords.top : 'auto',
            left: dropdownCoords.left,
            width: dropdownCoords.width,
            zIndex: 9999,
          }}
          className="rounded-xl border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] shadow-xl animate-in fade-in zoom-in-95 duration-100 overflow-hidden flex flex-col"
        >
          <div className="max-h-[240px] overflow-y-auto overflow-x-hidden p-1 custom-scrollbar">
            {isFetching && displayProducts.length === 0 && (
              <div className="py-6 text-center text-xs text-zinc-500 dark:text-[#6B7184] flex items-center justify-center gap-2">
                <Loader2 className="h-4 w-4 animate-spin" />
                <span>Loading products...</span>
              </div>
            )}

            {!isFetching && displayProducts.length === 0 && (
              <div className="py-6 text-center text-xs text-zinc-500 dark:text-[#6B7184]">
                No products found
              </div>
            )}

            {displayProducts.map((product, index) => {
              const isSelected = value === product.id;
              const isHighlighted = activeIndex === index;
              const subParts = [
                product.sku ? `SKU: ${product.sku}` : product.productCode ? `Code: ${product.productCode}` : null,
                product.baseUomCode || null,
                product.productType || null,
              ].filter(Boolean);

              return (
                <div
                  key={product.id}
                  role="button"
                  tabIndex={0}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => handleSelect(product)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault();
                      handleSelect(product);
                    }
                  }}
                  className={`relative flex w-full cursor-pointer select-none items-center rounded-lg px-2.5 py-2 text-xs outline-none transition-colors ${
                    isHighlighted ? 'bg-zinc-100 dark:bg-[#222736] text-zinc-900 dark:text-[#E6E8EE]' : 'text-zinc-700 dark:text-[#A0A6B5]'
                  } ${
                    isSelected
                      ? 'bg-primary/5 dark:bg-[#4C8DFF]/15 font-medium text-primary dark:text-[#4C8DFF]'
                      : 'hover:bg-zinc-100 dark:hover:bg-[#222736] hover:text-zinc-900 dark:hover:text-[#E6E8EE]'
                  }`}
                >
                  <div className="mr-2.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-md bg-zinc-100 dark:bg-[#1D212C] text-zinc-500 dark:text-[#A0A6B5]">
                    <Package size={14} />
                  </div>

                  <div className="flex flex-col min-w-0 flex-1">
                    <span className={`truncate ${isSelected ? 'font-bold' : 'font-semibold'}`}>
                      {product.productName || product.id}
                    </span>
                    {subParts.length > 0 && (
                      <span className="flex items-center gap-1 text-[10px] text-zinc-500 dark:text-[#6B7184] truncate mt-0.5 font-mono">
                        <Tag size={9} className="shrink-0" />
                        <span className="truncate">{subParts.join(' • ')}</span>
                      </span>
                    )}
                  </div>

                  {isSelected && <Check className="ml-2 h-4 w-4 text-primary dark:text-[#4C8DFF] shrink-0" />}
                </div>
              );
            })}
          </div>
        </div>,
        document.body
      )}
    </div>
  );
}
