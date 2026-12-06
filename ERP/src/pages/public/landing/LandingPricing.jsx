import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, HelpCircle, ChevronDown, Check, X, CheckCircle2, Loader2 } from 'lucide-react';
import { FAQ_ITEMS, PRICING_PLANS } from './landingData';
import { submitEnterpriseInquiry } from '../../../api/billing/billingApi';
import RevealOnScroll from './RevealOnScroll';

export default function LandingPricing() {
  const [openFaqIndex, setOpenFaqIndex] = useState(0);
  const [isAnnual, setIsAnnual] = useState(false);
  const [enterpriseModalOpen, setEnterpriseModalOpen] = useState(false);
  const [inquiryForm, setInquiryForm] = useState({
    fullName: '',
    email: '',
    phone: '',
    companyName: '',
    companiesCount: '10',
    usersCount: '50',
    notes: '',
  });
  const [inquirySubmitting, setInquirySubmitting] = useState(false);
  const [inquirySuccess, setInquirySuccess] = useState(false);
  const [inquiryError, setInquiryError] = useState('');

  const handleInquirySubmit = async (e) => {
    e.preventDefault();
    setInquiryError('');
    setInquirySubmitting(true);
    try {
      await submitEnterpriseInquiry({
        fullName: inquiryForm.fullName,
        email: inquiryForm.email,
        phone: inquiryForm.phone,
        companyName: inquiryForm.companyName,
        companiesCount: Number(inquiryForm.companiesCount) || 10,
        usersCount: Number(inquiryForm.usersCount) || 50,
        notes: inquiryForm.notes,
      });
      setInquirySuccess(true);
    } catch (err) {
      setInquiryError(err?.response?.data?.message || err?.message || 'Failed to submit inquiry.');
    } finally {
      setInquirySubmitting(false);
    }
  };

  const toggleFaq = (index) => {
    setOpenFaqIndex(openFaqIndex === index ? null : index);
  };

  return (
    <section
      id="pricing"
      className="scroll-mt-24 py-20 sm:py-28 bg-[#ECEFF2] dark:bg-[#17191D] border-t border-[#CBD3DC] dark:border-[#343A43] transition-colors duration-300"
    >
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        {/* Section Header */}
        <div className="text-center max-w-3xl mx-auto mb-14">
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#D8DFE6] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] text-[#344454] dark:text-[#34B68A] text-xs font-bold uppercase tracking-wider mb-3">
            <span>Transparent Evaluation</span>
          </span>
          <h2 className="text-3xl sm:text-4xl lg:text-5xl font-display font-black text-[#344454] dark:text-white tracking-tight">
            Start Free, Scale Without Surprises
          </h2>
          <p className="text-sm sm:text-base text-[#475768] dark:text-[#8B9BB4] mt-4 leading-relaxed">
            Provision your own dedicated organization tenant with complete access to all 11 enterprise modules.
            No credit card, no artificial feature locks.
          </p>

          {/* Billing Interval Switcher */}
          <div className="mt-8 inline-flex items-center gap-3 p-1.5 rounded-2xl bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] shadow-2xs">
            <button
              type="button"
              onClick={() => setIsAnnual(false)}
              className={`px-4 py-2 rounded-xl text-xs font-bold transition-all ${
                !isAnnual
                  ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] shadow-xs'
                  : 'text-[#475768] dark:text-[#8B9BB4] hover:text-[#344454] dark:hover:text-white'
              }`}
            >
              Monthly Billing
            </button>
            <button
              type="button"
              onClick={() => setIsAnnual(true)}
              className={`px-4 py-2 rounded-xl text-xs font-bold transition-all flex items-center gap-1.5 ${
                isAnnual
                  ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] shadow-xs'
                  : 'text-[#475768] dark:text-[#8B9BB4] hover:text-[#344454] dark:hover:text-white'
              }`}
            >
              <span>Annual Billing</span>
              <span className="px-1.5 py-0.5 rounded text-[10px] font-extrabold bg-[#8B9BB4] dark:bg-[#292E35] text-[#344454] dark:text-[#34B68A]">
                Save 15%
              </span>
            </button>
          </div>
        </div>

        {/* 4 Pricing Cards Grid */}
        <RevealOnScroll>
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6 items-stretch mb-20">
          {PRICING_PLANS.map((plan) => {
            const price = isAnnual ? plan.annualPrice : plan.monthlyPrice;
            const isTrial = plan.id === 'trial';
            const isEnterprise = plan.id === 'business';

            return (
              <div
                key={plan.id}
                className={`rounded-3xl p-6 sm:p-7 flex flex-col justify-between transition-all duration-200 relative ${
                  isTrial
                    ? 'bg-[#F6F8FA] dark:bg-[#22262C] border-2 border-[#344454] dark:border-[#34B68A] shadow-xl dark:shadow-[0_20px_45px_rgba(0,0,0,0.6)] lg:-translate-y-2 hover:shadow-2xl'
                    : isEnterprise
                    ? 'bg-[#344454] dark:bg-[#292E35] text-white border border-[#283542] dark:border-[#8B9BB4]/40 shadow-lg hover:-translate-y-1.5 hover:shadow-2xl'
                    : 'bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] shadow-xs hover:border-[#8B9BB4] dark:hover:border-[#34B68A]/60 hover:-translate-y-1.5 hover:shadow-lg'
                }`}
              >
                {/* Popular Pill */}
                {isTrial && (
                  <div className="absolute -top-3.5 left-1/2 -translate-x-1/2 bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] text-[10px] font-bold uppercase tracking-wider px-3.5 py-1 rounded-full shadow-xs whitespace-nowrap">
                    Recommended for Evaluation
                  </div>
                )}

                <div>
                  {/* Card Header (Fixed height across all 4 cards for exact alignment) */}
                  <div className="h-6 flex items-center justify-between mb-3">
                    {isTrial ? (
                      <span className="text-[10px] font-mono font-bold uppercase tracking-wider px-2.5 py-0.5 rounded-md border bg-[#D8DFE6]/70 dark:bg-[#292E35] text-[#34B68A] dark:text-[#34B68A] border-[#8B9BB4]/40 dark:border-[#34B68A]/30">
                        Zero-Risk Trial
                      </span>
                    ) : (
                      <span className={`text-[10px] font-mono font-bold uppercase tracking-wider px-2.5 py-0.5 rounded-md border ${
                        isEnterprise
                          ? 'bg-[#475768] dark:bg-[#292E35] text-[#8B9BB4] dark:text-[#34B68A] border-[#8B9BB4]/30 dark:border-[#34B68A]/30'
                          : 'bg-[#E2E7EC] dark:bg-[#292E35] text-[#344454] dark:text-[#E5E7EB] border-[#CBD3DC] dark:border-[#343A43]'
                      }`}>
                        {plan.badge}
                      </span>
                    )}
                    {isAnnual && !isTrial && (
                      <span className="text-[9px] font-mono font-bold px-2 py-0.5 rounded-full bg-[#34B68A]/15 dark:bg-[#34B68A]/15 text-[#34B68A] dark:text-[#34B68A]">
                        -15%
                      </span>
                    )}
                  </div>

                  <h3 className={`text-xl font-bold mb-1.5 ${isEnterprise ? 'text-white' : 'text-[#344454] dark:text-[#E5E7EB]'}`}>
                    {plan.name}
                  </h3>
                  <p className={`text-xs mb-5 leading-relaxed min-h-[48px] ${isEnterprise ? 'text-[#D8DFE6] dark:text-[#8B9BB4]' : 'text-[#475768] dark:text-[#8B9BB4]'}`}>
                    {plan.tagline}
                  </p>

                  {/* Price */}
                  <div className="mb-6 pb-5 border-b border-[#CBD3DC]/60 dark:border-[#343A43]">
                    <div key={`${plan.id}-${isAnnual}`} className="flex items-baseline gap-1.5 animate-live-ticker">
                      <span className={`text-3xl sm:text-4xl font-extrabold tracking-tight ${isEnterprise ? 'text-white' : 'text-[#344454] dark:text-white'}`}>
                        ₹{price.toLocaleString('en-IN')}
                      </span>
                      <span className={`text-xs font-medium ${isEnterprise ? 'text-[#D8DFE6] dark:text-[#8B9BB4]' : 'text-[#475768] dark:text-[#8B9BB4]'}`}>
                        {isTrial ? 'for 30 days' : isEnterprise ? '/ yr' : '/ mo'}
                      </span>
                    </div>
                    <div className={`text-[11px] mt-1 ${isEnterprise ? 'text-[#8B9BB4] dark:text-[#34B68A]' : 'text-[#6D7E8F] dark:text-[#8B9BB4]'}`}>
                      {isTrial ? 'No credit card required' : plan.limits.companies}
                    </div>
                  </div>

                  {/* Limits Badge Grid (Consistent single-row alignment) */}
                  <div className="space-y-2 mb-5 text-[11px]">
                    <div className={`flex items-center justify-between gap-2 px-3 py-2 rounded-lg ${
                      isEnterprise ? 'bg-[#475768] dark:bg-[#22262C]' : 'bg-[#E2E7EC] dark:bg-[#292E35]'
                    }`}>
                      <span className={`shrink-0 ${isEnterprise ? 'text-[#D8DFE6] dark:text-[#8B9BB4]' : 'text-[#475768] dark:text-[#8B9BB4]'}`}>
                        Companies
                      </span>
                      <span className={`font-mono font-bold text-right truncate ${isEnterprise ? 'text-white' : 'text-[#344454] dark:text-[#E5E7EB]'}`}>
                        {plan.limits.companies}
                      </span>
                    </div>
                    <div className={`flex items-center justify-between gap-2 px-3 py-2 rounded-lg ${
                      isEnterprise ? 'bg-[#475768] dark:bg-[#22262C]' : 'bg-[#E2E7EC] dark:bg-[#292E35]'
                    }`}>
                      <span className={`shrink-0 ${isEnterprise ? 'text-[#D8DFE6] dark:text-[#8B9BB4]' : 'text-[#475768] dark:text-[#8B9BB4]'}`}>
                        Users
                      </span>
                      <span className={`font-mono font-bold text-right truncate ${isEnterprise ? 'text-white' : 'text-[#344454] dark:text-[#E5E7EB]'}`}>
                        {plan.limits.users}
                      </span>
                    </div>
                  </div>

                  {/* Key Feature Inclusions */}
                  <div className="space-y-2.5 pt-2 text-xs">
                    <span className={`text-[10px] font-bold uppercase tracking-wider block mb-1 ${
                      isEnterprise ? 'text-[#8B9BB4] dark:text-[#34B68A]' : 'text-[#6D7E8F] dark:text-[#8B9BB4]'
                    }`}>
                      Inclusions
                    </span>
                    {plan.features.slice(0, 6).map((feat, i) => (
                      <div key={i} className="flex items-start gap-2">
                        <Check size={14} className={`shrink-0 mt-0.5 ${
                          isEnterprise ? 'text-[#8B9BB4] dark:text-[#34B68A]' : 'text-[#34B68A] dark:text-[#34B68A]'
                        }`} />
                        <span className={`leading-snug ${isEnterprise ? 'text-[#ECEFF2] dark:text-[#D8DFE6]' : 'text-[#344454] dark:text-[#D8DFE6]'}`}>
                          {feat}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>

                {/* CTA Action */}
                <div className="mt-7 pt-5 border-t border-[#CBD3DC]/60 dark:border-[#343A43]">
                  {isEnterprise ? (
                    <button
                      type="button"
                      onClick={() => {
                        setInquirySuccess(false);
                        setInquiryError('');
                        setEnterpriseModalOpen(true);
                      }}
                      className="w-full inline-flex items-center justify-center gap-1.5 py-3 px-4 rounded-xl text-xs font-bold transition-all shadow-xs group bg-[#8B9BB4] dark:bg-[#34B68A] text-[#344454] dark:text-[#17191D] hover:bg-[#B8C896] dark:hover:bg-[#34B68A] cursor-pointer"
                    >
                      <span>{plan.ctaText}</span>
                      <ArrowRight size={14} className="group-hover:translate-x-1 transition-transform" />
                    </button>
                  ) : (
                    <Link
                      to={
                        isTrial
                          ? '/try-free?plan=TRIAL'
                          : `/try-free?plan=${encodeURIComponent(plan.code)}&billing=${isAnnual ? 'ANNUAL' : 'MONTHLY'}`
                      }
                      className={`w-full inline-flex items-center justify-center gap-1.5 py-3 px-4 rounded-xl text-xs font-bold transition-all shadow-xs group ${
                        isTrial
                          ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] hover:bg-[#475768] dark:hover:bg-[#34B68A]'
                          : 'bg-[#E2E7EC] dark:bg-[#292E35] text-[#344454] dark:text-[#E5E7EB] hover:bg-[#D8DFE6] dark:hover:bg-[#343A43] border border-[#CBD3DC] dark:border-[#343A43]'
                      }`}
                    >
                      <span>{plan.ctaText}</span>
                      <ArrowRight size={14} className="group-hover:translate-x-1 transition-transform" />
                    </Link>
                  )}
                </div>
              </div>
            );
          })}
        </div>
        </RevealOnScroll>

        {/* ==================================================================== */}
        {/* Frequently Asked Questions — Split Editorial + Smooth Accordion     */}
        {/* ==================================================================== */}
        <RevealOnScroll>
          <div className="pt-8 border-t border-[#CBD3DC] dark:border-[#343A43]">
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12 items-start">
              {/* Left Sticky Column */}
              <div className="lg:col-span-4 lg:sticky lg:top-28 space-y-4">
                <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#D8DFE6] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] text-[#344454] dark:text-[#34B68A] text-[11px] font-bold uppercase tracking-wider">
                  <HelpCircle size={13} className="text-[#344454] dark:text-[#34B68A]" />
                  <span>Questions &amp; Answers</span>
                </span>
                <h3 className="text-2xl sm:text-3xl lg:text-4xl font-display font-black text-[#344454] dark:text-white tracking-tight leading-tight">
                  Frequently Asked Questions
                </h3>
                <p className="text-xs sm:text-sm text-[#475768] dark:text-[#8B9BB4] leading-relaxed">
                  Everything you need to know about our 30-day free trial, multi-company isolation, Indian GST compliance, and portal access.
                </p>

                <div className="p-5 rounded-2xl bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] space-y-3 shadow-xs dark:shadow-none">
                  <div className="text-xs font-bold text-[#344454] dark:text-white">
                    Ready to see it with your own data?
                  </div>
                  <p className="text-[11px] text-[#475768] dark:text-[#8B9BB4] leading-relaxed">
                    Provision a dedicated tenant in under 60 seconds with all 11 modules unlocked.
                  </p>
                  <Link
                    to="/try-free"
                    className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] text-xs font-bold hover:bg-[#475768] dark:hover:bg-[#34B68A] transition-colors group"
                  >
                    <span>Start 30-Day Free Trial</span>
                    <ArrowRight size={13} className="group-hover:translate-x-1 transition-transform" />
                  </Link>
                </div>
              </div>

              {/* Right Column: Smooth Animated Accordion */}
              <div className="lg:col-span-8 space-y-3">
                {FAQ_ITEMS.map((item, index) => {
                  const isOpen = openFaqIndex === index;
                  const faqButtonId = `faq-btn-${index}`;
                  const faqContentId = `faq-content-${index}`;

                  return (
                    <div
                      key={index}
                      className={`rounded-2xl border transition-all duration-300 overflow-hidden ${
                        isOpen
                          ? 'bg-[#FFFFFF] dark:bg-[#19231B] border-[#34B68A] dark:border-[#34B68A] shadow-md dark:shadow-[0_12px_30px_rgba(0,0,0,0.45)]'
                          : 'bg-[#F6F8FA] dark:bg-[#22262C] border-[#CBD3DC] dark:border-[#343A43] hover:border-[#8B9BB4] dark:hover:border-[#34B68A]/50'
                      }`}
                    >
                      <button
                        id={faqButtonId}
                        type="button"
                        onClick={() => toggleFaq(index)}
                        aria-expanded={isOpen}
                        aria-controls={faqContentId}
                        className="w-full text-left px-5 sm:px-6 py-4 flex items-center justify-between gap-4 font-bold text-sm text-[#344454] dark:text-[#E5E7EB] transition-colors cursor-pointer"
                      >
                        <div className="flex items-center gap-3.5 min-w-0">
                          <span
                            className={`w-7 h-7 rounded-xl font-mono text-[11px] font-bold flex items-center justify-center shrink-0 transition-colors duration-200 ${
                              isOpen
                                ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D]'
                                : 'bg-[#E2E7EC] dark:bg-[#292E35] text-[#6D7E8F] dark:text-[#8B9BB4]'
                            }`}
                          >
                            0{index + 1}
                          </span>
                          <span className="leading-snug">{item.question}</span>
                        </div>
                        <span
                          className={`w-7 h-7 rounded-xl flex items-center justify-center shrink-0 transition-all duration-300 ${
                            isOpen
                              ? 'rotate-180 bg-[#D8DFE6] dark:bg-[#292E35] text-[#34B68A] dark:text-[#34B68A]'
                              : 'bg-[#E2E7EC] dark:bg-[#292E35] text-[#475768] dark:text-[#8B9BB4]'
                          }`}
                        >
                          <ChevronDown size={16} />
                        </span>
                      </button>

                      {/* Smooth CSS Grid Row Collapse/Expand */}
                      <div
                        id={faqContentId}
                        role="region"
                        aria-labelledby={faqButtonId}
                        className={`grid transition-all duration-300 ease-out ${
                          isOpen ? 'grid-rows-[1fr] opacity-100' : 'grid-rows-[0fr] opacity-0'
                        }`}
                      >
                        <div className="overflow-hidden">
                          <div className="px-5 sm:px-6 pb-5 pt-2 pl-15 sm:pl-16 text-xs sm:text-sm text-[#475768] dark:text-[#8B9BB4] leading-relaxed border-t border-[#CBD3DC]/50 dark:border-[#343A43]/70">
                            {item.answer}
                          </div>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        </RevealOnScroll>
      </div>

      {/* Enterprise Inquiry / Direct Checkout Modal */}
      {enterpriseModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-xs p-4">
          <div className="w-full max-w-lg rounded-3xl bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] p-6 sm:p-7 shadow-2xl space-y-4">
            <div className="flex items-start justify-between gap-3">
              <div>
                <h3 className="text-lg font-bold text-[#344454] dark:text-white">Enterprise Plan Inquiry</h3>
                <p className="text-xs text-[#475768] dark:text-[#8B9BB4] mt-0.5">
                  Request custom multi-entity onboarding or proceed directly to ₹19,999/yr Enterprise checkout.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setEnterpriseModalOpen(false)}
                className="p-1.5 rounded-lg text-[#475768] hover:bg-[#D8DFE6] dark:hover:bg-[#292E35]"
              >
                <X size={16} />
              </button>
            </div>

            {inquirySuccess ? (
              <div className="p-5 rounded-2xl bg-[#D8DFE6]/50 dark:bg-[#292E35] border border-[#8B9BB4] text-center space-y-3">
                <CheckCircle2 size={32} className="mx-auto text-[#34B68A] dark:text-[#34B68A]" />
                <p className="text-sm font-bold text-[#344454] dark:text-white">Inquiry Received!</p>
                <p className="text-xs text-[#475768] dark:text-[#8B9BB4]">
                  Our enterprise solutions team will reach out to {inquiryForm.email} shortly.
                </p>
                <Link
                  to="/try-free?plan=ENTERPRISE&billing=ANNUAL"
                  className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] text-xs font-bold"
                >
                  <span>Or Proceed to Direct Checkout (₹19,999/yr)</span>
                  <ArrowRight size={14} />
                </Link>
              </div>
            ) : (
              <form onSubmit={handleInquirySubmit} className="space-y-3 text-xs">
                {inquiryError && (
                  <div className="p-2.5 rounded-lg bg-rose-50 border border-rose-200 text-rose-700">{inquiryError}</div>
                )}
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <input
                    required
                    placeholder="Full Name *"
                    value={inquiryForm.fullName}
                    onChange={(e) => setInquiryForm({ ...inquiryForm, fullName: e.target.value })}
                    className="w-full px-3 py-2 rounded-xl bg-white dark:bg-[#17191D] border border-[#CBD3DC] dark:border-[#343A43]"
                  />
                  <input
                    required
                    type="email"
                    placeholder="Work Email *"
                    value={inquiryForm.email}
                    onChange={(e) => setInquiryForm({ ...inquiryForm, email: e.target.value })}
                    className="w-full px-3 py-2 rounded-xl bg-white dark:bg-[#17191D] border border-[#CBD3DC] dark:border-[#343A43]"
                  />
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <input
                    required
                    placeholder="Company / Group Name *"
                    value={inquiryForm.companyName}
                    onChange={(e) => setInquiryForm({ ...inquiryForm, companyName: e.target.value })}
                    className="w-full px-3 py-2 rounded-xl bg-white dark:bg-[#17191D] border border-[#CBD3DC] dark:border-[#343A43]"
                  />
                  <input
                    placeholder="Phone Number"
                    value={inquiryForm.phone}
                    onChange={(e) => setInquiryForm({ ...inquiryForm, phone: e.target.value })}
                    className="w-full px-3 py-2 rounded-xl bg-white dark:bg-[#17191D] border border-[#CBD3DC] dark:border-[#343A43]"
                  />
                </div>
                <textarea
                  rows={2}
                  placeholder="Expected companies, users, or manufacturing requirements..."
                  value={inquiryForm.notes}
                  onChange={(e) => setInquiryForm({ ...inquiryForm, notes: e.target.value })}
                  className="w-full px-3 py-2 rounded-xl bg-white dark:bg-[#17191D] border border-[#CBD3DC] dark:border-[#343A43]"
                />
                <div className="flex flex-col sm:flex-row items-center justify-between gap-2 pt-2">
                  <Link
                    to="/try-free?plan=ENTERPRISE&billing=ANNUAL"
                    className="text-[11px] font-semibold text-[#344454] dark:text-[#34B68A] underline"
                  >
                    Skip inquiry → Direct Checkout (₹19,999/yr)
                  </Link>
                  <button
                    type="submit"
                    disabled={inquirySubmitting}
                    className="w-full sm:w-auto inline-flex items-center justify-center gap-1.5 px-5 py-2.5 rounded-xl bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] font-bold disabled:opacity-50"
                  >
                    {inquirySubmitting && <Loader2 size={14} className="animate-spin" />}
                    <span>Submit Inquiry</span>
                  </button>
                </div>
              </form>
            )}
          </div>
        </div>
      )}
    </section>
  );
}
