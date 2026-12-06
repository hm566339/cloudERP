import React, { useState, useEffect } from "react";
import { Link, useNavigate, useSearchParams, useParams } from "react-router-dom";
import { useForm } from "react-hook-form";
import { yupResolver } from "@hookform/resolvers/yup";
import * as yup from "yup";
import { Mail, CheckCircle2, ArrowRight } from "lucide-react";
import { forgotPassword } from '../../../api/sso/user';
import { useGetOpenCompaniesQuery } from '../../../api/sso';
import { useAppDispatch } from "../../../app/hooks";
import { addAlert } from "../../notifications/notificationSlice";
import { useRoutePath } from "../../../hooks/useRoutePath";
import CustomSelect from '../../../components/common/CustomSelect';

const schema = yup.object().shape({
  companyCode: yup.string().required("Company Code is required"),
  email: yup
    .string()
    .email("Please enter a valid email")
    .required("Email is required"),
});

export default function ForgotPassword() {
  const [success, setSuccess] = useState(false);
  const [loading, setLoading] = useState(false);
  const { data: companies = [], isLoading: loadingCompanies } = useGetOpenCompaniesQuery();
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const { buildPath } = useRoutePath();
  const { token: paramToken } = useParams();
  const [searchParams] = useSearchParams();
  const token = paramToken || searchParams.get("token");

  // If the user clicks an email link that points to /forgot-password?token=...
  // automatically redirect them to the actual reset password page.
  useEffect(() => {
    if (token) {
      navigate(`/reset-password?token=${token}`, { replace: true });
    }
  }, [token, navigate]);

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm({
    resolver: yupResolver(schema),
  });

  const onSubmit = async (data) => {
    try {
      setLoading(true);
      await forgotPassword(data.email, data.companyCode);
      setSuccess(true);
    } catch (error) {
      dispatch(addAlert({ type: "error", message: error?.response?.data?.message || "Failed to send reset link" }));
    } finally {
      setLoading(false);
    }
  };

  if (success) {
    return (
      <div className="bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] shadow-xl dark:shadow-[0_24px_60px_rgba(0,0,0,0.45)] rounded-3xl p-8 sm:p-10 w-full max-w-[430px] mx-auto animate-fade-in-up text-center relative overflow-hidden">
        <div className="absolute top-0 left-0 right-0 h-1 bg-[#34B68A]" />

        <div className="relative z-10">
          <div className="inline-flex items-center justify-center w-14 h-14 rounded-2xl bg-[#34B68A]/10 text-[#34B68A] mb-5 border border-[#34B68A]/30 shadow-xs">
            <CheckCircle2 size={28} />
          </div>
          <h2 className="text-2xl sm:text-3xl font-display font-black text-[#344454] dark:text-white tracking-tight leading-tight mb-2">Recovery Email Sent</h2>
          <p className="text-xs sm:text-sm text-[#475768] dark:text-[#8B9BB4] font-medium mb-7 leading-relaxed">
            If an account matches that email and company code, we&apos;ve sent password reset instructions to your inbox.
          </p>
          <Link
            to={buildPath('/')}
            className="w-full flex justify-center items-center gap-2 px-4 py-3.5 bg-[#344454] dark:bg-[#34B68A] hover:bg-[#475768] dark:hover:bg-[#2da37b] text-white dark:text-[#17191D] text-sm font-bold rounded-xl transition-all duration-200 active:scale-[0.99] shadow-md group"
          >
            Return to ERP Home
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] shadow-xl dark:shadow-[0_24px_60px_rgba(0,0,0,0.45)] rounded-3xl p-7 sm:p-10 w-full max-w-[430px] mx-auto animate-fade-in-up relative overflow-hidden">
      <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-[#344454] via-[#34B68A] to-[#8B9BB4]" />

      <div className="space-y-2 mb-8 text-center relative z-10 mt-1">
        <h2 className="text-2xl sm:text-3xl font-display font-black text-[#344454] dark:text-white tracking-tight leading-tight">Forgot Password</h2>
        <p className="text-xs sm:text-sm text-[#475768] dark:text-[#8B9BB4] font-medium">Select your company code and enter your registered email to receive a password reset link.</p>
      </div>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-5 relative z-10">
        <div className="space-y-1.5">
          <label className="text-xs font-bold text-[#344454] dark:text-[#E5E7EB] block">
            Company Code
          </label>
          <div className="relative group">
            <CustomSelect
              {...register("companyCode")}
              className={`w-full px-4 py-3 bg-[#FFFFFF] dark:bg-[#1C1F24] border ${errors.companyCode ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : 'border-[#CBD3DC] dark:border-[#343A43] focus:border-[#344454] dark:focus:border-[#34B68A] focus:ring-[#34B68A]/20'} rounded-xl text-xs sm:text-sm font-semibold text-[#344454] dark:text-[#E5E7EB] focus:outline-none focus:ring-2 transition-all shadow-xs appearance-none`}
              disabled={loadingCompanies}
            >
              <option value="">{loadingCompanies ? "Loading Companies..." : "Select a Company"}</option>
              {companies.map((company) => (
                <option key={company.id} value={company.code}>
                  {company.name} ({company.code})
                </option>
              ))}
            </CustomSelect>
          </div>
          {errors.companyCode && (
            <p className="text-[11px] text-rose-500 font-medium mt-1 animate-fade-in">
              {errors.companyCode.message}
            </p>
          )}
        </div>

        <div className="space-y-1.5">
          <label className="text-xs font-bold text-[#344454] dark:text-[#E5E7EB] block">
            Your Registered Email
          </label>
          <div className="relative group">
            <span className="absolute inset-y-0 left-0 pl-3.5 flex items-center text-[#6D7E8F] dark:text-[#8B9BB4] group-focus-within:text-[#34B68A] transition-colors pointer-events-none z-10">
              <Mail size={17} />
            </span>
            <input
              type="email"
              {...register("email")}
              placeholder="e.g. employee@company.com"
              className={`w-full pl-10 pr-4 py-3 bg-[#FFFFFF] dark:bg-[#1C1F24] border ${errors.email ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : 'border-[#CBD3DC] dark:border-[#343A43] focus:border-[#344454] dark:focus:border-[#34B68A] focus:ring-[#34B68A]/20'} rounded-xl text-xs sm:text-sm font-medium text-[#344454] dark:text-[#E5E7EB] placeholder:text-[#6D7E8F] dark:placeholder:text-[#6B7280] focus:outline-none focus:ring-2 transition-all shadow-xs`}
            />
          </div>
          {errors.email && (
            <p className="text-[11px] text-rose-500 font-medium mt-1 animate-fade-in">
              {errors.email.message}
            </p>
          )}
        </div>

        <button
          type="submit"
          disabled={loading}
          className="w-full mt-6 flex justify-center items-center gap-2 px-4 py-3.5 bg-[#344454] dark:bg-[#34B68A] hover:bg-[#475768] dark:hover:bg-[#2da37b] text-white dark:text-[#17191D] text-sm font-bold rounded-xl transition-all duration-200 active:scale-[0.99] shadow-md disabled:opacity-70 disabled:cursor-not-allowed group cursor-pointer"
        >
          {loading ? (
            <div className="w-5 h-5 border-2 border-white/40 dark:border-[#17191D]/40 border-t-white dark:border-t-[#17191D] rounded-full animate-spin"></div>
          ) : (
            <>
              <span>Send Recovery Link</span>
              <ArrowRight size={17} className="group-hover:translate-x-1 transition-transform" />
            </>
          )}
        </button>

        <div className="mt-6 pt-5 border-t border-[#CBD3DC] dark:border-[#343A43] text-center">
          <Link to={buildPath('/')} className="inline-flex items-center justify-center gap-2 px-4 py-2 text-xs font-bold text-[#475768] dark:text-[#8B9BB4] hover:text-[#344454] dark:hover:text-[#E5E7EB] bg-[#E2E7EC] dark:bg-[#292E35] hover:bg-[#D8DFE6] dark:hover:bg-[#343A43] rounded-xl transition-colors border border-[#CBD3DC] dark:border-[#343A43]">
            ← Back to ERP Home
          </Link>
        </div>
      </form>
    </div>
  );
}
