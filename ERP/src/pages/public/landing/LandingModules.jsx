import React, { useState, useMemo, useRef, useCallback, useEffect } from 'react';
import { Check, ArrowRight, Layers, Sparkles, LayoutGrid, ChevronRight } from 'lucide-react';
import { ERP_MODULES, MODULE_CATEGORIES } from './landingData';
import { Link } from 'react-router-dom';
import RevealOnScroll from './RevealOnScroll';
import HorizontalCardRail from './HorizontalCardRail';

export default function LandingModules({ selectedModuleId: controlledModuleId, onSelectModule }) {
  const [activeCategory, setActiveCategory] = useState('all');
  const [internalModuleId, setInternalModuleId] = useState(ERP_MODULES[0]?.id || 'crm');
  const manualClickPauseUntilRef = useRef(0);
  const isScrollSyncUpdateRef = useRef(false);
  const isFirstMountRef = useRef(true);

  const selectedModuleId = controlledModuleId || internalModuleId;
  const selectedModuleIdRef = useRef(selectedModuleId);
  selectedModuleIdRef.current = selectedModuleId;

  const setSelectedModuleId = useCallback(
    (next) => {
      const resolved = typeof next === 'function' ? next(selectedModuleIdRef.current) : next;
      if (resolved === selectedModuleIdRef.current) return;
      if (typeof onSelectModule === 'function') {
        onSelectModule(resolved);
      } else {
        setInternalModuleId(resolved);
      }
    },
    [onSelectModule]
  );

  // When selected externally (e.g. from Hero quick-jump pills), reset category & pause scroll-sync briefly
  useEffect(() => {
    if (isFirstMountRef.current) {
      isFirstMountRef.current = false;
      return;
    }
    if (isScrollSyncUpdateRef.current) {
      isScrollSyncUpdateRef.current = false;
      return;
    }
    if (!controlledModuleId) return;
    manualClickPauseUntilRef.current = Date.now() + 1400;
    setActiveCategory('all');
  }, [controlledModuleId]);

  const filteredModules = useMemo(() => {
    if (activeCategory === 'all') return ERP_MODULES;
    return ERP_MODULES.filter((mod) => mod.category === activeCategory);
  }, [activeCategory]);

  const handleScrollProgress = useCallback(
    (progress) => {
      if (Date.now() < manualClickPauseUntilRef.current) return;
      if (filteredModules.length <= 1) return;
      const idx = Math.min(
        filteredModules.length - 1,
        Math.max(0, Math.round(progress * (filteredModules.length - 1)))
      );
      const nextMod = filteredModules[idx];
      if (nextMod && nextMod.id !== selectedModuleIdRef.current) {
        isScrollSyncUpdateRef.current = true;
        setSelectedModuleId(nextMod.id);
      }
    },
    [filteredModules, setSelectedModuleId]
  );

  const handleCardSelect = (modId) => {
    manualClickPauseUntilRef.current = Date.now() + 1400;
    setSelectedModuleId(modId);
  };

  const activeModule = useMemo(() => {
    return (
      filteredModules.find((m) => m.id === selectedModuleId) ||
      filteredModules[0] ||
      ERP_MODULES[0]
    );
  }, [filteredModules, selectedModuleId]);

  const handleCategoryChange = (catId) => {
    setActiveCategory(catId);
    const nextList = catId === 'all' ? ERP_MODULES : ERP_MODULES.filter((m) => m.category === catId);
    if (nextList.length > 0 && !nextList.some((m) => m.id === selectedModuleId)) {
      setSelectedModuleId(nextList[0].id);
    }
  };

  const ActiveIcon = activeModule.icon;

  return (
    <section
      id="modules"
      className="scroll-mt-24 py-16 sm:py-24 bg-[#ECEFF2] dark:bg-[#17191D] border-t border-[#CBD3DC] dark:border-[#343A43] relative transition-colors duration-300"
    >
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        {/* Pinned Header + Horizontal Cards + Inspector */}
        <HorizontalCardRail
          ariaLabel="ERP Modules"
          scrollAmount={310}
          stickyTopClass="top-18 sm:top-20"
          onScrollProgress={handleScrollProgress}
          header={
            <div className="flex flex-col lg:flex-row lg:items-end justify-between gap-4 mb-5">
              <div className="max-w-2xl">
                <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#D8DFE6] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] text-[#344454] dark:text-[#34B68A] text-[11px] font-bold uppercase tracking-wider mb-2">
                  <Layers size={13} className="text-[#344454] dark:text-[#34B68A]" />
                  <span>Integrated Capabilities • 11 Modules</span>
                </span>
                <h2 className="text-2xl sm:text-4xl font-display font-black text-[#344454] dark:text-white tracking-tight">
                  Complete Enterprise Stack, Zero Silos
                </h2>
                <p className="text-xs sm:text-sm text-[#475768] dark:text-[#8B9BB4] mt-1.5 leading-relaxed">
                  Every pillar shares one real-time ledger. Click any card to inspect its workspace screens.
                </p>
              </div>

              {/* Category Filter Tabs */}
              <div className="flex flex-wrap items-center gap-1.5 shrink-0">
                {MODULE_CATEGORIES.map((cat) => {
                  const isSelected = activeCategory === cat.id;
                  return (
                    <button
                      key={cat.id}
                      type="button"
                      onClick={() => handleCategoryChange(cat.id)}
                      className={`px-3 py-1.5 rounded-xl text-xs font-bold transition-all duration-200 cursor-pointer ${
                        isSelected
                          ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] shadow-sm'
                          : 'bg-[#F6F8FA] dark:bg-[#22262C] text-[#475768] dark:text-[#8B9BB4] border border-[#CBD3DC] dark:border-[#343A43] hover:border-[#8B9BB4] dark:hover:border-[#34B68A]/50 hover:text-[#344454] dark:hover:text-white'
                      }`}
                    >
                      {cat.label}
                    </button>
                  );
                })}
              </div>
            </div>
          }
          footer={
            <div className="mt-4 rounded-3xl bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] p-5 sm:p-6 shadow-md dark:shadow-none">
              <div key={activeModule.id} className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-center animate-live-ticker">
                <div className="lg:col-span-7 space-y-2.5">
                  <div className="flex items-center gap-3">
                    <div className="w-10 h-10 rounded-xl bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] flex items-center justify-center shadow-sm shrink-0">
                      <ActiveIcon size={20} />
                    </div>
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="text-[10px] font-bold uppercase tracking-wider text-[#34B68A] dark:text-[#34B68A] font-mono">
                          {activeModule.badge}
                        </span>
                        <span className="text-[10px] px-2 py-0.5 rounded-full bg-[#D8DFE6] dark:bg-[#292E35] text-[#344454] dark:text-[#E5E7EB] font-mono font-semibold">
                          {activeModule.highlightMetric}
                        </span>
                      </div>
                      <h3 className="text-lg sm:text-xl font-bold text-[#344454] dark:text-white">
                        {activeModule.name}
                      </h3>
                    </div>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 pt-1">
                    {activeModule.features.map((feat) => (
                      <div key={feat} className="flex items-start gap-2 text-xs text-[#344454] dark:text-[#D8DFE6]">
                        <div className="w-4 h-4 rounded-full bg-[#D8DFE6] dark:bg-[#292E35] text-[#34B68A] dark:text-[#34B68A] flex items-center justify-center shrink-0 mt-0.5">
                          <Check size={10} className="stroke-[3]" />
                        </div>
                        <span className="leading-snug">{feat}</span>
                      </div>
                    ))}
                  </div>
                </div>

                {/* Right: Live Sub-Screens & Launch CTA */}
                <div className="lg:col-span-5 bg-[#E2E7EC] dark:bg-[#1C1F24] rounded-2xl border border-[#CBD3DC] dark:border-[#343A43] p-4 space-y-3">
                  <div className="flex items-center justify-between text-[11px] font-mono text-[#475768] dark:text-[#8B9BB4] border-b border-[#CBD3DC] dark:border-[#343A43] pb-2">
                    <span className="flex items-center gap-1.5 font-bold text-[#344454] dark:text-[#E5E7EB]">
                      <LayoutGrid size={13} className="text-[#34B68A] dark:text-[#34B68A]" />
                      Included Workspace Screens
                    </span>
                    <span>{activeModule.subScreens?.length || 0} Views</span>
                  </div>

                  <div className="flex flex-wrap gap-1.5">
                    {(activeModule.subScreens || []).map((screen) => (
                      <span
                        key={screen}
                        className="inline-flex items-center gap-1 px-2 py-1 rounded-lg bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] text-[11px] font-medium text-[#344454] dark:text-[#D8DFE6]"
                      >
                        <ChevronRight size={10} className="text-[#34B68A] dark:text-[#34B68A]" />
                        {screen}
                      </span>
                    ))}
                  </div>

                  <div className="pt-1 flex items-center justify-between">
                    <span className="text-[11px] text-[#6D7E8F] dark:text-[#8B9BB4]">
                      Included in 30-day free trial
                    </span>
                    <Link
                      to="/try-free"
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] text-xs font-bold hover:bg-[#475768] dark:hover:bg-[#34B68A] transition-colors"
                    >
                      <span>Try {activeModule.shortName}</span>
                      <ArrowRight size={12} />
                    </Link>
                  </div>
                </div>
              </div>
            </div>
          }
        >
          {filteredModules.map((mod) => {
            const Icon = mod.icon;
            const isSelected = activeModule.id === mod.id;

            return (
              <button
                key={mod.id}
                type="button"
                onClick={() => handleCardSelect(mod.id)}
                className={`w-[265px] sm:w-[290px] shrink-0 text-left group bg-[#F6F8FA] dark:bg-[#22262C] rounded-2xl border p-4 sm:p-5 transition-all duration-200 flex flex-col justify-between relative overflow-hidden cursor-pointer ${
                  isSelected
                    ? 'border-[#34B68A] dark:border-[#34B68A] ring-2 ring-[#34B68A]/20 dark:ring-[#34B68A]/20 shadow-lg -translate-y-1'
                    : 'border-[#CBD3DC] dark:border-[#343A43] shadow-xs dark:shadow-none hover:shadow-md hover:border-[#8B9BB4] dark:hover:border-[#34B68A]/60 hover:-translate-y-1'
                }`}
              >
                <div
                  className={`absolute top-0 left-0 h-1 bg-[#34B68A] dark:bg-[#34B68A] transition-all duration-300 ease-out ${
                    isSelected ? 'w-full' : 'w-0 group-hover:w-full'
                  }`}
                />

                <div>
                  <div className="flex items-center justify-between mb-3">
                    <div
                      className={`w-9 h-9 rounded-xl border flex items-center justify-center transition-all duration-200 ${
                        isSelected
                          ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] border-transparent'
                          : 'bg-[#D8DFE6] dark:bg-[#292E35] text-[#344454] dark:text-[#34B68A] border-[#8B9BB4]/40 dark:border-[#343A43] group-hover:scale-105'
                      }`}
                    >
                      <Icon size={18} />
                    </div>
                    <span className="text-[10px] font-bold px-2 py-0.5 rounded-full border border-[#CBD3DC] dark:border-[#343A43] bg-[#E2E7EC] dark:bg-[#292E35] text-[#344454] dark:text-[#E5E7EB] font-mono">
                      {mod.highlightMetric}
                    </span>
                  </div>

                  <h3 className="text-sm sm:text-base font-bold text-[#344454] dark:text-[#E5E7EB] mb-1 group-hover:text-[#283542] dark:group-hover:text-white transition-colors">
                    {mod.name}
                  </h3>
                  <p className="text-xs text-[#475768] dark:text-[#8B9BB4] leading-relaxed line-clamp-2">
                    {mod.description}
                  </p>
                </div>

                <div className="mt-3 pt-2.5 border-t border-[#CBD3DC]/80 dark:border-[#343A43] flex items-center justify-between text-[11px] font-mono">
                  <span className="text-[#6D7E8F] dark:text-[#8B9BB4]">
                    {mod.subScreens?.length || 0} Screens
                  </span>
                  <span className={`font-bold ${isSelected ? 'text-[#34B68A] dark:text-[#34B68A]' : 'text-[#475768] dark:text-[#8B9BB4] group-hover:text-[#34B68A] dark:group-hover:text-[#34B68A]'}`}>
                    {isSelected ? 'Selected ●' : 'Inspect →'}
                  </span>
                </div>
              </button>
            );
          })}
        </HorizontalCardRail>

        {/* Bottom Module Inclusions Banner */}
        <RevealOnScroll delay={100}>
          <div className="mt-10 p-6 sm:p-7 rounded-3xl bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] flex flex-col sm:flex-row items-center justify-between gap-4 text-center sm:text-left shadow-xs dark:shadow-none">
            <div>
              <h4 className="text-base font-bold text-[#344454] dark:text-white flex items-center justify-center sm:justify-start gap-2">
                <Sparkles size={16} className="text-[#8B9BB4] dark:text-[#34B68A]" />
                <span>All 11 Core Modules Are Included in Your 30-Day Free Trial</span>
              </h4>
              <p className="text-xs sm:text-sm text-[#475768] dark:text-[#8B9BB4] mt-0.5">
                No artificial feature gates or hidden add-on fees. Provision your trial workspace and evaluate with your real business operations.
              </p>
            </div>
            <Link
              to="/try-free"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] text-xs font-bold hover:bg-[#475768] dark:hover:bg-[#34B68A] transition-colors shrink-0 shadow-xs group"
            >
              <span>Start Free Trial</span>
              <ArrowRight size={14} className="group-hover:translate-x-1 transition-transform" />
            </Link>
          </div>
        </RevealOnScroll>
      </div>
    </section>
  );
}
