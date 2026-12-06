import React, { useEffect } from 'react'
import { Outlet } from 'react-router-dom'
import { Shield, X, AlertCircle, CheckCircle, Info, AlertTriangle, Blocks, Zap, Sparkles } from 'lucide-react'
import { useAppDispatch, useAppSelector } from '../app/hooks'
import { removeAlert } from '../features/notifications/notificationSlice'
import MarkLogo from '../components/common/MarkLogo'
import ThemeToggle from '../components/common/ThemeToggle'

// Single Toast Alert Item
export function ToastAlert({ alert, onClose }) {
  useEffect(() => {
    const timer = setTimeout(() => {
      onClose()
    }, 5000)
    return () => clearTimeout(timer)
  }, [alert.id, onClose])

  let icon = <Info className="text-primary-500" size={18} />
  let bgColor = 'bg-white/80 dark:bg-zinc-900/80 border-zinc-200 dark:border-zinc-700'
  let textColor = 'text-zinc-800 dark:text-zinc-100'

  if (alert.type === 'success') {
    icon = <CheckCircle className="text-emerald-500" size={18} />
    bgColor = 'bg-white/80 dark:bg-zinc-900/80 border-emerald-200/60 dark:border-emerald-800/60'
    textColor = 'text-zinc-800 dark:text-zinc-100'
  } else if (alert.type === 'error') {
    icon = <AlertCircle className="text-rose-500" size={18} />
    bgColor = 'bg-white/80 dark:bg-zinc-900/80 border-rose-200/60 dark:border-rose-800/60'
    textColor = 'text-zinc-800 dark:text-zinc-100'
  } else if (alert.type === 'warning') {
    icon = <AlertTriangle className="text-amber-500" size={18} />
    bgColor = 'bg-white/80 dark:bg-zinc-900/80 border-amber-200/60 dark:border-amber-800/60'
    textColor = 'text-zinc-800 dark:text-zinc-100'
  }

  return (
    <div
      className={`flex items-start gap-3 p-4 rounded-xl border shadow-xl shadow-slate-200/50 dark:shadow-none animate-slide-up ${bgColor} ${textColor} transition-all duration-300 backdrop-blur-xl`}
    >
      <div className="flex-shrink-0 mt-0.5">{icon}</div>
      <div className="flex-grow text-[10.4px] font-medium leading-relaxed">{alert.message}</div>
      <button
        onClick={onClose}
        className="flex-shrink-0 ml-auto text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200 transition-colors"
      >
        <X size={16} />
      </button>
    </div>
  )
}

// Toast/Alert list container
export function ToastNotification() {
  const alerts = useAppSelector((state) => state.notification.alerts)
  const dispatch = useAppDispatch()

  return (
    <div className="fixed top-4 right-4 z-[99999] flex flex-col gap-3 max-w-sm w-full pointer-events-none">
      {alerts.map((alert) => (
        <div key={alert.id} className="pointer-events-auto">
          <ToastAlert
            alert={alert}
            onClose={() => dispatch(removeAlert(alert.id))}
          />
        </div>
      ))}
    </div>
  )
}

