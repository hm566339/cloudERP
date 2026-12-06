import React, { useState, useEffect } from 'react';
import { BUSINESS_PIPELINES, checkPrefersReducedMotion, scrollToSection } from './landingData';
import { GitBranch, CheckCircle2, ArrowRight, Play, Pause } from 'lucide-react';
import { Link } from 'react-router-dom';
import RevealOnScroll from './RevealOnScroll';

const PIPELINE_MODULE_MAP = {
  o2c: 'sales',
  p2p: 'purchase',
  mfg: 'manufacturing',
};

export default function LandingWorkflows({ onSelectModule }) {
  const [activePipeline, setActivePipeline] = useState(0);
  const [selectedStepIndex, setSelectedStepIndex] = useState(0);
  const [isAutoPlaying, setIsAutoPlaying] = useState(true);
  const [stepProgress, setStepProgress] = useState(0);

  const currentPipeline = BUSINESS_PIPELINES[activePipeline] || BUSINESS_PIPELINES[0];
  const activeStep = currentPipeline.steps[selectedStepIndex] || currentPipeline.steps[0];
  const StepIcon = activeStep.icon;

  // Auto-advance lifecycle simulation (4.5s per phase)
  useEffect(() => {
    if (!isAutoPlaying) return;

    const intervalTime = 4500;
    const stepInterval = 50;
    const progressDelta = (stepInterval / intervalTime) * 100;

    const interval = setInterval(() => {
      setStepProgress((prev) => {
        if (prev >= 100) {
          setSelectedStepIndex((curr) => (curr + 1) % currentPipeline.steps.length);
          return 0;
        }
        return prev + progressDelta;
      });
    }, stepInterval);

    return () => clearInterval(interval);
  }, [isAutoPlaying, currentPipeline.steps.length]);

  const handlePipelineSwitch = (idx) => {
    setActivePipeline(idx);
    setSelectedStepIndex(0);
    setStepProgress(0);
  };

  const handleStepClick = (idx) => {
    setSelectedStepIndex(idx);
    setStepProgress(0);
    // Pause briefly for 10 seconds if user interacts manually
    setIsAutoPlaying(false);
    setTimeout(() => {
      setIsAutoPlaying(true);
    }, 10000);
  };

  return (
    <section
      id="workflows"
      className="scroll-mt-24 py-20 sm:py-28 bg-[#344454] dark:bg-[#17191D] text-white relative overflow-hidden border-t border-[#283542] dark:border-[#343A43] transition-colors duration-300"
    >
      {/* Background ambient lighting with soft breathing motion */}
      <div className="absolute top-0 right-1/4 w-96 h-96 bg-[#8B9BB4]/15 dark:bg-[#34B68A]/15 rounded-full blur-[140px] pointer-events-none animate-ambient-glow" />
      <div className="absolute bottom-0 left-1/4 w-96 h-96 bg-[#D8DFE6]/10 dark:bg-[#34B68A]/10 rounded-full blur-[140px] pointer-events-none animate-ambient-glow" style={{ animationDelay: '4s' }} />

      <div className="relative z-10 max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        {/* Section Header */}
        <div className="text-center max-w-3xl mx-auto mb-14">
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#475768] dark:bg-[#22262C] border border-[#8B9BB4]/30 dark:border-[#34B68A]/30 text-[#D8DFE6] dark:text-[#8B9BB4] text-xs font-semibold mb-3">
            <GitBranch size={13} className="text-[#8B9BB4] dark:text-[#34B68A]" />
            <span>End-to-End Enterprise Automation</span>
          </div>
          <h2 className="text-3xl sm:text-4xl lg:text-5xl font-display font-black tracking-tight text-white">
            Connected Pipelines with Built-in Governance
          </h2>
          <p className="mt-4 text-sm sm:text-base text-[#ECEFF2] dark:text-[#8B9BB4] leading-relaxed">
            Eliminate double data-entry and operational blindspots. Documents flow seamlessly across sales,
            inventory, procurement, and accounting with immutable audit trails.
          </p>
        </div>

        {/* Pipeline Tab Switcher */}
        <div className="flex justify-center mb-10">
          <div className="inline-flex p-1.5 rounded-2xl bg-[#283542] dark:bg-[#1C1F24] border border-[#475768] dark:border-[#343A43] shadow-inner">
            {BUSINESS_PIPELINES.map((pipe, idx) => (
              <button
                key={pipe.id || pipe.title}
                type="button"
                onClick={() => handlePipelineSwitch(idx)}
                className={`px-4 sm:px-6 py-2.5 rounded-xl text-xs sm:text-sm font-semibold transition-all duration-150 ${
                  activePipeline === idx
                    ? 'bg-[#8B9BB4] dark:bg-[#34B68A] text-[#344454] dark:text-[#17191D] shadow-md font-bold'
                    : 'text-[#D8DFE6] dark:text-[#8B9BB4] hover:text-white hover:bg-[#475768]/50 dark:hover:bg-[#292E35]'
                }`}
              >
                {pipe.title}
              </button>
            ))}
          </div>
        </div>

        {/* Pipeline Flow Visualizer Card */}
        <RevealOnScroll>
        <div className="bg-[#283542]/95 dark:bg-[#22262C]/95 rounded-3xl border border-[#475768] dark:border-[#343A43] p-6 sm:p-10 shadow-2xl backdrop-blur-sm">
          <div className="mb-8 flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-[#475768] dark:border-[#343A43] pb-4">
            <div>
              <h3 className="text-lg sm:text-xl font-bold text-white flex items-center gap-2">
                <span className="w-2.5 h-2.5 rounded-full bg-[#8B9BB4] dark:bg-[#34B68A]" />
                {currentPipeline.title}
              </h3>
              <p className="text-xs text-[#D8DFE6] dark:text-[#8B9BB4] mt-1">{currentPipeline.description}</p>
            </div>

            <div className="flex items-center gap-2.5 shrink-0">
              {/* Simulation status pill */}
              <div className="inline-flex items-center gap-2 text-xs font-mono text-[#8B9BB4] dark:text-[#34B68A] bg-[#344454] dark:bg-[#292E35] border border-[#8B9BB4]/40 dark:border-[#34B68A]/40 px-3 py-1.5 rounded-xl shadow-xs whitespace-nowrap">
                <span className="relative flex h-2 w-2 shrink-0">
                  <span className="animate-radar-pulse absolute inline-flex h-full w-full rounded-full bg-[#8B9BB4] dark:bg-[#34B68A] opacity-80" />
                  <span className="relative inline-flex rounded-full h-2 w-2 bg-[#8B9BB4] dark:bg-[#34B68A]" />
                </span>
                <span>{isAutoPlaying ? 'Simulation Live' : 'Simulation Paused'}</span>
                <button
                  type="button"
                  onClick={() => setIsAutoPlaying(!isAutoPlaying)}
                  className="ml-1 text-[#D8DFE6] dark:text-[#8B9BB4] hover:text-white cursor-pointer"
                  aria-label={isAutoPlaying ? 'Pause workflow simulation' : 'Play workflow simulation'}
                >
                  {isAutoPlaying ? <Pause size={12} /> : <Play size={12} />}
                </button>
              </div>

              <span className="hidden sm:inline-flex items-center gap-1.5 text-xs font-mono text-[#D8DFE6] dark:text-[#8B9BB4] bg-[#344454] dark:bg-[#292E35] border border-[#475768] dark:border-[#343A43] px-3 py-1.5 rounded-xl whitespace-nowrap">
                <CheckCircle2 size={13} className="text-[#8B9BB4] dark:text-[#34B68A] shrink-0" />
                <span>Auto-Ledger Sync</span>
              </span>
            </div>
          </div>

          {/* Connected SVG Flow Line between Pipeline Steps (Desktop View) */}
          <div className="hidden md:block relative mb-3">
            <svg className="w-full h-8 overflow-visible" viewBox="0 0 1000 32">
              <defs>
                <linearGradient id="streamGrad" x1="0" y1="0" x2="1" y2="0">
                  <stop offset="0%" stopColor="#475768" />
                  <stop offset="50%" stopColor="#34B68A" />
                  <stop offset="100%" stopColor="#475768" />
                </linearGradient>
              </defs>

              {/* Background connector track */}
              <line x1="80" y1="16" x2="920" y2="16" stroke="#343A43" strokeWidth="2.5" />

              {/* Animated streaming dashes flow line */}
              <line
                x1="80"
                y1="16"
                x2="920"
                y2="16"
                stroke="url(#streamGrad)"
                strokeWidth="2.5"
                className="animate-stream-dashes"
              />

              {/* Step Node Anchors */}
              {[100, 300, 500, 700, 900].map((cx, idx) => (
                <circle
                  key={cx}
                  cx={cx}
                  cy="16"
                  r="4"
                  fill={idx <= selectedStepIndex ? '#34B68A' : '#475768'}
                  className="transition-colors duration-300"
                />
              ))}

              {/* Dynamic traveling pulse point aligned to selected phase */}
              <circle
                cx={100 + selectedStepIndex * 200}
                cy="16"
                r="6"
                fill="#34B68A"
                className="transition-all duration-500 ease-out"
              />
              <circle
                cx={100 + selectedStepIndex * 200}
                cy="16"
                r="12"
                fill="none"
                stroke="#34B68A"
                strokeWidth="2"
                opacity="0.5"
                className="animate-ping"
              />
            </svg>
          </div>

          {/* Interactive 5-Step Pipeline Grid */}
          <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-5 gap-3.5 mb-8">
            {currentPipeline.steps.map((step, idx) => {
              const Icon = step.icon;
              const isSelected = selectedStepIndex === idx;

              return (
                <button
                  key={step.name}
                  type="button"
                  onClick={() => handleStepClick(idx)}
                  className={`text-left p-4 rounded-2xl border transition-all duration-200 flex flex-col justify-between cursor-pointer relative overflow-hidden ${
                    isSelected
                      ? 'bg-[#475768] dark:bg-[#292E35] border-[#8B9BB4] dark:border-[#34B68A] shadow-xl ring-2 ring-[#8B9BB4]/50 dark:ring-[#34B68A]/50 scale-[1.03]'
                      : 'bg-[#344454] dark:bg-[#22262C] border-[#475768] dark:border-[#343A43] hover:border-[#8B9BB4]/60 dark:hover:border-[#34B68A]/60 hover:bg-[#34442E] dark:hover:bg-[#1B261D]'
                  }`}
                >
                  {/* Subtle top progress bar if currently active */}
                  {isSelected && isAutoPlaying && (
                    <div
                      className="absolute top-0 left-0 h-1 bg-[#8B9BB4] dark:bg-[#34B68A] transition-all duration-75"
                      style={{ width: `${stepProgress}%` }}
                    />
                  )}

                  <div>
                    <div className="flex items-center justify-between mb-3">
                      <div className={`w-8 h-8 rounded-xl flex items-center justify-center border transition-transform ${
                        isSelected
                          ? 'bg-[#8B9BB4] dark:bg-[#34B68A] text-[#344454] dark:text-[#17191D] border-[#8B9BB4] dark:border-[#34B68A] scale-110'
                          : 'bg-[#475768] dark:bg-[#292E35] text-[#8B9BB4] dark:text-[#34B68A] border-[#8B9BB4]/30 dark:border-[#34B68A]/30'
                      }`}>
                        <Icon size={16} />
                      </div>
                      <span className="font-mono text-xs font-bold text-[#8B9BB4] dark:text-[#34B68A]">
                        0{idx + 1}
                      </span>
                    </div>

                    <h4 className="text-sm font-bold text-white mb-1">
                      {step.name}
                    </h4>
                    <span className="text-[10px] font-mono text-[#D8DFE6] dark:text-[#8B9BB4] block">
                      Code: {step.code}
                    </span>
                  </div>

                  <div className="mt-3 pt-2.5 border-t border-[#475768]/80 dark:border-[#343A43] flex items-center justify-between text-[10px] font-mono">
                    <span className="text-[#8B9BB4] dark:text-[#34B68A] font-semibold">{step.metric}</span>
                    <span className={`text-[#D8DFE6] dark:text-[#8B9BB4] transition-transform ${isSelected ? 'translate-x-1 text-[#8B9BB4] dark:text-[#34B68A]' : ''}`}>
                      &rarr;
                    </span>
                  </div>
                </button>
              );
            })}
          </div>

          {/* Active Step Deep-Dive Inspector */}
          <div key={`${currentPipeline.id}-${activeStep.code}`} className="p-5 sm:p-6 rounded-2xl bg-[#344454] dark:bg-[#22262C] border border-[#475768] dark:border-[#343A43] flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 animate-live-ticker">
            <div className="flex items-start gap-4">
              <div className="w-11 h-11 rounded-2xl bg-[#475768] dark:bg-[#292E35] text-[#8B9BB4] dark:text-[#34B68A] flex items-center justify-center shrink-0 border border-[#8B9BB4]/40 dark:border-[#34B68A]/40 shadow-xs">
                <StepIcon size={22} />
              </div>
              <div>
                <div className="flex items-center gap-2 mb-1">
                  <span className="text-xs font-mono font-bold text-[#8B9BB4] dark:text-[#34B68A]">
                    Phase 0{selectedStepIndex + 1} &bull; {activeStep.code}
                  </span>
                  <span className="px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-[#475768] dark:bg-[#292E35] text-[#D8DFE6] dark:text-[#E5E7EB] border border-[#8B9BB4]/30 dark:border-[#34B68A]/30">
                    Automated Step
                  </span>
                  <span className="px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-[#283542] dark:bg-[#22262C] text-[#8B9BB4] dark:text-[#34B68A] border border-[#8B9BB4]/20 dark:border-[#34B68A]/20">
                    Audited
                  </span>
                </div>
                <h4 className="text-base font-bold text-white mb-1">
                  {activeStep.name}: {activeStep.metric}
                </h4>
                <p className="text-xs text-[#D8DFE6] dark:text-[#8B9BB4] leading-relaxed max-w-2xl">
                  {activeStep.detail} All financial allocations update the central ledger automatically upon confirmation, ensuring zero data discrepancies.
                </p>
              </div>
            </div>

            <div className="flex items-center gap-2.5 shrink-0">
              <button
                type="button"
                onClick={(e) => {
                  const targetMod = PIPELINE_MODULE_MAP[currentPipeline.id] || 'workflows';
                  if (typeof onSelectModule === 'function') onSelectModule(targetMod);
                  scrollToSection(e, 'modules');
                }}
                className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-[#475768] dark:bg-[#292E35] text-[#D8DFE6] dark:text-[#34B68A] border border-[#8B9BB4]/30 dark:border-[#34B68A]/30 text-xs font-bold hover:bg-[#495F40] dark:hover:bg-[#343A43] transition-colors cursor-pointer"
              >
                <span>Inspect Module</span>
              </button>
              <Link
                to="/try-free"
                className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-xl bg-[#8B9BB4] dark:bg-[#34B68A] text-[#344454] dark:text-[#17191D] text-xs font-bold hover:bg-[#B8C896] dark:hover:bg-[#34B68A] transition-colors shadow-xs"
              >
                <span>Test This Pipeline</span>
                <ArrowRight size={14} />
              </Link>
            </div>
          </div>
        </div>
        </RevealOnScroll>
      </div>
    </section>
  );
}
