import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  CheckCircle2,
  ShieldCheck,
  Sparkles,
  Building2,
  Calculator,
  Target,
  ShoppingCart,
  Factory,
  Banknote,
  UserCheck,
  Zap,
  MessageSquare,
  PieChart,
  Layers,
  Activity,
  Pause,
  Play,
} from 'lucide-react';
import { scrollToSection } from './landingData';

const HERO_PILLS = [
  { id: 'crm', label: 'CRM', icon: Target },
  { id: 'sales', label: 'Sales', icon: ShoppingCart },
  { id: 'manufacturing', label: 'Manufacturing', icon: Factory },
  { id: 'finance', label: 'Accounting & GST', icon: Banknote },
  { id: 'hr', label: 'HR & Payroll', icon: UserCheck },
  { id: 'workflows', label: 'Automation DAG', icon: Zap },
  { id: 'communication', label: 'Team Chat', icon: MessageSquare },
  { id: 'reports', label: 'Reports', icon: PieChart },
];

const HERO_ROLE_SPOTLIGHTS = [
  {
    id: 'cfo',
    role: 'Founder & CFO',
    icon: Banknote,
    headline: '100% Balanced General Ledger & Multi-Company Roll-Ups',
    metricLabel: 'Consolidated Monthly Revenue',
    metricValue: '₹1,42,80,000',
    delta: '+18.4% MoM',
    bars: [42, 58, 52, 74, 68, 92],
    badge: 'GSTR-1 / 3B / 2B Synced',
    highlights: ['Multi-Entity Consolidation', 'Trial Balance & P&L', 'Bank Reconciliation', 'Immutable Audit Logs'],
  },
  {
    id: 'sales',
    role: 'Sales & CRM',
    icon: Target,
    headline: 'Omnichannel Lead Capture to GST Tax Invoice in 1 Click',
    metricLabel: 'Active Opportunity Pipeline',
    metricValue: '₹48,60,000',
    delta: '34 Deals Active',
    bars: [35, 48, 66, 60, 82, 95],
    badge: 'Meta + IndiaMART Sync',
    highlights: ['Lead Scoring & Kanban', 'Quotation → SO → Invoice', 'Delivery Challans', 'WhatsApp & Email Dispatch'],
  },
  {
    id: 'ops',
    role: 'Operations & Mfg',
    icon: Factory,
    headline: 'Multi-Warehouse FIFO Stock, BOM & Shop-Floor WIP Control',
    metricLabel: 'Active Production Orders',
    metricValue: '24 Batches',
    delta: '99.2% QC Pass',
    bars: [60, 72, 65, 84, 79, 90],
    badge: '3-Way Match Armed',
    highlights: ['BOM & Production Orders', 'Bin & Batch Tracking', 'PR → RFQ → PO → GRN', 'Quality Holds & Scrap'],
  },
  {
    id: 'hr',
    role: 'HR & Automation',
    icon: Zap,
    headline: 'Visual DAG Workflows, Approvals, Payroll & Team Chat',
    metricLabel: 'Automated Workflow SLA',
    metricValue: '99.4% SLA',
    delta: '0ms WebSocket',
    bars: [50, 64, 78, 86, 91, 98],
    badge: 'Live WebSocket Engine',
    highlights: ['Attendance, Shifts & Leave', 'Payroll & Expense Claims', 'Visual Workflow Builder', 'Team Chat & Notifications'],
  },
];

