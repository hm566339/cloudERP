import React, { useState } from "react";
import { Link, useNavigate, useLocation, useSearchParams, useParams } from "react-router-dom";
import { useForm } from "react-hook-form";
import { yupResolver } from "@hookform/resolvers/yup";
import * as yup from "yup";
import { KeyRound, Lock, Eye, EyeOff, ArrowRight, ShieldCheck } from "lucide-react";
import { useAppDispatch } from "../../../app/hooks";
import { addAlert } from "../../notifications/notificationSlice";
import { resetPassword } from '../../../api/sso/user';
import { useRoutePath } from "../../../hooks/useRoutePath";

const schema = yup.object().shape({
  password: yup
    .string()
    .min(8, "Password must be at least 8 characters")
    .matches(
      /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@#$%^&+=])/,
      "Password must contain uppercase, lowercase, number, and special character (@#$%^&+=)"
    )
    .required("Password is required"),
  confirmPassword: yup
    .string()
    .oneOf([yup.ref("password"), null], "Passwords must match")
    .required("Confirm Password is required"),
});

export default function ResetPassword() {
  const navigate = useNavigate();
  const location = useLocation();
  const { buildPath } = useRoutePath();
  const dispatch = useAppDispatch();
  const [showPassword, setShowPassword] = useState(false);
  const { token: paramToken } = useParams();
  const [searchParams] = useSearchParams();
  const token = paramToken || searchParams.get("token");
  const [loading, setLoading] = useState(false);

  const isSetPassword = location.pathname.includes("set-password");

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm({
    resolver: yupResolver(schema),
  });

  const onSubmit = async (data) => {
    if (!token) {
      dispatch(addAlert({ type: "error", message: "Invalid or missing setup/reset token." }));
      return;
    }
    
    try {
      setLoading(true);
      const res = await resetPassword(token, data.password);
      dispatch(
        addAlert({
          type: "success",
          message: isSetPassword
            ? "Password created successfully! Please log in to your company portal."
            : "Password reset successfully! Log in with your new credentials.",
        }),
      );
      if (res?.companyCode) {
        navigate(`/c/${encodeURIComponent(res.companyCode)}/login`);
      } else {
        navigate(buildPath("/"));
      }
    } catch (error) {
      dispatch(
        addAlert({
          type: "error",
          message: error?.response?.data?.message || "Failed to process password. The link might be expired or already used.",
        })
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] shadow-xl dark:shadow-[0_24px_60px_rgba(0,0,0,0.45)] rounded-3xl p-7 sm:p-10 w-full max-w-[430px] mx-auto animate-fade-in-up relative overflow-hidden">
      <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-[#344454] via-[#34B68A] to-[#8B9BB4]" />

      <div className="space-y-2.5 mb-8 text-center relative z-10 mt-1">
        <div className="inline-flex items-center justify-center w-12 h-12 rounded-2xl bg-[#34B68A]/10 border border-[#34B68A]/30 text-[#34B68A] mb-1 shadow-xs">
          <ShieldCheck size={24} />
        </div>
        <h2 className="text-2xl sm:text-3xl font-display font-black text-[#344454] dark:text-white tracking-tight leading-tight">
          {isSetPassword ? "Activate Your Workspace Account" : "Set New Password"}
        </h2>
        <p className="text-xs sm:text-sm text-[#475768] dark:text-[#8B9BB4] font-medium">
          {isSetPassword 
            ? "Create a strong password to access your Mark2 ERP company workspace." 
            : "Choose a new password for your Mark2 ERP account."}
        </p>
      </div>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-5 relative z-10">
        {/* New Password */}
        <div className="space-y-1.5">
          <label className="text-xs font-bold text-[#344454] dark:text-[#E5E7EB] block">
            {isSetPassword ? "New Password" : "New Password"}
          </label>
          <div className="relative group">
            <span className="absolute inset-y-0 left-0 pl-3.5 flex items-center text-[#6D7E8F] dark:text-[#8B9BB4] group-focus-within:text-[#34B68A] transition-colors pointer-events-none z-10">
              <Lock size={17} />
            </span>
            <input
              type={showPassword ? "text" : "password"}
              {...register("password")}
              placeholder="••••••••"
              className={`w-full pl-10 pr-11 py-3 bg-[#FFFFFF] dark:bg-[#1C1F24] border ${errors.password ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : 'border-[#CBD3DC] dark:border-[#343A43] focus:border-[#344454] dark:focus:border-[#34B68A] focus:ring-[#34B68A]/20'} rounded-xl text-xs sm:text-sm font-medium text-[#344454] dark:text-[#E5E7EB] placeholder:text-[#6D7E8F] dark:placeholder:text-[#6B7280] focus:outline-none focus:ring-2 transition-all shadow-xs`}
            />
            <button
              type="button"
              onClick={() => setShowPassword(!showPassword)}
              className="absolute inset-y-0 right-0 pr-3.5 flex items-center text-[#6D7E8F] dark:text-[#8B9BB4] hover:text-[#344454] dark:hover:text-[#E5E7EB] transition-colors z-10 cursor-pointer"
            >
              {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
            </button>
          </div>
          {errors.password && (
            <p className="text-[11px] text-rose-500 font-medium mt-1 animate-fade-in">
              {errors.password.message}
            </p>
          )}
        </div>

        {/* Confirm Password */}
        <div className="space-y-1.5">
          <label className="text-xs font-bold text-[#344454] dark:text-[#E5E7EB] block">
            Confirm Password
          </label>
          <div className="relative group">
            <span className="absolute inset-y-0 left-0 pl-3.5 flex items-center text-[#6D7E8F] dark:text-[#8B9BB4] group-focus-within:text-[#34B68A] transition-colors pointer-events-none z-10">
              <KeyRound size={17} />
            </span>
            <input
              type={showPassword ? "text" : "password"}
              {...register("confirmPassword")}
              placeholder="••••••••"
              className={`w-full pl-10 pr-4 py-3 bg-[#FFFFFF] dark:bg-[#1C1F24] border ${errors.confirmPassword ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : 'border-[#CBD3DC] dark:border-[#343A43] focus:border-[#344454] dark:focus:border-[#34B68A] focus:ring-[#34B68A]/20'} rounded-xl text-xs sm:text-sm font-medium text-[#344454] dark:text-[#E5E7EB] placeholder:text-[#6D7E8F] dark:placeholder:text-[#6B7280] focus:outline-none focus:ring-2 transition-all shadow-xs`}
            />
          </div>
          {errors.confirmPassword && (
            <p className="text-[11px] text-rose-500 font-medium mt-1 animate-fade-in">
              {errors.confirmPassword.message}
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
              <span>{isSetPassword ? "Set Password & Continue" : "Reset Password"}</span>
              <ArrowRight size={17} className="group-hover:translate-x-1 transition-transform" />
            </>
          )}
        </button>
      </form>
    </div>
  );
}
