import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowUpRight, CheckCircle2 } from 'lucide-react';
import RevealOnScroll from './RevealOnScroll';

const TRIAL_HIGHLIGHTS = [
  {
    title: 'Up to 4 Companies Included',
    detail: 'Test multi-subsidiary switching with separate GSTINs and ledgers.',
  },
  {
    title: '10 Users per Company',
    detail: 'Invite finance, sales, warehouse, and approval reviewers.',
  },
  {
    title: 'Full 11-Module Access',
    detail: 'No credit card required during your 30-day evaluation.',
  },
];

export default function LandingCta({ onOpenSignIn }) {
  return (
    <section className="py-16 sm:py-20 bg-[#ECEFF2] dark:bg-[#17191D] border-t border-[#CBD3DC] dark:border-[#2E343D] transition-colors duration-300">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <RevealOnScroll>
          <div className="bg-[#F6F8FA] dark:bg-[#1C1F24] text-[#344454] dark:text-[#E5E7EB] rounded-2xl p-7 sm:p-10 lg:p-12 border border-[#CBD3DC] dark:border-[#2E343D] shadow-sm transition-colors duration-300">
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12 items-center">
              {/* Left Column: Calm Editorial Copy & Actions */}
              <div className="lg:col-span-7 space-y-4 text-left">
                <span className="inline-block text-xs font-semibold tracking-wide uppercase text-[#475768] dark:text-[#8B9BB4]">
                  30-Day Enterprise Trial
                </span>

                <h2 className="text-2xl sm:text-3xl lg:text-4xl font-display font-bold tracking-tight leading-snug text-[#344454] dark:text-[#F3F4F6]">
                  Launch your unified ERP workspace in under a minute
                </h2>

                <p className="text-sm sm:text-base text-[#475768] dark:text-[#9CA3AF] leading-relaxed max-w-xl">
                  Evaluate accounting, order-to-cash, procure-to-pay, multi-warehouse stock,
                  and Indian GST compliance with your team before committing.
                </p>

                <div className="pt-2 flex flex-col sm:flex-row items-stretch sm:items-center gap-3">
                  <Link
                    to="/try-free"
                    className="inline-flex items-center justify-center gap-2 px-6 h-11 rounded-lg bg-[#344454] hover:bg-[#283542] dark:bg-[#2D9F78] dark:hover:bg-[#268B68] text-white dark:text-[#0F1714] text-sm font-semibold transition-colors"
                  >
                    <span>Start Free Trial</span>
                    <ArrowUpRight size={16} />
                  </Link>

                  {onOpenSignIn ? (
                    <button
                      type="button"
                      onClick={onOpenSignIn}
                      className="inline-flex items-center justify-center gap-2 px-6 h-11 rounded-lg bg-white dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] text-[#344454] dark:text-[#E5E7EB] text-sm font-medium hover:bg-[#ECEFF2] dark:hover:bg-[#292E35] transition-colors cursor-pointer"
                    >
                      <span>Sign In to Portal</span>
                    </button>
                  ) : (
                    <Link
                      to="/"
                      className="inline-flex items-center justify-center gap-2 px-6 h-11 rounded-lg bg-white dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] text-[#344454] dark:text-[#E5E7EB] text-sm font-medium hover:bg-[#ECEFF2] dark:hover:bg-[#292E35] transition-colors"
                    >
                      <span>Sign In</span>
                    </Link>
                  )}
                </div>
              </div>

              {/* Right Column: Clean, Low-Glare Trial Summary */}
              <div className="lg:col-span-5 bg-[#ECEFF2]/80 dark:bg-[#22262C] rounded-xl border border-[#CBD3DC] dark:border-[#2E343D] p-5 sm:p-6 space-y-4">
                {TRIAL_HIGHLIGHTS.map((item) => (
                  <div key={item.title} className="flex items-start gap-3">
                    <CheckCircle2 size={17} className="text-[#2D9F78] dark:text-[#34B68A] shrink-0 mt-0.5" />
                    <div>
                      <div className="text-xs sm:text-sm font-semibold text-[#344454] dark:text-[#E5E7EB]">
                        {item.title}
                      </div>
                      <p className="text-xs text-[#475768] dark:text-[#9CA3AF] mt-0.5 leading-relaxed">
                        {item.detail}
                      </p>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </RevealOnScroll>
      </div>
    </section>
  );
}