export default function LandingHero({ children, onSelectModule }) {
  const [activeRoleIdx, setActiveRoleIdx] = useState(0);
  const [isRolePaused, setIsRolePaused] = useState(false);
  const [progress, setProgress] = useState(0);

  useEffect(() => {
    if (isRolePaused) return;
    const duration = 4800;
    const tick = 60;
    const step = (tick / duration) * 100;

    const timer = setInterval(() => {
      setProgress((prev) => {
        if (prev >= 100) {
          setActiveRoleIdx((curr) => (curr + 1) % HERO_ROLE_SPOTLIGHTS.length);
          return 0;
        }
        return prev + step;
      });
    }, tick);

    return () => clearInterval(timer);
  }, [isRolePaused]);

  const activeSpotlight = HERO_ROLE_SPOTLIGHTS[activeRoleIdx] || HERO_ROLE_SPOTLIGHTS[0];
  const SpotlightIcon = activeSpotlight.icon;

  const handleRoleSelect = (idx) => {
    setActiveRoleIdx(idx);
    setProgress(0);
    setIsRolePaused(true);
  };

  const handleScrollToRoi = (e) => {
    scrollToSection(e, 'roi-calculator');
  };

  return (
    <section
      id="overview"
      className="scroll-mt-24 relative pt-28 pb-16 sm:pt-32 sm:pb-20 lg:pt-36 lg:pb-24 overflow-hidden bg-[#ECEFF2] dark:bg-[#17191D] text-[#344454] dark:text-white transition-colors duration-300"
      style={{
        background: 'var(--hero-bg, radial-gradient(ellipse 90% 80% at 50% -10%, var(--hero-radial-1, #D8DFE6) 0%, var(--hero-radial-2, #ECEFF2) 55%, var(--hero-radial-3, #E2E7EC) 100%))'
      }}
    >
      <style>{`
        .dark #overview {
          --hero-bg: radial-gradient(ellipse 90% 80% at 50% -10%, #22262C 0%, #1C1F24 45%, #17191D 80%, #17191D 100%);
        }
      `}</style>

      {/* Subtle Background Dot-Grid & Soft Ambient Glow */}
      <div className="absolute inset-0 hero-dot-grid opacity-30 dark:opacity-35 pointer-events-none z-0 [mask-image:radial-gradient(ellipse_75%_65%_at_50%_30%,black_40%,transparent_100%)]" />
      <div className="absolute top-[-80px] left-1/2 -translate-x-1/2 w-full max-w-7xl h-[680px] pointer-events-none z-0 overflow-hidden">
        <div className="absolute top-[5%] right-[10%] w-[460px] h-[420px] bg-[#34B68A]/15 dark:bg-[#34B68A]/20 rounded-full blur-[130px] animate-ambient-glow" />
        <div className="absolute top-[20%] left-[6%] w-[360px] h-[360px] bg-[#8B9BB4]/25 dark:bg-[#34B68A]/10 rounded-full blur-[120px] animate-ambient-glow" style={{ animationDelay: '3.5s' }} />
      </div>

      {/* ── MAIN SPLIT HERO GRID ── */}
      <div className="relative z-10 max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12 items-center">
          {/* LEFT COLUMN: Editorial Headline & CTAs */}
          <div className="lg:col-span-6 text-center lg:text-left">
            {/* Eyebrow Pill */}
            <div
              className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-[#F6F8FA]/90 dark:bg-[#1C1F24]/90 border border-[#CBD3DC] dark:border-[#34B68A]/40 text-[#344454] dark:text-[#D8DFE6] text-[11px] font-semibold mb-5 shadow-sm backdrop-blur-md animate-hero-stagger"
              style={{ animationDelay: '0ms' }}
            >
              <span className="relative flex h-2 w-2">
                <span className="animate-radar-pulse absolute inline-flex h-full w-full rounded-full bg-[#34B68A] dark:bg-[#34B68A] opacity-80" />
                <span className="relative inline-flex rounded-full h-2 w-2 bg-[#34B68A] dark:bg-[#34B68A]" />
              </span>
              <span>Multi-Company Enterprise Cloud ERP</span>
              <span className="text-[#34B68A] dark:text-[#34B68A]">•</span>
              <span className="font-mono text-[10px] text-[#475768] dark:text-[#8B9BB4]">v2.4 GST Ready</span>
            </div>

            {/* Display Headline */}
            <h1
              className="text-4xl sm:text-5xl xl:text-[58px] font-display font-black tracking-tight text-[#344454] dark:text-white leading-[1.06] animate-hero-stagger"
              style={{ animationDelay: '70ms' }}
            >
              <span className="block text-[#344454] dark:text-[#F6F8FA]">Unify Your Business.</span>
              <span className="block mt-1 bg-gradient-to-r from-[#344454] via-[#34B68A] to-[#344454] dark:from-[#F6F8FA] dark:via-[#34B68A] dark:to-[#8B9BB4] bg-clip-text text-transparent animate-hero-gradient">
                Control Every Operation.
              </span>
            </h1>

            {/* Concise Value Proposition */}
            <p
              className="mt-4 sm:mt-5 text-sm sm:text-base text-[#475768] dark:text-[#D8DFE6] max-w-xl mx-auto lg:mx-0 font-normal leading-relaxed animate-hero-stagger"
              style={{ animationDelay: '140ms' }}
            >
              One unified enterprise platform for CRM, Sales, Procurement, Multi-Warehouse Inventory, Manufacturing, Double-Entry Accounting &amp; Indian GST, HR &amp; Payroll, Visual Automation, and Team Chat.
            </p>

            {/* Primary & Secondary CTAs */}
            <div
              className="mt-7 flex flex-col sm:flex-row items-center justify-center lg:justify-start gap-3 animate-hero-stagger"
              style={{ animationDelay: '200ms' }}
            >
              <Link
                to="/try-free"
                className="w-full sm:w-auto inline-flex items-center justify-center gap-2 px-7 h-12 rounded-xl bg-[#34B68A] text-[#17191D] text-sm font-bold hover:bg-[#34B68A] active:bg-[#2CA17A] transition-all duration-150 active:scale-[0.98] animate-cta-glow group shadow-md"
              >
                <Sparkles size={16} className="text-[#17191D]" />
                <span>Start 30-Day Free Trial</span>
                <ArrowRight size={16} className="group-hover:translate-x-1 transition-transform" />
              </Link>

              <a
                href="#roi-calculator"
                onClick={handleScrollToRoi}
                className="w-full sm:w-auto inline-flex items-center justify-center gap-2 px-6 h-12 rounded-xl bg-[#F6F8FA] dark:bg-white/5 text-[#344454] dark:text-[#F6F8FA] text-sm font-semibold border border-[#CBD3DC] dark:border-white/20 hover:bg-white dark:hover:bg-white/10 hover:border-[#34B68A]/50 transition-all cursor-pointer shadow-xs backdrop-blur-sm"
              >
                <Calculator size={16} className="text-[#34B68A] dark:text-[#34B68A]" />
                <span>Calculate Savings</span>
              </a>
            </div>

            {/* Compact Trust Strip */}
            <div
              className="mt-6 flex flex-wrap items-center justify-center lg:justify-start gap-x-5 gap-y-2 text-xs text-[#475768] dark:text-[#8B9BB4] font-medium animate-hero-stagger"
              style={{ animationDelay: '260ms' }}
            >
              <span className="flex items-center gap-1.5 text-[#344454] dark:text-[#D8DFE6]">
                <CheckCircle2 size={14} className="text-[#34B68A] dark:text-[#34B68A] shrink-0" /> All 11 modules unlocked
              </span>
              <span className="flex items-center gap-1.5 text-[#344454] dark:text-[#D8DFE6]">
                <Building2 size={14} className="text-[#34B68A] dark:text-[#34B68A] shrink-0" /> Up to 4 companies on trial
              </span>
              <span className="flex items-center gap-1.5 text-[#344454] dark:text-[#D8DFE6]">
                <ShieldCheck size={14} className="text-[#34B68A] dark:text-[#34B68A] shrink-0" /> No credit card required
              </span>
            </div>

            {/* Mini Architectural Stats Row */}
            <div
              className="mt-7 pt-6 border-t border-[#CBD3DC]/80 dark:border-[#343A43] grid grid-cols-3 gap-4 max-w-md mx-auto lg:mx-0 animate-hero-stagger"
              style={{ animationDelay: '300ms' }}
            >
              <div>
                <div className="text-xl sm:text-2xl font-display font-black text-[#344454] dark:text-white">11</div>
                <div className="text-[11px] font-medium text-[#6D7E8F] dark:text-[#8B9BB4]">Unified Modules</div>
              </div>
              <div>
                <div className="text-xl sm:text-2xl font-display font-black text-[#34B68A] dark:text-[#34B68A]">100%</div>
                <div className="text-[11px] font-medium text-[#6D7E8F] dark:text-[#8B9BB4]">GST &amp; GL Sync</div>
              </div>
              <div>
                <div className="text-xl sm:text-2xl font-display font-black text-[#344454] dark:text-white">4x</div>
                <div className="text-[11px] font-medium text-[#6D7E8F] dark:text-[#8B9BB4]">Trial Entities</div>
              </div>
            </div>
          </div>

          {/* RIGHT COLUMN: Interactive Live Bento Command Deck */}
          <div
            className="lg:col-span-6 animate-hero-stagger"
            style={{ animationDelay: '220ms' }}
          >
            <div className="rounded-3xl bg-[#F6F8FA]/95 dark:bg-[#22262C]/95 border border-[#CBD3DC] dark:border-[#343A43] p-5 sm:p-6 shadow-2xl dark:shadow-[0_24px_60px_rgba(0,0,0,0.55)] backdrop-blur-md space-y-4 relative overflow-hidden">
              {/* Top Auto-Advance Progress Line */}
              <div className="absolute top-0 left-0 right-0 h-1 bg-[#E2E7EC] dark:bg-[#292E35]">
                <div
                  className="h-full bg-gradient-to-r from-[#34B68A] to-[#34B68A] transition-all duration-75"
                  style={{ width: `${isRolePaused ? 100 : progress}%` }}
                />
              </div>

              {/* Role Perspective Switcher */}
              <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-[#CBD3DC]/80 dark:border-[#343A43] pt-1">
                <div className="flex flex-wrap items-center gap-1.5">
                  {HERO_ROLE_SPOTLIGHTS.map((item, idx) => {
                    const Icon = item.icon;
                    const isActive = idx === activeRoleIdx;
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => handleRoleSelect(idx)}
                        className={`inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl text-[11px] font-bold transition-all cursor-pointer ${
                          isActive
                            ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] shadow-xs'
                            : 'text-[#475768] dark:text-[#8B9BB4] hover:bg-[#E2E7EC] dark:hover:bg-[#292E35] hover:text-[#344454] dark:hover:text-white'
                        }`}
                      >
                        <Icon size={12} />
                        <span>{item.role}</span>
                      </button>
                    );
                  })}
                </div>

                <button
                  type="button"
                  onClick={() => setIsRolePaused(!isRolePaused)}
                  className="inline-flex items-center gap-1.5 text-[10px] font-mono text-[#34B68A] dark:text-[#34B68A] bg-[#D8DFE6]/70 dark:bg-[#292E35] px-2.5 py-1 rounded-lg font-semibold hover:bg-[#D8DFE6] dark:hover:bg-[#343A43] transition-colors cursor-pointer"
                  aria-label={isRolePaused ? 'Resume role rotation' : 'Pause role rotation'}
                >
                  <Activity size={11} className={!isRolePaused ? 'animate-pulse' : ''} />
                  <span>{isRolePaused ? 'Paused' : 'Live'}</span>
                  {isRolePaused ? <Play size={10} /> : <Pause size={10} />}
                </button>
              </div>

              {/* Active Role Spotlight Card */}
              <div key={activeSpotlight.id} className="space-y-4 animate-live-ticker">
                <div className="flex items-start gap-3">
                  <div className="w-10 h-10 rounded-2xl bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] flex items-center justify-center shrink-0 shadow-xs">
                    <SpotlightIcon size={20} />
                  </div>
                  <div>
                    <span className="text-[10px] font-mono font-bold uppercase tracking-wider text-[#34B68A] dark:text-[#34B68A]">
                      {activeSpotlight.badge}
                    </span>
                    <h2 className="text-sm sm:text-base font-bold text-[#344454] dark:text-white leading-snug mt-0.5">
                      {activeSpotlight.headline}
                    </h2>
                  </div>
                </div>

                {/* Live Metric Highlight + Animated Sparkline Bars */}
                <div className="grid grid-cols-12 gap-3">
                  <div className="col-span-7 p-3.5 rounded-2xl bg-[#E2E7EC] dark:bg-[#1C1F24] border border-[#CBD3DC] dark:border-[#343A43] flex flex-col justify-between">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-[10px] font-mono text-[#6D7E8F] dark:text-[#8B9BB4] uppercase truncate">
                        {activeSpotlight.metricLabel}
                      </span>
                      <span className="text-[10px] font-mono font-bold text-[#34B68A] dark:text-[#34B68A] shrink-0">
                        {activeSpotlight.delta}
                      </span>
                    </div>
                    <div className="text-lg sm:text-xl font-display font-black text-[#344454] dark:text-white mt-1">
                      {activeSpotlight.metricValue}
                    </div>
                  </div>

                  {/* Animated Mini Bar Telemetry */}
                  <div className="col-span-5 p-3.5 rounded-2xl bg-[#E2E7EC] dark:bg-[#1C1F24] border border-[#CBD3DC] dark:border-[#343A43] flex flex-col justify-between">
                    <div className="text-[10px] font-mono text-[#6D7E8F] dark:text-[#8B9BB4] uppercase flex items-center justify-between">
                      <span>Velocity</span>
                      <Layers size={11} className="text-[#34B68A] dark:text-[#34B68A]" />
                    </div>
                    <div className="h-7 flex items-end gap-1.5 pt-1">
                      {activeSpotlight.bars.map((heightPct, i) => (
                        <div
                          key={i}
                          className="flex-1 rounded-t bg-[#34B68A]/80 dark:bg-[#34B68A]/80 transition-all duration-500 ease-out"
                          style={{ height: `${heightPct}%` }}
                        />
                      ))}
                    </div>
                  </div>
                </div>

                {/* Capabilities Checklist */}
                <div className="grid grid-cols-2 gap-2">
                  {activeSpotlight.highlights.map((h) => (
                    <div
                      key={h}
                      className="flex items-center gap-1.5 px-2.5 py-2 rounded-xl bg-white/75 dark:bg-[#292E35]/80 border border-[#CBD3DC]/80 dark:border-[#343A43] text-[11px] font-medium text-[#344454] dark:text-[#E5E7EB]"
                    >
                      <CheckCircle2 size={12} className="text-[#34B68A] dark:text-[#34B68A] shrink-0" />
                      <span className="truncate">{h}</span>
                    </div>
                  ))}
                </div>
              </div>

              {/* Quick-Jump Module Pills inside Bento */}
              <div className="pt-3 border-t border-[#CBD3DC]/80 dark:border-[#343A43] flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap gap-1.5">
                  {HERO_PILLS.slice(0, 5).map((pill) => {
                    const Icon = pill.icon;
                    return (
                      <button
                        key={pill.id}
                        type="button"
                        onClick={(e) => {
                          if (typeof onSelectModule === 'function') {
                            onSelectModule(pill.id);
                          }
                          scrollToSection(e, 'modules');
                        }}
                        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-[#E2E7EC] dark:bg-[#292E35] text-[10px] font-semibold text-[#344454] dark:text-[#D8DFE6] hover:bg-[#344454] hover:text-white dark:hover:bg-[#34B68A] dark:hover:text-[#17191D] transition-colors cursor-pointer"
                      >
                        <Icon size={10} />
                        <span>{pill.label}</span>
                      </button>
                    );
                  })}
                </div>
                <a
                  href="#modules"
                  onClick={(e) => scrollToSection(e, 'modules')}
                  className="inline-flex items-center gap-1 text-[11px] font-bold text-[#34B68A] dark:text-[#34B68A] hover:underline cursor-pointer"
                >
                  <span>All 11 Modules</span>
                  <ArrowRight size={12} />
                </a>
              </div>
            </div>
          </div>
        </div>

        {/* ── INTERACTIVE LIVE WORKSPACE PREVIEW BAND ── */}
        <div
          className="mt-12 sm:mt-14 animate-hero-stagger"
          style={{ animationDelay: '340ms' }}
        >
          <div className="animate-float-gentle">
            {children}
          </div>
        </div>
      </div>
    </section>
  );
}
