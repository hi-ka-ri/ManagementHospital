import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { Lock, ArrowLeft, Loader2, CheckCircle } from 'lucide-react';
import { authApi } from '../../services/api';

const ForgotPasswordPage: React.FC = () => {
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');
  const [emailError, setEmailError] = useState('');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (!email.trim()) {
      setEmailError('Vui lòng nhập email');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      setEmailError('Email không hợp lệ');
      return;
    }
    setEmailError('');
    setLoading(true);
    try {
      await authApi.forgotPassword(email.trim());
      setSent(true);
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setError(apiErr.response?.data?.message || 'Không thể gửi yêu cầu lúc này. Vui lòng thử lại sau.');
    } finally { setLoading(false); }
  };

  return (
    <div className="min-h-screen bg-gray-50 flex items-center justify-center p-5">
      <div className="bg-white rounded-2xl shadow-lg p-9 w-full max-w-md">
        <div className="w-14 h-14 bg-blue-50 rounded-xl flex items-center justify-center text-blue-600 mb-5">
          <Lock size={28} />
        </div>
        <h2 className="text-2xl font-bold text-gray-900 mb-1.5">Quên mật khẩu</h2>

        {sent ? (
          <div className="flex flex-col items-center gap-4 text-center py-5">
            <CheckCircle size={52} className="text-green-500" />
            <p className="text-gray-700">
              Nếu email <strong className="text-gray-900">{email}</strong> tồn tại trong hệ thống, hướng dẫn và mã đặt lại mật khẩu (hiệu lực 30 phút) đã được gửi. Vui lòng kiểm tra hộp thư của bạn.
            </p>
            <Link to="/reset-password" id="go-reset-link" className="w-full text-center py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors no-underline">
              Nhập mã xác nhận
            </Link>
          </div>
        ) : (
          <>
            <p className="text-sm text-gray-500 mb-6">Nhập email đã đăng ký để nhận mã xác nhận đặt lại mật khẩu.</p>
            {error && <div className="mb-4 px-4 py-2.5 rounded-lg bg-red-50 border border-red-200 text-red-800 text-sm">{error}</div>}
            <form onSubmit={handleSubmit} id="forgot-form" className="space-y-4" noValidate>
              <div>
                <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="forgot-email">Email</label>
                <input
                  id="forgot-email"
                  type="email"
                  className={`w-full px-3 py-2.5 border rounded-lg text-sm outline-none focus:ring-2 transition-all placeholder:text-gray-400 ${
                    emailError
                      ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
                      : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
                  }`}
                  placeholder="email@example.com"
                  value={email}
                  onChange={e => {
                    setEmail(e.target.value);
                    if (emailError) setEmailError('');
                  }}
                />
                {emailError && <p className="text-xs text-red-500 mt-1">{emailError}</p>}
              </div>
              <button type="submit" id="forgot-submit" disabled={loading}
                className="w-full flex items-center justify-center gap-2 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors disabled:opacity-60">
                {loading ? <><Loader2 size={18} className="spin" /> Đang gửi...</> : 'Gửi yêu cầu'}
              </button>
            </form>
          </>
        )}
        <div className="text-center mt-5">
          <Link to="/login" id="back-login-link" className="inline-flex items-center gap-1.5 text-sm text-gray-500 hover:text-blue-600 transition-colors">
            <ArrowLeft size={16} /> Quay lại đăng nhập
          </Link>
        </div>
      </div>
    </div>
  );
};

export default ForgotPasswordPage;
