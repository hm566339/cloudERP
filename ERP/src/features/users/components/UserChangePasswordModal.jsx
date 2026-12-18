import React, { useState } from "react";
import { Eye, EyeOff, Lock, ShieldCheck } from "lucide-react";
import { useAppDispatch, useAppSelector } from "../../../app/hooks";
import { selectCurrentUser } from "../../auth/authSlice";
import { addAlert } from "../../notifications/notificationSlice";

/**
 * Modal to change or reset a user's password.
 * - When an administrator resets another user's password, Current Password is not required.
 * - When a user changes their own password, Current Password is required and verified.
 * - Includes show/hide toggle eye icon for all password fields.
 * - Includes client-side confirmation and minimum length validation.
 * 
 * @param {Object} props
 * @param {boolean} props.isOpen - Whether the modal is open
 * @param {Function} props.onClose - Function to call to close the modal
 * @param {Object} props.user - The user object whose password is to be changed
 * @param {Function} props.changeUserPasswordMutation - The mutation function to change password
 */
export default function UserChangePasswordModal({ isOpen, onClose, user, changeUserPasswordMutation }) {
  const dispatch = useAppDispatch();
  const loggedInUser = useAppSelector(selectCurrentUser);

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showCurrentPassword, setShowCurrentPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  if (!isOpen || !user) return null;

  const isSelfChange = Boolean(
    loggedInUser &&
    user &&
    ((loggedInUser.id && user.id && String(loggedInUser.id) === String(user.id)) ||
      (loggedInUser.userId && user.id && String(loggedInUser.userId) === String(user.id)))
  );

  const handleClose = () => {
    setCurrentPassword("");
    setNewPassword("");
    setConfirmPassword("");
    setShowCurrentPassword(false);
    setShowNewPassword(false);
    setShowConfirmPassword(false);
    onClose();
  };

  const handleSubmit = async (e) => {
    e.preventDefault();

      if (isSelfChange && !currentPassword) {
        dispatch(addAlert({ type: "warning", message: "Current password is required" }));
        return;
      }

      if (!newPassword) {
        dispatch(addAlert({ type: "warning", message: "New password is required" }));
        return;
      }

      if (newPassword.length < 8) {
        dispatch(addAlert({ type: "warning", message: "Password must be at least 8 characters long" }));
        return;
      }

      if (newPassword !== confirmPassword) {
        dispatch(addAlert({ type: "warning", message: "New password and Confirm password do not match" }));
        return;
      }

      setIsSubmitting(true);
      try {
        await changeUserPasswordMutation(user.id, isSelfChange ? currentPassword : null, newPassword);

        dispatch(
          addAlert({
            type: "success",
            message: `Password updated successfully for ${user.name || user.fullName || user.email || 'user'}.`,
          }),
        );
        handleClose();
      } catch (error) {
        dispatch(
          addAlert({
            type: "error",
            message: error?.response?.data?.message || "Failed to update password",
          }),
        );
      } finally {
        setIsSubmitting(false);
      }
    };

    return (
      <div className="fixed inset-0 z-50 flex items-center justify-center bg-zinc-950/60 backdrop-blur-sm p-4">
          <div className="card max-w-sm w-full p-5 space-y-4 animate-slide-up bg-white dark:bg-[#1D212C] border border-zinc-200 dark:border-[#2A2F3D] shadow-sm shadow-sm rounded-xl">
            <div className="flex justify-between items-center">
              <div className="flex items-center gap-2">
                <div className="p-1.5 rounded-lg bg-amber-50 dark:bg-amber-950/40 text-amber-600 dark:text-amber-400">
                  <Lock size={18} />
                </div>
                <h3 className="text-base font-bold text-zinc-900 dark:text-[#E6E8EE]">
                  {isSelfChange ? "Change Password" : "Reset User Password"}
                </h3>
              </div>
              <button
                onClick={handleClose}
                className="text-zinc-400 dark:text-[#6B7184] hover:text-zinc-600 dark:hover:text-[#E6E8EE] p-1 rounded-md transition-colors"
              >
                ✕
              </button>
            </div>

            <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] font-medium">
              Updating password for <strong className="text-zinc-800 dark:text-[#E6E8EE]">{user.name || user.fullName || user.email}</strong>.
            </p>

              {!isSelfChange && (
                <div className="flex items-start gap-2 p-2.5 rounded-lg bg-[var(--color-primary-light)]/70 dark:bg-[var(--color-primary-light)] border border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40 text-xs text-[var(--color-primary)] dark:text-[var(--color-primary)]">
                  <ShieldCheck size={16} className="shrink-0 mt-0.5 text-[var(--color-primary)]" />
                  <span>Admin reset: You do not need to provide the user's current password.</span>
                </div>
              )}

              <form onSubmit={handleSubmit} className="space-y-3.5">
                {isSelfChange && (
                  <div className="space-y-1">
                    <label className="text-xs font-bold text-zinc-600 dark:text-[#A0A6B5] block">
                      Current Password *
                    </label>
                    <div className="relative">
                      <input
                        type={showCurrentPassword ? "text" : "password"}
                        placeholder="Enter current password"
                        value={currentPassword}
                        onChange={(e) => setCurrentPassword(e.target.value)}
                        className="input-field pr-10 text-sm"
                        required
                      />
                      <button
                        type="button"
                        onClick={() => setShowCurrentPassword((prev) => !prev)}
                        className="absolute right-3 top-1/2 -translate-y-1/2 text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200"
                        tabIndex={-1}
                        aria-label={showCurrentPassword ? "Hide password" : "Show password"}
                      >
                        {showCurrentPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                      </button>
                    </div>
                  </div>
                )}

                <div className="space-y-1">
                    <label className="text-xs font-bold text-zinc-600 dark:text-[#A0A6B5] block">
                      New Password *
                    </label>
                    <div className="relative">
                      <input
                        type={showNewPassword ? "text" : "password"}
                        placeholder="At least 8 characters"
                        value={newPassword}
                        onChange={(e) => setNewPassword(e.target.value)}
                        className="input-field pr-10 text-sm"
                        required
                        minLength={8}
                      />
                      <button
                        type="button"
                        onClick={() => setShowNewPassword((prev) => !prev)}
                        className="absolute right-3 top-1/2 -translate-y-1/2 text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200"
                        tabIndex={-1}
                        aria-label={showNewPassword ? "Hide password" : "Show password"}
                      >
                        {showNewPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                      </button>
                    </div>
                </div>

                <div className="space-y-1">
                    <label className="text-xs font-bold text-zinc-600 dark:text-[#A0A6B5] block">
                      Confirm New Password *
                    </label>
                    <div className="relative">
                      <input
                        type={showConfirmPassword ? "text" : "password"}
                        placeholder="Re-enter new password"
                        value={confirmPassword}
                        onChange={(e) => setConfirmPassword(e.target.value)}
                        className="input-field pr-10 text-sm"
                        required
                        minLength={8}
                      />
                      <button
                        type="button"
                        onClick={() => setShowConfirmPassword((prev) => !prev)}
                        className="absolute right-3 top-1/2 -translate-y-1/2 text-zinc-400 hover:text-zinc-600 dark:hover:text-zinc-200"
                        tabIndex={-1}
                        aria-label={showConfirmPassword ? "Hide password" : "Show password"}
                      >
                        {showConfirmPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                      </button>
                    </div>
                </div>

                <button
                  type="submit"
                  disabled={isSubmitting}
                  className="w-full btn-primary justify-center py-2.5 font-bold bg-amber-500 hover:bg-amber-600 dark:bg-[#F5B544] dark:hover:bg-[#e0a233] text-white border-amber-600 dark:border-[#F5B544] shadow-sm transition-colors"
                >
                  {isSubmitting ? "Updating..." : "Update Password"}
                </button>
              </form>
          </div>
        </div>
        );
}
