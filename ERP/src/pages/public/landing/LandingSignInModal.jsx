import React, { useState, useEffect, useRef } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { Building2, ArrowRight, X } from 'lucide-react';

/**
 * Accessible Organization & Company Portal Finder Modal
 * Allows existing Mark2 ERP customers to seamlessly navigate to their dedicated login portal:
 * - /o/:organizationCode/login (Organization Portal)
 * - /c/:companyCode/login (Company Subsidiary Portal)
 * - /admin-login (Platform Administrator)
 */
export default function LandingSignInModal({ isOpen, onClose }) {
  const navigate = useNavigate();
  const [code, setCode] = useState('');
  const [loginMode, setLoginMode] = useState('org'); // 'org' | 'company'
  const [error, setError] = useState('');
  const inputRef = useRef(null);

  useEffect(() => {
    if (isOpen) {
      setError('');
      setTimeout(() => inputRef.current?.focus(), 80);
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = '';
    }
    return () => {
      document.body.style.overflow = '';
    };
  }, [isOpen]);

  if (!isOpen) return null;

  const handleSubmit = (e) => {
    e.preventDefault();
    const cleanCode = code.trim().toLowerCase();
    if (!cleanCode) {
      setError(`Please enter your ${loginMode === 'org' ? 'Organization' : 'Company'} code.`);
      return;
    }
    if (!/^[a-z0-9_-]+$/.test(cleanCode)) {
      setError('Code may only contain letters, numbers, hyphens, and underscores.');
      return;
    }

    onClose();
    if (loginMode === 'org') {
      navigate(`/o/${encodeURIComponent(cleanCode)}/login`);
    } else {
      navigate(`/c/${encodeURIComponent(cleanCode)}/login`);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs animate-fade-in"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
      aria-labelledby="modal-title"
    >
      <div
        className="relative w-full max-w-md bg-[#F6F8FA] dark:bg-[#22262C] rounded-3xl border border-[#CBD3DC] dark:border-[#343A43] p-6 sm:p-8 shadow-2xl text-[#344454] dark:text-[#E5E7EB] animate-fade-in-up"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Close Button */}
        <button
          type="button"
          onClick={onClose}
          className="absolute top-5 right-5 p-2 rounded-xl text-[#475768] dark:text-[#8B9BB4] hover:bg-[#E2E7EC] dark:hover:bg-[#292E35] hover:text-[#344454] dark:hover:text-white transition-colors"
          aria-label="Close dialog"
        >
          <X size={18} />
        </button>

        {/* Modal Header */}
        <div className="flex items-center gap-3 mb-4">
          <div className="w-10 h-10 rounded-2xl bg-[#344454] dark:bg-[#292E35] text-white dark:text-[#34B68A] border dark:border-[#343A43] flex items-center justify-center">
            <Building2 size={20} />
          </div>
          <div>
            <h3 id="modal-title" className="text-lg font-bold text-[#344454] dark:text-white leading-tight">
              Sign In to Mark2 ERP
            </h3>
            <p className="text-xs text-[#475768] dark:text-[#8B9BB4]">Access your dedicated tenant workspace</p>
          </div>
        </div>

        {/* Mode Selector Tabs */}
        <div className="flex p-1 bg-[#E2E7EC] dark:bg-[#1C1F24] rounded-xl border border-[#CBD3DC] dark:border-[#343A43] mb-5 text-xs font-semibold">
          <button
            type="button"
            onClick={() => { setLoginMode('org'); setError(''); }}
            className={`flex-1 py-1.5 rounded-lg transition-all ${
              loginMode === 'org'
                ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] shadow-xs font-bold'
                : 'text-[#475768] dark:text-[#8B9BB4] hover:text-[#344454] dark:hover:text-white'
            }`}
          >
            Organization Portal
          </button>
          <button
            type="button"
            onClick={() => { setLoginMode('company'); setError(''); }}
            className={`flex-1 py-1.5 rounded-lg transition-all ${
              loginMode === 'company'
                ? 'bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] shadow-xs font-bold'
                : 'text-[#475768] dark:text-[#8B9BB4] hover:text-[#344454] dark:hover:text-white'
            }`}
          >
            Company Subsidiary
          </button>
        </div>

        {/* Portal Finder Form */}
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-xs font-bold text-[#344454] dark:text-[#E5E7EB] mb-1.5">
              {loginMode === 'org' ? 'Organization Code / Slug' : 'Company Subsidiary Code'}
            </label>
            <div className="relative">
              <input
                ref={inputRef}
                type="text"
                value={code}
                onChange={(e) => { setCode(e.target.value); setError(''); }}
                placeholder={loginMode === 'org' ? 'e.g. apex, mohit, corp' : 'e.g. APEX-01, HQ'}
                className="w-full px-4 py-2.5 rounded-xl border border-[#CBD3DC] dark:border-[#343A43] bg-white dark:bg-[#1C1F24] text-sm text-[#344454] dark:text-white placeholder-[#6D7E8F] dark:placeholder-[#6C7E6E] focus:outline-none focus:ring-2 focus:ring-[#344454]/30 dark:focus:ring-[#34B68A]/40 focus:border-[#344454] dark:focus:border-[#34B68A] transition-all font-mono"
              />
            </div>
            {error && (
              <p className="text-xs text-[#B91C1C] dark:text-[#F87171] mt-1.5 font-medium">{error}</p>
            )}
            <p className="text-[11px] text-[#6D7E8F] dark:text-[#8B9BB4] mt-1.5">
              Portal URL: <span className="font-mono text-[#344454] dark:text-[#34B68A]">/o/{code ? code.trim().toLowerCase() : 'your-code'}/login</span>
            </p>
          </div>

          <button
            type="submit"
            className="w-full flex items-center justify-center gap-2 py-3 px-5 rounded-xl bg-[#344454] dark:bg-[#34B68A] text-white dark:text-[#17191D] text-sm font-bold hover:bg-[#475768] dark:hover:bg-[#34B68A] active:bg-[#283542] transition-colors shadow-sm"
          >
            <span>Continue to Sign In</span>
            <ArrowRight size={16} />
          </button>
        </form>

        {/* Modal Footer Shortcuts */}
        <div className="mt-5 pt-4 border-t border-[#CBD3DC] dark:border-[#343A43] flex items-center justify-between text-xs text-[#475768] dark:text-[#8B9BB4]">
          <Link
            to="/try-free"
            onClick={onClose}
            className="text-[#344454] dark:text-[#34B68A] font-semibold hover:underline flex items-center gap-1"
          >
            New user? Start free trial &rarr;
          </Link>
          <Link
            to="/admin-login"
            onClick={onClose}
            className="text-[#6D7E8F] dark:text-[#8B9BB4] hover:text-[#344454] dark:hover:text-white transition-colors"
          >
            Platform Admin
          </Link>
        </div>
      </div>
    </div>
  );
}
