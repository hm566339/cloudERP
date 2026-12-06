import React, { useState, useEffect } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import { useDispatch, useSelector } from 'react-redux'
import { useForm } from 'react-hook-form'
import { yupResolver } from '@hookform/resolvers/yup'
import * as yup from 'yup'
import { KeyRound, Mail, Eye, EyeOff, ShieldAlert, ArrowRight } from 'lucide-react'

import { useAdminLoginMutation, useLazySsoGetMeQuery } from '../services/authApi'
import { setCredentials, selectIsAuthenticated, selectCurrentUser } from '../authSlice'
import { addAlert } from '../../notifications/notificationSlice'
import { extractRoleFromToken } from '../../../utils/rbac'
import { clearLegacyAuthCookies } from '../../../utils/cookieHelper'
import { clearSelectedCompany } from '../../company-management/companySlice'
import { useRoutePath } from "../../../hooks/useRoutePath";

const schema = yup.object().shape({
  username: yup.string().required('Username is required'),
  password: yup.string().required('Password is required'),
})

export default function AdminLogin() {
  const { buildPath } = useRoutePath();

  const dispatch = useDispatch()
  const navigate = useNavigate()
  const [showPassword, setShowPassword] = useState(false)

  const isAuthenticated = useSelector(selectIsAuthenticated)
  const currentUser = useSelector(selectCurrentUser)

  const [adminLogin, { isLoading }] = useAdminLoginMutation()
  const [triggerSsoGetMe, { isLoading: isGetMeLoading }] = useLazySsoGetMeQuery()

  // Redirect already-authenticated users
  useEffect(() => {
    if (isAuthenticated && currentUser) {
      if (currentUser.role === 'super_admin') {
        navigate('/super-admin/dashboard', { replace: true })
      } else if (currentUser.companyCode || currentUser.companyId) {
        navigate(`/company/${currentUser.companyCode || currentUser.companyId}`, { replace: true })
      } else {
        navigate('/company-select', { replace: true })
      }
    }
  }, [isAuthenticated, currentUser, navigate])

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm({
    resolver: yupResolver(schema),
  })

  const onSubmit = async (formData) => {
    try {
      // Backend expects { data: { username, password } } per SSOapi
      // authApi.js automatically wraps this in { data: credentials }
      const response = await adminLogin({
        username: formData.username,
        password: formData.password,
      }).unwrap();

      const accessToken = response?.accessToken || response?.access_token || response?.token || null;
      const refreshTokenValue = response?.refreshToken || response?.refresh_token || null;

      const isHttps = typeof window !== 'undefined' && window.location.protocol === 'https:';
      const secureAttr = isHttps ? '; Secure' : '';
      if (accessToken) {
        document.cookie = `ACCESS_TOKEN=${accessToken}; path=/; max-age=86400; SameSite=Lax${secureAttr}`;
        clearLegacyAuthCookies();
        if (typeof localStorage !== 'undefined') {
          localStorage.setItem('ACCESS_TOKEN', accessToken);
          try {
            localStorage.removeItem('auth_token');
            localStorage.removeItem('access_token');
          } catch (_) { }
        }
      }
      if (refreshTokenValue) {
        document.cookie = `ACCESS_TOKEN_REFRESH=${refreshTokenValue}; path=/; max-age=604800; SameSite=Lax${secureAttr}`;
        if (typeof localStorage !== 'undefined') {
          localStorage.setItem('ACCESS_TOKEN_REFRESH', refreshTokenValue);
        }
      }

      // If mid-chain SSO
      if (response?.redirectUrl) {
        let finalRedirect = response.redirectUrl;
        if (finalRedirect.startsWith(window.location.origin)) {
          finalRedirect = finalRedirect.replace(window.location.origin, '');
        }
        finalRedirect = finalRedirect.replace(/^(\/erp)+/i, '') || '/';
        navigate(finalRedirect, { replace: true });
        return;
      }

      let finalUser = null;
      try {
        const meResult = await triggerSsoGetMe().unwrap();
        finalUser = meResult?.data || meResult;
      } catch (meErr) {
        // Fallback to credentials / response payload if /me query fails
      }

      if (!finalUser) {
        finalUser = response?.user || response?.data || { username: formData.username, email: formData.username, role: 'super_admin' };
      }

      const userRole = extractRoleFromToken(accessToken, finalUser) || finalUser.role || 'super_admin';
      const mappedPermissions = finalUser.permissions || (userRole === 'super_admin' ? ['all'] : ['dashboard']);

      const mergedUser = { ...finalUser, role: userRole };

      // Ensure no company is selected from previous logins
      dispatch(clearSelectedCompany());

      dispatch(setCredentials({
        user: mergedUser,
        permissions: mappedPermissions
      }));

      dispatch(addAlert({ type: 'success', message: `Welcome back, Super Admin!` }))
      navigate('/super-admin/dashboard', { replace: true });

    } catch (error) {
      console.error("API Admin Login failed.", error)
      dispatch(addAlert({ type: 'error', message: error?.data?.message || error.message || 'Login failed. Please check credentials.' }))
    }
  }

  const loading = isLoading || isGetMeLoading;

  return (
    <div className="bg-[#F6F8FA] dark:bg-[#22262C] border border-[#CBD3DC] dark:border-[#343A43] shadow-xl dark:shadow-[0_24px_60px_rgba(0,0,0,0.45)] rounded-3xl p-7 sm:p-10 w-full max-w-[430px] mx-auto animate-fade-in-up relative overflow-hidden">
      {/* Subtle Top Accent Bar */}
      <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-[#344454] via-[#34B68A] to-rose-500" />

      <div className="space-y-2.5 mb-8 text-center relative z-10 mt-1">
        <div className="inline-flex items-center justify-center p-3 bg-rose-500/10 border border-rose-500/20 rounded-2xl mb-1">
          <ShieldAlert size={24} className="text-rose-600 dark:text-rose-400" />
        </div>
        <h2 className="text-2xl sm:text-3xl font-display font-black text-[#344454] dark:text-white tracking-tight leading-tight">
          Super Admin
        </h2>
        <p className="text-xs sm:text-sm text-[#475768] dark:text-[#8B9BB4] font-medium">Sign in to the Mark2 ERP Platform Console to manage tenant organizations, subscriptions, and system health.</p>
      </div>

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-5 relative z-10">
        {/* Username Field */}
        <div className="space-y-1.5">
          <label className="text-xs font-bold text-[#344454] dark:text-[#E5E7EB] block">Username</label>
          <div className="relative group">
            <span className="absolute inset-y-0 left-0 pl-3.5 flex items-center text-[#6D7E8F] dark:text-[#8B9BB4] group-focus-within:text-[#34B68A] transition-colors pointer-events-none z-10">
              <Mail size={17} />
            </span>
            <input
              type="text"
              {...register('username')}
              placeholder="superadmin"
              className={`w-full pl-10 pr-4 py-3 bg-[#FFFFFF] dark:bg-[#1C1F24] border ${errors.username ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-500/20' : 'border-[#CBD3DC] dark:border-[#343A43] focus:border-[#344454] dark:focus:border-[#34B68A] focus:ring-[#34B68A]/20'} rounded-xl text-xs sm:text-sm font-medium text-[#344454] dark:text-[#E5E7EB] placeholder:text-[#6D7E8F] dark:placeholder:text-[#6B7280] focus:outline-none focus:ring-2 transition-all shadow-xs`}
            />
          </div>
          {errors.username && <p className="text-[11px] text-rose-500 font-medium mt-1 animate-fade-in flex items-center gap-1.5"><ShieldAlert size={13} />{errors.username.message}</p>}
        </div>

        {/* Password Field */}
        <div className="space-y-1.5">
          <div className="flex items-center justify-between">
            <label className="text-xs font-bold text-[#344454] dark:text-[#E5E7EB] block">Password</label>
          </div>
          <div className="relative group">
            <span className="absolute inset-y-0 left-0 pl-3.5 flex items-center text-[#6D7E8F] dark:text-[#8B9BB4] group-focus-within:text-[#34B68A] transition-colors pointer-events-none z-10">
              <KeyRound size={17} />
            </span>
            <input
              type={showPassword ? 'text' : 'password'}
              {...register('password')}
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
          {errors.password && <p className="text-[11px] text-rose-500 font-medium mt-1 animate-fade-in flex items-center gap-1.5"><ShieldAlert size={13} />{errors.password.message}</p>}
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
              <span>Sign In to Admin Console</span>
              <ArrowRight size={17} className="group-hover:translate-x-1 transition-transform" />
            </>
          )}
        </button>

        <div className="mt-6 pt-5 border-t border-[#CBD3DC] dark:border-[#343A43] text-center">
          <Link to={buildPath('/')} className="inline-flex items-center justify-center gap-2 px-4 py-2 text-xs font-bold text-[#475768] dark:text-[#8B9BB4] hover:text-[#344454] dark:hover:text-[#E5E7EB] bg-[#E2E7EC] dark:bg-[#292E35] hover:bg-[#D8DFE6] dark:hover:bg-[#343A43] rounded-xl transition-colors border border-[#CBD3DC] dark:border-[#343A43]">
            Return to ERP Home
          </Link>
        </div>
      </form>
    </div>
  )
}
