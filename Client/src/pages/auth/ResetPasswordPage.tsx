import React, { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ShieldCheck, Loader2 } from 'lucide-react';
import { authApi } from '../../services/api';

const ResetPasswordPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [token, setToken] = useState(searchParams.get('token') || '');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const inp = (field: string) =>
    `w-full px-3 py-2.5 border rounded-lg text-sm text-gray-900 outline-none focus:ring-2 transition-all placeholder:text-gray-400 ${
      errors[field]
        ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
        : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
    }`;

  const validate = () => {
    const nextErrors: Record<string, string> = {};
    if (!token.trim()) nextErrors.token = 'Vui lòng nhập mã xác nhận';
    if (!newPassword) nextErrors.newPassword = 'Vui lòng nhập mật khẩu mới';
    else if (newPassword.length < 6) nextErrors.newPassword = 'Mật khẩu mới phải có ít nhất 6 ký tự';
    if (!confirmPassword) nextErrors.confirmPassword = 'Vui lòng nhập lại mật khẩu mới';
    else if (newPassword !== confirmPassword) nextErrors.confirmPassword = 'Mật khẩu không khớp';
    return nextErrors;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    const nextErrors = validate();
    if (Object.keys(nextErrors).length > 0) {
      setErrors(nextErrors);
      return;
    }
    setErrors({});
    setLoading(true);
    try {
      await authApi.resetPassword({ token: token.trim(), newPassword });
      navigate('/login', { state: { message: 'Đổi mật khẩu thành công!' } });
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setError(apiErr.response?.data?.message || 'Mã xác nhận không hợp lệ hoặc đã hết hạn.');
    } finally { setLoading(false); }
  };

  return (
    <div className="min-h-screen bg-gray-50 flex items-center justify-center p-5">
      <div className="bg-white rounded-2xl shadow-lg p-9 w-full max-w-md">
        <div className="w-14 h-14 bg-blue-50 rounded-xl flex items-center justify-center text-blue-600 mb-5">
          <ShieldCheck size={28} />
        </div>
        <h2 className="text-2xl font-bold text-gray-900 mb-1.5">Đặt lại mật khẩu</h2>
        <p className="text-sm text-gray-500 mb-6">Nhập mã xác nhận từ email và mật khẩu mới của bạn.</p>
        {error && <div className="mb-4 px-4 py-2.5 rounded-lg bg-red-50 border border-red-200 text-red-800 text-sm">{error}</div>}
        <form onSubmit={handleSubmit} id="reset-form" className="space-y-4" noValidate>
          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="reset-token">Mã xác nhận</label>
            <input
              id="reset-token"
              type="text"
              className={inp('token')}
              placeholder="Nhập mã nhận được qua email"
              value={token}
              onChange={e => {
                setToken(e.target.value);
                if (errors.token) setErrors(prev => ({ ...prev, token: '' }));
              }}
            />
            {errors.token && <p className="text-xs text-red-500 mt-1">{errors.token}</p>}
          </div>
          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="reset-new-pwd">Mật khẩu mới</label>
            <input
              id="reset-new-pwd"
              type="password"
              className={inp('newPassword')}
              placeholder="Nhập mật khẩu mới"
              value={newPassword}
              onChange={e => {
                setNewPassword(e.target.value);
                if (errors.newPassword) setErrors(prev => ({ ...prev, newPassword: '' }));
              }}
            />
            {errors.newPassword && <p className="text-xs text-red-500 mt-1">{errors.newPassword}</p>}
          </div>
          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="reset-confirm-pwd">Nhập lại mật khẩu mới</label>
            <input
              id="reset-confirm-pwd"
              type="password"
              className={inp('confirmPassword')}
              placeholder="Nhập lại mật khẩu mới"
              value={confirmPassword}
              onChange={e => {
                setConfirmPassword(e.target.value);
                if (errors.confirmPassword) setErrors(prev => ({ ...prev, confirmPassword: '' }));
              }}
            />
            {errors.confirmPassword && <p className="text-xs text-red-500 mt-1">{errors.confirmPassword}</p>}
          </div>
          <button type="submit" id="reset-submit" disabled={loading}
            className="w-full flex items-center justify-center gap-2 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors disabled:opacity-60">
            {loading ? <><Loader2 size={18} className="spin" /> Đang xử lý...</> : 'Xác nhận đổi mật khẩu'}
          </button>
        </form>
        <div className="text-center mt-5">
          <Link to="/login" id="back-to-login" className="text-sm text-gray-500 hover:text-blue-600 transition-colors">
            ← Quay lại đăng nhập
          </Link>
        </div>
      </div>
    </div>
  );
};

export default ResetPasswordPage;
