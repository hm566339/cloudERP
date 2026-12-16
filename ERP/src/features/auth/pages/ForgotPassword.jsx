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
      <div className="bg-[#F6F8FA] dark:bg-[#1C1F24] border border-[#CBD3DC] dark:border-[#2E343D] shadow-sm rounded-2xl p-8 sm:p-9 w-full max-w-[420px] mx-auto animate-fade-in-up text-center">
        <div className="inline-flex items-center justify-center w-12 h-12 rounded-xl bg-[#2D9F78]/10 text-[#2D9F78] dark:text-[#34B68A] mb-4 border border-[#2D9F78]/25">
          <CheckCircle2 size={24} />
        </div>
        <h2 className="text-2xl font-display font-bold text-[#344454] dark:text-[#F3F4F6] tracking-tight mb-2">Recovery Email Sent</h2>
        <p className="text-xs sm:text-sm text-[#475768] dark:text-[#9CA3AF] mb-6 leading-relaxed">
          If an account matches that email and company code, we&apos;ve sent password reset instructions to your inbox.
        </p>
        <Link
          to={buildPath('/')}
          className="w-full flex justify-center items-center gap-2 px-4 h-11 bg-[#344454] hover:bg-[#283542] dark:bg-[#2D9F78] dark:hover:bg-[#268B68] text-white dark:text-[#0F1714] text-sm font-semibold rounded-lg transition-colors"
        >
          Return to ERP Home
        </Link>
      </div>
    );
  }

  return (
    <div className="bg-[#F6F8FA] dark:bg-[#1C1F24] border border-[#CBD3DC] dark:border-[#2E343D] shadow-sm rounded-2xl p-7 sm:p-9 w-full max-w-[420px] mx-auto animate-fade-in-up">
      <div className="space-y-1.5 mb-6">
        <h2 className="text-2xl font-display font-bold text-[#344454] dark:text-[#F3F4F6] tracking-tight">Forgot password</h2>
        <p className="text-xs sm:text-sm text-[#475768] dark:text-[#9CA3AF] leading-relaxed">Select your company code and enter your registered email to receive a reset link.</p>
      </div>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        <div className="space-y-1.5">
          <label className="text-xs font-semibold text-[#344454] dark:text-[#E5E7EB] block">
            1. Company Code
          </label>
          <CustomSelect
            {...register("companyCode")}
            className={`w-full px-3.5 py-2.5 bg-white dark:bg-[#17191D] border ${errors.companyCode ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : 'border-[#CBD3DC] dark:border-[#343A43] focus:border-[#344454] dark:focus:border-[#2D9F78] focus:ring-[#2D9F78]/15'} rounded-lg text-sm font-medium text-[#344454] dark:text-[#E5E7EB] focus:outline-none focus:ring-2 transition-colors appearance-none`}
            disabled={loadingCompanies}
          >
            <option value="">{loadingCompanies ? "Loading Companies..." : "Select a Company"}</option>
            {companies.map((company) => (
              <option key={company.id} value={company.code}>
                {company.name} ({company.code})
              </option>
            ))}
          </CustomSelect>
          {errors.companyCode && (
            <p className="text-[11px] text-rose-500 font-medium mt-1 animate-fade-in">
              {errors.companyCode.message}
            </p>
          )}
        </div>

        <div className="space-y-1.5">
          <label className="text-xs font-semibold text-[#344454] dark:text-[#E5E7EB] block">
            2. Your Registered Email
          </label>
          <div className="relative group">
            <span className="absolute inset-y-0 left-0 pl-3.5 flex items-center text-[#6D7E8F] dark:text-[#9CA3AF] group-focus-within:text-[#2D9F78] dark:group-focus-within:text-[#34B68A] transition-colors pointer-events-none z-10">
              <Mail size={16} />
            </span>
            <input
              type="email"
              {...register("email")}
              placeholder="e.g. employee@company.com"
              className={`w-full pl-10 pr-4 py-2.5 bg-white dark:bg-[#17191D] border ${errors.email ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : 'border-[#CBD3DC] dark:border-[#343A43] focus:border-[#344454] dark:focus:border-[#2D9F78] focus:ring-[#2D9F78]/15'} rounded-lg text-sm text-[#344454] dark:text-[#E5E7EB] placeholder:text-[#8B9BB4] dark:placeholder:text-[#6B7280] focus:outline-none focus:ring-2 transition-colors`}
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
          className="w-full mt-5 flex justify-center items-center gap-2 px-4 h-11 bg-[#344454] hover:bg-[#283542] dark:bg-[#2D9F78] dark:hover:bg-[#268B68] text-white dark:text-[#0F1714] text-sm font-semibold rounded-lg transition-colors disabled:opacity-70 disabled:cursor-not-allowed group cursor-pointer"
        >
          {loading ? (
            <div className="w-5 h-5 border-2 border-white/40 dark:border-[#0F1714]/40 border-t-white dark:border-t-[#0F1714] rounded-full animate-spin"></div>
          ) : (
            <>
              <span>Send Recovery Link</span>
              <ArrowRight size={16} className="group-hover:translate-x-0.5 transition-transform" />
            </>
          )}
        </button>

        <div className="mt-5 pt-5 border-t border-[#CBD3DC] dark:border-[#2E343D] text-center">
          <Link to={buildPath('/')} className="text-xs font-medium text-[#475768] dark:text-[#9CA3AF] hover:text-[#344454] dark:hover:text-[#F3F4F6] transition-colors">
            &larr; Back to ERP Home
          </Link>
        </div>
      </form>
    </div>
  );
}
