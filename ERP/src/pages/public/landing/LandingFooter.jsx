import React from 'react';
import { Link } from 'react-router-dom';
import MarkLogo from '../../../components/common/MarkLogo';
import { scrollToSection } from './landingData';

export default function LandingFooter({ onOpenSignIn, onSelectModule }) {
  const handleNavClick = (e, targetId, moduleId = null) => {
    if (moduleId && typeof onSelectModule === 'function') {
      onSelectModule(moduleId);
    }
    scrollToSection(e, targetId);
  };

  return (
    <footer className="border-t border-[#CBD3DC] dark:border-[#343A43] bg-[#D8DFE6] dark:bg-[#17191D] pt-14 pb-12 text-xs text-[#475768] dark:text-[#8B9BB4] transition-colors duration-300">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-5 gap-8 pb-12 border-b border-[#CBD3DC] dark:border-[#343A43]">
          {/* Col 1: Brand Info */}
          <div className="lg:col-span-2 space-y-3.5">
            <Link to="/" className="flex items-center gap-2.5">
              <MarkLogo
                variant="dark"
                alt="Mark2 ERP Logo"
                className="h-8 w-auto object-contain dark:brightness-125"
              />
              <div className="flex flex-col">
                <span className="font-bold text-sm text-[#344454] dark:text-white tracking-tight leading-none">
                  Mark2 ERP
                </span>
                <span className="text-[10px] text-[#475768] dark:text-[#8B9BB4] font-medium">Enterprise Cloud</span>
              </div>
            </Link>
            <p className="text-xs text-[#475768] dark:text-[#8B9BB4] max-w-sm leading-relaxed">
              Unified multi-tenant cloud ERP connecting double-entry accounting, order-to-cash,
              procure-to-pay, multi-warehouse inventory, and statutory Indian GST compliance.
            </p>
            <div className="text-[11px] text-[#344454] dark:text-[#34B68A] font-mono">
              Designed & Engineered in India &bull; ISO-Ready Architecture
            </div>
          </div>

          {/* Col 2: ERP Capabilities */}
          <div>
            <h4 className="font-bold text-[#344454] dark:text-[#E5E7EB] text-xs uppercase tracking-wider mb-3">
              Platform Modules
            </h4>
            <ul className="space-y-2">
              <li>
                <a href="#modules" onClick={(e) => handleNavClick(e, 'modules', 'crm')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Sales &amp; CRM
                </a>
              </li>
              <li>
                <a href="#modules" onClick={(e) => handleNavClick(e, 'modules', 'finance')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Finance, GST &amp; Reports
                </a>
              </li>
              <li>
                <a href="#modules" onClick={(e) => handleNavClick(e, 'modules', 'purchase')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Procure-to-Pay (PO/GRN)
                </a>
              </li>
              <li>
                <a href="#modules" onClick={(e) => handleNavClick(e, 'modules', 'manufacturing')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Inventory &amp; Manufacturing
                </a>
              </li>
              <li>
                <a href="#modules" onClick={(e) => handleNavClick(e, 'modules', 'hr')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  HR, Payroll &amp; Team Chat
                </a>
              </li>
            </ul>
          </div>

          {/* Col 3: Architecture & Security */}
          <div>
            <h4 className="font-bold text-[#344454] dark:text-[#E5E7EB] text-xs uppercase tracking-wider mb-3">
              Governance & Tools
            </h4>
            <ul className="space-y-2">
              <li>
                <a href="#workflows" onClick={(e) => handleNavClick(e, 'workflows')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Approval Workflows
                </a>
              </li>
              <li>
                <a href="#security" onClick={(e) => handleNavClick(e, 'security')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Multi-Company Hierarchy
                </a>
              </li>
              <li>
                <a href="#security" onClick={(e) => handleNavClick(e, 'security')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Tenant Data Isolation
                </a>
              </li>
              <li>
                <a href="#roi-calculator" onClick={(e) => handleNavClick(e, 'roi-calculator')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  ROI Savings Calculator
                </a>
              </li>
              <li>
                <a href="#industries" onClick={(e) => handleNavClick(e, 'industries')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Industry Workflows
                </a>
              </li>
            </ul>
          </div>

          {/* Col 4: Portals & Access */}
          <div>
            <h4 className="font-bold text-[#344454] dark:text-[#E5E7EB] text-xs uppercase tracking-wider mb-3">
              Access & Evaluation
            </h4>
            <ul className="space-y-2">
              <li>
                <Link to="/try-free" className="font-semibold text-[#344454] dark:text-[#34B68A] hover:underline">
                  Start 30-Day Free Trial
                </Link>
              </li>
              <li>
                <a href="#pricing" onClick={(e) => handleNavClick(e, 'pricing')} className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  SaaS Pricing Plans
                </a>
              </li>
              {onOpenSignIn ? (
                <li>
                  <button
                    type="button"
                    onClick={onOpenSignIn}
                    className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors text-left"
                  >
                    Organization Portal Login
                  </button>
                </li>
              ) : (
                <li>
                  <Link to="/" className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                    Sign In
                  </Link>
                </li>
              )}
              <li>
                <Link to="/admin-login" className="hover:text-[#344454] dark:hover:text-[#34B68A] transition-colors">
                  Super Admin Console
                </Link>
              </li>
            </ul>
          </div>
        </div>

        {/* Bottom Copyright & Status */}
        <div className="pt-8 flex flex-col sm:flex-row items-center justify-between gap-4 text-[11px]">
          <div className="text-[#475768] dark:text-[#8B9BB4]">
            &copy; {new Date().getFullYear()} Mark2 ERP Enterprise Platform. All rights reserved.
          </div>
          <div className="flex items-center gap-4 text-[#475768] dark:text-[#8B9BB4]">
            <span>PostgreSQL 16 &bull; Spring Boot 3 &bull; React 18</span>
            <span>&bull;</span>
            <span className="inline-flex items-center gap-1 font-semibold text-[#344454] dark:text-[#34B68A]">
              <span className="w-1.5 h-1.5 rounded-full bg-[#34B68A] dark:bg-[#34B68A]" />
              Production Live
            </span>
          </div>
        </div>
      </div>
    </footer>
  );
}
