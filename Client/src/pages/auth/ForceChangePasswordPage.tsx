import React, { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { ShieldAlert, Loader2, Eye, EyeOff, LogOut } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { authApi } from '../../services/api';

const ForceChangePasswordPage: React.FC = () => {
  const navigate = useNavigate();
  const { user, isAuthenticated, isLoading, logout } = useAuth();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});

  if (isLoading) {
    return (
      <div className="flex items-center justify-center min-h-screen bg-gray-50">
        <div className="w-10 h-10 border-4 border-gray-200 border-t-blue-600 rounded-full animate-spin" />
      </div>
    );
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }

  if (!user.mustChangePassword) {
    if (user.role === 'ADMIN') return <Navigate to="/admin/dashboard" replace />;
    if (user.role === 'DOCTOR') return <Navigate to="/doctor/dashboard" replace />;
    return <Navigate to="/patient/home" replace />;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    const nextErrors: Record<string, string> = {};
    if (!currentPassword.trim()) {
      nextErrors.currentPassword = 'Vui lòng nhập mật khẩu tạm hiện tại';
    }
    if (!newPassword) {
      nextErrors.newPassword = 'Vui lòng nhập mật khẩu mới';
    } else if (newPassword.length < 6) {
      nextErrors.newPassword = 'Mật khẩu mới phải có ít nhất 6 ký tự';
    } else if (currentPassword && newPassword === currentPassword) {
      nextErrors.newPassword = 'Mật khẩu mới không được trùng với mật khẩu tạm hiện tại';
    }
    if (!confirmPassword) {
      nextErrors.confirmPassword = 'Vui lòng nhập lại mật khẩu mới';
    } else if (newPassword !== confirmPassword) {
      nextErrors.confirmPassword = 'Mật khẩu nhập lại không khớp';
    }

    if (Object.keys(nextErrors).length > 0) {
      setErrors(nextErrors);
      return;
    }
    setErrors({});

    setSubmitting(true);
    try {
      await authApi.changePassword({ currentPassword, newPassword });
      const refreshToken = localStorage.getItem('hms_refresh_token') || undefined;
      try {
        await authApi.logout(refreshToken);
      } catch {
        // Ignore logout errors after password change
      }
      logout();
      navigate('/login', {
        replace: true,
        state: { message: 'Đổi mật khẩu thành công! Vui lòng đăng nhập lại bằng mật khẩu mới.' },
      });
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setError(apiErr.response?.data?.message || 'Đổi mật khẩu thất bại. Vui lòng kiểm tra lại mật khẩu tạm.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleLogout = async () => {
    const refreshToken = localStorage.getItem('hms_refresh_token') || undefined;
    try {
      await authApi.logout(refreshToken);
    } catch {
      // Ignore logout network error
    }
    logout();
    navigate('/login', { replace: true });
  };

  const inp = (field: string) =>
    `w-full px-3 py-2.5 border rounded-lg text-sm text-gray-900 outline-none focus:ring-2 transition-all placeholder:text-gray-400 ${
      errors[field]
        ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
        : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
    }`;

  return (
    <div className="min-h-screen bg-gray-50 flex items-center justify-center p-5">
      <div className="bg-white rounded-2xl shadow-lg p-8 w-full max-w-md border border-gray-100">
        <div className="w-14 h-14 bg-amber-50 rounded-xl flex items-center justify-center text-amber-600 mb-5">
          <ShieldAlert size={28} />
        </div>
        <h2 className="text-2xl font-bold text-gray-900 mb-1.5">Yêu cầu đổi mật khẩu</h2>
        <p className="text-sm text-gray-600 mb-5">
          Tài khoản <strong className="text-gray-900">{user.username}</strong> đang sử dụng mật khẩu tạm thời. Bạn cần đổi mật khẩu mới trước khi tiếp tục sử dụng hệ thống.
        </p>

        {error && (
          <div className="mb-4 px-4 py-2.5 rounded-lg bg-red-50 border border-red-200 text-red-800 text-sm">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} id="force-change-password-form" className="space-y-4" noValidate>
          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="temp-password">
              Mật khẩu tạm hiện tại
            </label>
            <div className="relative">
              <input
                id="temp-password"
                type={showPwd ? 'text' : 'password'}
                className={`${inp('currentPassword')} pr-11`}
                placeholder="Nhập mật khẩu tạm quản trị viên cung cấp"
                value={currentPassword}
                onChange={(e) => {
                  setCurrentPassword(e.target.value);
                  if (errors.currentPassword) setErrors((prev) => ({ ...prev, currentPassword: '' }));
                }}
              />
              <button
                type="button"
                className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-400 hover:text-blue-600"
                onClick={() => setShowPwd((v) => !v)}
              >
                {showPwd ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
            {errors.currentPassword && <p className="text-xs text-red-500 mt-1">{errors.currentPassword}</p>}
          </div>

          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="new-password">
              Mật khẩu mới
            </label>
            <input
              id="new-password"
              type={showPwd ? 'text' : 'password'}
              className={inp('newPassword')}
              placeholder="Tối thiểu 6 ký tự"
              value={newPassword}
              onChange={(e) => {
                setNewPassword(e.target.value);
                if (errors.newPassword) setErrors((prev) => ({ ...prev, newPassword: '' }));
              }}
            />
            {errors.newPassword && <p className="text-xs text-red-500 mt-1">{errors.newPassword}</p>}
          </div>

          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="confirm-new-password">
              Nhập lại mật khẩu mới
            </label>
            <input
              id="confirm-new-password"
              type={showPwd ? 'text' : 'password'}
              className={inp('confirmPassword')}
              placeholder="Nhập lại mật khẩu mới"
              value={confirmPassword}
              onChange={(e) => {
                setConfirmPassword(e.target.value);
                if (errors.confirmPassword) setErrors((prev) => ({ ...prev, confirmPassword: '' }));
              }}
            />
            {errors.confirmPassword && <p className="text-xs text-red-500 mt-1">{errors.confirmPassword}</p>}
          </div>

          <button
            type="submit"
            id="force-change-password-submit"
            disabled={submitting}
            className="w-full flex items-center justify-center gap-2 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors disabled:opacity-60"
          >
            {submitting ? (
              <>
                <Loader2 size={18} className="animate-spin" /> Đang cập nhật...
              </>
            ) : (
              'Đổi mật khẩu và tiếp tục'
            )}
          </button>
        </form>

        <div className="mt-5 pt-4 border-t border-gray-100 text-center">
          <button
            type="button"
            onClick={handleLogout}
            className="inline-flex items-center gap-1.5 text-sm text-gray-500 hover:text-red-600 transition-colors"
          >
            <LogOut size={15} /> Đăng xuất
          </button>
        </div>
      </div>
    </div>
  );
};

export default ForceChangePasswordPage;