export default function AuthLayout() {
  return (
    <div className="min-h-screen w-screen flex font-sans overflow-x-clip selection:bg-[#34B68A]/25 selection:text-[#344454] dark:selection:text-white bg-[#ECEFF2] dark:bg-[#17191D] text-[#344454] dark:text-[#E5E7EB] transition-colors duration-300">

      {/* ── Left Side: Mark2 ERP Enterprise Panel (Hidden on Mobile) ── */}
      <div className="hidden lg:flex lg:w-[46%] xl:w-1/2 relative bg-[#17191D] text-[#E5E7EB] flex-col justify-between p-8 lg:p-11 overflow-hidden border-r border-[#343A43]">
        {/* Dynamic Background */}
        <div className="absolute inset-0 z-0 pointer-events-none">
          <div className="absolute inset-0 hero-dot-grid opacity-30 [mask-image:radial-gradient(ellipse_75%_65%_at_40%_40%,black_30%,transparent_100%)]" />
          <div className="absolute top-[-15%] left-[-10%] w-[65%] h-[65%] rounded-full bg-[#34B68A]/16 blur-[120px] animate-ambient-glow" />
          <div className="absolute bottom-[-15%] right-[-10%] w-[55%] h-[55%] rounded-full bg-[#8B9BB4]/12 blur-[120px] animate-ambient-glow" style={{ animationDelay: '3s' }} />
        </div>

        {/* Top Header: Compact Brand + Status Pill */}
        <div className="relative z-10 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <MarkLogo variant="dark" className="h-9 w-auto object-contain object-left" />
            <div className="leading-none">
              <span className="font-display font-black text-base tracking-tight text-white block">
                Mark2 ERP
              </span>
              <span className="text-[10px] font-semibold tracking-wide text-[#34B68A]">
                Enterprise Cloud
              </span>
            </div>
          </div>
          <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-[#22262C] border border-[#343A43] text-[10px] font-mono font-semibold text-[#8B9BB4]">
            <span className="w-1.5 h-1.5 rounded-full bg-[#34B68A] animate-pulse" />
            <span>SSO Protected</span>
          </div>
        </div>

        {/* Middle Content */}
        <div className="relative z-10 max-w-xl my-auto py-6">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-[#22262C] border border-[#343A43] text-[#E5E7EB] text-[11px] font-semibold mb-4 shadow-sm">
            <span className="w-2 h-2 rounded-full bg-[#34B68A]" />
            <span>Mark2 ERP Cloud Suite</span>
          </div>
          <h1 className="text-3xl lg:text-4xl xl:text-[42px] font-display font-black leading-[1.12] tracking-tight mb-3.5 text-white">
            Run your entire enterprise on{' '}
            <span className="text-transparent bg-clip-text bg-gradient-to-r from-[#34B68A] via-[#6ee7b7] to-[#8B9BB4]">
              one unified ledger.
            </span>
          </h1>
          <p className="text-sm text-[#8B9BB4] leading-relaxed mb-6">
            Sign in to manage CRM pipelines, Quotation-to-Invoice, 3-way procurement, multi-warehouse FIFO stock, shop-floor BOMs, and GSTR-1/2B/3B filings.
          </p>

          {/* 3-Metric Architecture Strip */}
          <div className="grid grid-cols-3 gap-3 mb-5">
            <div className="p-3 rounded-2xl bg-[#22262C]/90 border border-[#343A43]">
              <div className="text-lg font-display font-black text-white">11</div>
              <div className="text-[11px] font-medium text-[#8B9BB4]">ERP Modules</div>
            </div>
            <div className="p-3 rounded-2xl bg-[#22262C]/90 border border-[#343A43]">
              <div className="text-lg font-display font-black text-[#34B68A]">100%</div>
              <div className="text-[11px] font-medium text-[#8B9BB4]">Double-Entry &amp; GST</div>
            </div>
            <div className="p-3 rounded-2xl bg-[#22262C]/90 border border-[#343A43]">
              <div className="text-lg font-display font-black text-white">Multi-Co.</div>
              <div className="text-[11px] font-medium text-[#8B9BB4]">Entity Isolation</div>
            </div>
          </div>

          <div className="space-y-3">
            <div className="flex items-start gap-3.5 p-3.5 rounded-2xl bg-[#22262C]/80 border border-[#343A43] hover:border-[#34B68A]/40 transition-colors">
              <div className="w-9 h-9 rounded-xl bg-[#292E35] border border-[#343A43] flex items-center justify-center shrink-0">
                <Shield size={17} className="text-[#34B68A]" />
              </div>
              <div>
                <h3 className="font-bold text-[#E5E7EB] text-sm mb-0.5">Multi-Company SSO &amp; Role Security</h3>
                <p className="text-xs text-[#8B9BB4] leading-relaxed">Switch sister companies under one login with isolated Chart of Accounts, GSTINs, and granular RBAC.</p>
              </div>
            </div>
            <div className="flex items-start gap-3.5 p-3.5 rounded-2xl bg-[#22262C]/80 border border-[#343A43] hover:border-[#34B68A]/40 transition-colors">
              <div className="w-9 h-9 rounded-xl bg-[#292E35] border border-[#343A43] flex items-center justify-center shrink-0">
                <Zap size={17} className="text-[#34B68A]" />
              </div>
              <div>
                <h3 className="font-bold text-[#E5E7EB] text-sm mb-0.5">Order-to-Cash &amp; Procure-to-Pay</h3>
                <p className="text-xs text-[#8B9BB4] leading-relaxed">Automated stock reservation, delivery challans, 3-way PO/GRN matching, and instant General Ledger posting.</p>
              </div>
            </div>
            <div className="flex items-start gap-3.5 p-3.5 rounded-2xl bg-[#22262C]/80 border border-[#343A43] hover:border-[#34B68A]/40 transition-colors">
              <div className="w-9 h-9 rounded-xl bg-[#292E35] border border-[#343A43] flex items-center justify-center shrink-0">
                <Blocks size={17} className="text-[#34B68A]" />
              </div>
              <div>
                <h3 className="font-bold text-[#E5E7EB] text-sm mb-0.5">Indian GSTN &amp; Audit Compliance</h3>
                <p className="text-xs text-[#8B9BB4] leading-relaxed">GSTR-1, GSTR-2B, and GSTR-3B reconciliation with HSN summaries, e-invoice printouts, and immutable audit logs.</p>
              </div>
            </div>
          </div>
        </div>

        {/* Bottom Footer */}
        <div className="relative z-10 flex items-center justify-between text-xs text-[#8B9BB4] font-medium pt-4 border-t border-[#343A43]/70">
          <span>© {new Date().getFullYear()} Mark2 ERP. Enterprise Cloud Suite.</span>
          <span className="font-mono text-[11px] text-[#34B68A]">GSTR-1/2B/3B • Multi-Tenant</span>
        </div>
      </div>

      {/* ── Right Side: Auth Forms ── */}
      <div className="flex-1 flex flex-col relative overflow-y-auto w-full lg:w-[54%] xl:w-1/2 bg-[#ECEFF2] dark:bg-[#17191D]">
        {/* Top-Right Theme Toggle */}
        <div className="absolute top-4 right-4 z-30">
          <ThemeToggle />
        </div>

        {/* Subtle Right-Panel Backdrop */}
        <div className="absolute inset-0 pointer-events-none z-0 overflow-hidden">
          <div className="absolute inset-0 hero-dot-grid opacity-25 dark:opacity-20 [mask-image:radial-gradient(ellipse_75%_65%_at_50%_30%,black_30%,transparent_100%)]" />
          <div className="absolute -top-24 -right-24 w-72 h-72 rounded-full bg-[#34B68A]/10 blur-[100px]" />
        </div>

        <div className="flex-1 flex flex-col items-center justify-center p-4 sm:p-8 relative z-10 w-full min-h-full">
          {/* Mobile Logo */}
          <div className="lg:hidden mb-6 animate-fade-in-up">
            <MarkLogo variant="auto" className="w-44 h-auto object-contain object-center" />
          </div>

          <div className="w-full flex justify-center px-2 sm:px-0 mx-auto">
            <Outlet />
          </div>

          <p className="lg:hidden mt-12 text-xs font-medium text-zinc-500 text-center px-4 animate-fade-in-up">
            © {new Date().getFullYear()} Mark2. All rights reserved.<br />
            Protected by Enterprise-Grade Security
          </p>
        </div>
      </div>

      <ToastNotification />
    </div>
  )
}
