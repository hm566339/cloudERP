import React, { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Sparkles, ArrowRight, Menu, X, LogIn } from 'lucide-react';
import MarkLogo from '../../../components/common/MarkLogo';
import ThemeToggle from '../../../components/common/ThemeToggle';
import { scrollToSection } from './landingData';
import LandingSignInModal from './LandingSignInModal';

export default function LandingNavbar({ isAuthenticated, onOpenSignIn }) {
  const navigate = useNavigate();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [isScrolled, setIsScrolled] = useState(false);
  const [scrollProgress, setScrollProgress] = useState(0);
  const [activeSection, setActiveSection] = useState('overview');
  const [signInModalOpen, setSignInModalOpen] = useState(false);

  const handleOpenSignIn = () => {
    if (typeof onOpenSignIn === 'function') {
      onOpenSignIn();
    } else {
      setSignInModalOpen(true);
    }
  };

  useEffect(() => {
    const sectionIds = ['overview', 'modules', 'workflows', 'security', 'roi-calculator', 'pricing'];
    const handleScroll = () => {
      const y = window.scrollY;
      setIsScrolled(y > 20);
      const docHeight = document.documentElement.scrollHeight - window.innerHeight;
      setScrollProgress(docHeight > 0 ? Math.min(1, Math.max(0, y / docHeight)) : 0);

      let current = 'overview';
      for (const id of sectionIds) {
        const el = document.getElementById(id);
        if (el) {
          const rect = el.getBoundingClientRect();
          if (rect.top <= 160) {
            current = id;
          }
        }
      }
      setActiveSection(current);
    };
    window.addEventListener('scroll', handleScroll, { passive: true });
    handleScroll();
    return () => window.removeEventListener('scroll', handleScroll);
  }, []);

  // Prevent background scroll when mobile menu is open
  useEffect(() => {
    if (mobileMenuOpen) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = '';
    }
    return () => {
      document.body.style.overflow = '';
    };
  }, [mobileMenuOpen]);

  const handleNavClick = (e, targetId) => {
    scrollToSection(e, targetId);
    setMobileMenuOpen(false);
  };

  return (
    <>
      <div className="fixed top-0 left-0 right-0 z-40 w-full transition-all duration-200">
        {/* Top Announcement Bar with Emerald Accents */}
        <div
          className={`bg-[#344454] dark:bg-[#17191D] text-[#F6F8FA] text-xs px-3 sm:px-4 text-center font-medium border-b border-[#283542] dark:border-[#343A43] flex items-center justify-center gap-1.5 sm:gap-2 transition-all duration-300 overflow-hidden ${
            isScrolled ? 'max-h-0 py-0 opacity-0 pointer-events-none' : 'max-h-12 py-2 opacity-100'
          }`}
        >
          <span className="inline-flex items-center gap-1 bg-[#34B68A]/25 text-[#8B9BB4] dark:text-[#34B68A] border border-[#34B68A]/30 px-2.5 py-0.5 rounded-full font-bold text-[9px] sm:text-[10px] uppercase tracking-wide shrink-0">
            <Sparkles size={11} className="text-[#34B68A]" /> 30-Day Free Trial
          </span>
          <span className="text-[#D8DFE6] truncate text-[11px] sm:text-xs">
            Unified accounting, sales, procurement, and multi-warehouse inventory. No credit card required.
          </span>
          <Link
            to="/try-free"
            className="text-[#34B68A] hover:text-white underline font-semibold text-[11px] sm:text-xs shrink-0 ml-1 transition-colors"
          >
            Start Trial &rarr;
          </Link>
        </div>

        {/* Main Navbar: Smooth Floating Glassmorphic Dock on Scroll */}
        <div className={isScrolled ? 'px-3 sm:px-6 lg:px-8 pt-2 transition-all duration-300' : 'transition-all duration-300'}>
        <header
          className={`relative transition-all duration-300 ${
            isScrolled
              ? 'max-w-7xl mx-auto rounded-2xl bg-[#F6F8FA]/95 dark:bg-[#1C1F24]/95 backdrop-blur-xl shadow-xl border border-[#CBD3DC] dark:border-[#343A43]'
              : 'w-full bg-[#F6F8FA]/85 dark:bg-[#17191D]/85 backdrop-blur-md border-b border-[#CBD3DC]/80 dark:border-[#343A43]/70'
          }`}
        >
          <div className="max-w-7xl mx-auto px-4 sm:px-6 h-15 py-2.5 flex items-center justify-between">
            {/* LEFT: Mark2 ERP Logo */}
            <Link to="/" className="flex items-center gap-2.5 sm:gap-3 shrink-0">
              <MarkLogo
                variant="auto"
                alt="Mark2 ERP Logo"
                className="h-8 sm:h-9 w-auto object-contain"
              />
              <div className="flex flex-col">
                <span className="font-bold text-xs sm:text-sm text-[#344454] dark:text-[#F6F8FA] tracking-tight leading-none">
                  Mark2 ERP
                </span>
                <span className="text-[9px] sm:text-[10px] text-[#34B68A] dark:text-[#34B68A] font-medium">Enterprise Cloud</span>
              </div>
            </Link>

            {/* CENTER: Pill-Grouped Navigation Links with Active Dot */}
            <nav className="hidden lg:flex items-center gap-1 p-1 rounded-2xl bg-[#E2E7EC]/75 dark:bg-[#22262C]/90 border border-[#CBD3DC]/80 dark:border-[#343A43] text-xs font-semibold text-[#475768] dark:text-[#8B9BB4]">
              {[
                { id: 'overview', label: 'Overview' },
                { id: 'modules', label: 'Modules' },
                { id: 'workflows', label: 'Workflows' },
                { id: 'security', label: 'Security' },
                { id: 'roi-calculator', label: 'ROI' },
                { id: 'pricing', label: 'Pricing' },
              ].map((item) => {
                const isActive = activeSection === item.id;
                return (
                  <a
                    key={item.id}
                    href={`#${item.id}`}
                    onClick={(e) => handleNavClick(e, item.id)}
                    className={`inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl transition-all duration-200 cursor-pointer ${
                      isActive
                        ? 'bg-[#F6F8FA] dark:bg-[#292E35] text-[#344454] dark:text-[#E5E7EB] font-bold shadow-xs border border-[#CBD3DC]/70 dark:border-[#343A43]'
                        : 'hover:text-[#344454] dark:hover:text-[#E5E7EB] hover:bg-[#F6F8FA]/50 dark:hover:bg-[#292E35]/50 border border-transparent'
                    }`}
                  >
                    {isActive && (
                      <span className="w-1.5 h-1.5 rounded-full bg-[#34B68A] shrink-0" />
                    )}
                    <span>{item.label}</span>
                  </a>
                );
              })}
            </nav>

            {/* RIGHT: Action Buttons */}
            <div className="hidden sm:flex items-center gap-2">
              <ThemeToggle size="sm" />

              {isAuthenticated ? (
                <button
                  type="button"
                  onClick={() => navigate('/company-select')}
                  className="inline-flex items-center gap-2 px-4 h-9 rounded-xl bg-[#34B68A] hover:bg-[#2CA17A] text-[#17191D] text-xs font-bold active:scale-[0.98] transition-all shadow-sm"
                >
                  <span>Go to Workspace</span>
                  <ArrowRight size={14} />
                </button>
              ) : (
                <>
                  <button
                    type="button"
                    onClick={handleOpenSignIn}
                    className="inline-flex items-center gap-1.5 px-3.5 h-9 rounded-xl text-[#344454] dark:text-[#E5E7EB] hover:bg-[#E2E7EC] dark:hover:bg-[#292E35] text-xs font-semibold border border-[#CBD3DC] dark:border-[#343A43] transition-colors cursor-pointer"
                  >
                    <LogIn size={14} className="text-[#34B68A]" />
                    <span>Sign In</span>
                  </button>

                  <Link
                    to="/try-free"
                    className="inline-flex items-center gap-1.5 px-4 h-9 rounded-xl bg-[#34B68A] hover:bg-[#2CA17A] text-[#17191D] text-xs font-bold transition-all duration-150 active:scale-[0.98] shadow-sm group"
                  >
                    <span>Start Free Trial</span>
                    <ArrowRight size={14} className="group-hover:translate-x-0.5 transition-transform" />
                  </Link>
                </>
              )}
            </div>

            {/* Mobile Menu Toggle Button */}
            <div className="lg:hidden flex items-center gap-1.5">
              <ThemeToggle size="sm" />
              {!isAuthenticated && (
                <button
                  type="button"
                  onClick={handleOpenSignIn}
                  className="px-3 py-1.5 rounded-lg text-xs font-semibold text-[#344454] dark:text-[#F6F8FA] bg-[#F6F8FA] dark:bg-white/10 border border-[#CBD3DC] dark:border-white/20"
                >
                  Sign In
                </button>
              )}
              <button
                type="button"
                onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
                className="w-10 h-10 flex items-center justify-center rounded-xl text-[#344454] dark:text-white hover:bg-[#E2E7EC] dark:hover:bg-white/10 transition-colors"
                aria-label="Toggle Navigation Menu"
                aria-expanded={mobileMenuOpen}
              >
                {mobileMenuOpen ? <X size={20} /> : <Menu size={20} />}
              </button>
            </div>
          </div>

          {/* Subtle Scroll Progress Bar */}
          <div className={`h-[2px] w-full bg-transparent overflow-hidden ${isScrolled ? 'rounded-b-2xl' : ''}`}>
            <div
              className="h-full bg-gradient-to-r from-[#34B68A] via-[#34B68A] to-[#34B68A] origin-left transition-transform duration-100 ease-out"
              style={{ transform: `scaleX(${scrollProgress})` }}
            />
          </div>

          {/* Mobile Drawer */}
          {mobileMenuOpen && (
            <div
              className="lg:hidden fixed inset-x-0 top-[64px] bottom-0 bg-black/60 backdrop-blur-sm z-40"
              onClick={() => setMobileMenuOpen(false)}
            >
              <div
                className="bg-[#F6F8FA] dark:bg-[#17191D] border-b border-[#CBD3DC] dark:border-[#343A43] px-5 pt-4 pb-8 space-y-4 shadow-2xl text-[#344454] dark:text-white"
                onClick={(e) => e.stopPropagation()}
              >
                <div className="space-y-1">
                  <a
                    href="#overview"
                    onClick={(e) => handleNavClick(e, 'overview')}
                    className="flex items-center justify-between py-2.5 px-3 rounded-lg text-sm font-semibold text-[#344454] dark:text-[#D8DFE6] hover:bg-[#E2E7EC] dark:hover:bg-white/10 transition-colors cursor-pointer"
                  >
                    <span>Overview</span>
                    <ArrowRight size={14} className="text-[#34B68A] dark:text-[#34B68A]" />
                  </a>
                  <a
                    href="#modules"
                    onClick={(e) => handleNavClick(e, 'modules')}
                    className="flex items-center justify-between py-2.5 px-3 rounded-lg text-sm font-semibold text-[#344454] dark:text-[#D8DFE6] hover:bg-[#E2E7EC] dark:hover:bg-white/10 transition-colors cursor-pointer"
                  >
                    <span>Modules & Features</span>
                    <ArrowRight size={14} className="text-[#34B68A] dark:text-[#34B68A]" />
                  </a>
                  <a
                    href="#workflows"
                    onClick={(e) => handleNavClick(e, 'workflows')}
                    className="flex items-center justify-between py-2.5 px-3 rounded-lg text-sm font-semibold text-[#344454] dark:text-[#D8DFE6] hover:bg-[#E2E7EC] dark:hover:bg-white/10 transition-colors cursor-pointer"
                  >
                    <span>Approval Workflows</span>
                    <ArrowRight size={14} className="text-[#34B68A] dark:text-[#34B68A]" />
                  </a>
                  <a
                    href="#security"
                    onClick={(e) => handleNavClick(e, 'security')}
                    className="flex items-center justify-between py-2.5 px-3 rounded-lg text-sm font-semibold text-[#344454] dark:text-[#D8DFE6] hover:bg-[#E2E7EC] dark:hover:bg-white/10 transition-colors cursor-pointer"
                  >
                    <span>Multi-Company Architecture</span>
                    <ArrowRight size={14} className="text-[#34B68A] dark:text-[#34B68A]" />
                  </a>
                  <a
                    href="#roi-calculator"
                    onClick={(e) => handleNavClick(e, 'roi-calculator')}
                    className="flex items-center justify-between py-2.5 px-3 rounded-lg text-sm font-semibold text-[#344454] dark:text-[#D8DFE6] hover:bg-[#E2E7EC] dark:hover:bg-white/10 transition-colors cursor-pointer"
                  >
                    <span>ROI Calculator</span>
                    <ArrowRight size={14} className="text-[#34B68A] dark:text-[#34B68A]" />
                  </a>
                  <a
                    href="#pricing"
                    onClick={(e) => handleNavClick(e, 'pricing')}
                    className="flex items-center justify-between py-2.5 px-3 rounded-lg text-sm font-semibold text-[#344454] dark:text-[#D8DFE6] hover:bg-[#E2E7EC] dark:hover:bg-white/10 transition-colors cursor-pointer"
                  >
                    <span>Pricing Plans</span>
                    <ArrowRight size={14} className="text-[#34B68A] dark:text-[#34B68A]" />
                  </a>
                </div>

                <div className="pt-3 border-t border-[#CBD3DC] dark:border-[#343A43] space-y-2">
                  <Link
                    to="/try-free"
                    onClick={() => setMobileMenuOpen(false)}
                    className="w-full flex items-center justify-center gap-2 py-3 px-4 rounded-xl bg-[#34B68A] text-[#17191D] text-xs font-bold hover:bg-[#34B68A] transition-colors shadow-md"
                  >
                    <span>Start 30-Day Free Trial</span>
                    <ArrowRight size={14} />
                  </Link>
                  <button
                    type="button"
                    onClick={() => {
                      setMobileMenuOpen(false);
                      handleOpenSignIn();
                    }}
                    className="w-full flex items-center justify-center gap-2 py-2.5 px-4 rounded-xl border border-[#CBD3DC] dark:border-white/20 text-[#344454] dark:text-[#F6F8FA] text-xs font-semibold hover:bg-[#E2E7EC] dark:hover:bg-white/10 transition-colors"
                  >
                    <LogIn size={14} className="text-[#34B68A] dark:text-[#34B68A]" />
                    <span>Sign In to Your Workspace</span>
                  </button>
                </div>
              </div>
            </div>
          )}
        </header>
        </div>
      </div>

      {/* Sign In Modal */}
      <LandingSignInModal
        isOpen={signInModalOpen}
        onClose={() => setSignInModalOpen(false)}
      />
    </>
  );
}
