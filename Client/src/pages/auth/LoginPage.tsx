import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Eye, EyeOff, Heart, Loader2 } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { authApi } from '../../services/api';
import { decodeJwt } from '../../utils/jwt';

const LoginPage: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();
  const successMessage = (location.state as { message?: string } | null)?.message || '';
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [remember, setRemember] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const validate = () => {
    const nextErrors: Record<string, string> = {};
    if (!username.trim()) nextErrors.username = 'Vui lòng nhập tên đăng nhập';
    if (!password) nextErrors.password = 'Vui lòng nhập mật khẩu';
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
      const res = await authApi.login({ username: username.trim(), password });
      const jwtData = res.data.data; // unwrap ApiDataResponse { success, message, data, status }
      login(jwtData);               // AuthContext decodes JWT to get role/id/username
      // Decode claims for immediate navigation
      const payload = decodeJwt(jwtData.accessToken);
      if (jwtData.mustChangePassword || payload?.mustChangePassword) {
        navigate('/change-password-required', { replace: true });
        return;
      }
      const role = payload?.role;
      if (role === 'ADMIN') navigate('/admin/dashboard');
      else if (role === 'RECEPTIONIST') navigate('/staff/counter');
      else if (role === 'PHARMACIST') navigate('/staff/inventory');
      else if (role === 'DOCTOR') navigate('/doctor/dashboard');
      else navigate('/patient/portal');
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setError(apiErr.response?.data?.message || 'Tên đăng nhập hoặc mật khẩu không đúng.');
    } finally {
      setLoading(false);
    }
  };

  const inputCls = (field: string) =>
    `w-full px-3 py-2.5 border rounded-lg text-sm text-gray-900 bg-white outline-none focus:ring-2 transition-all placeholder:text-gray-400 ${
      errors[field]
        ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
        : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
    }`;

  return (
    <div className="flex min-h-screen">
      {/* Left Banner */}
      <div className="hidden lg:flex flex-[0_0_58%] bg-gradient-to-br from-blue-600 via-blue-700 to-blue-900 relative overflow-hidden items-center justify-center p-16">
        <div className="relative z-10 max-w-md text-white">
          <div className="mb-7">
            <div className="w-20 h-20 bg-white/20 backdrop-blur-sm rounded-2xl flex items-center justify-center relative">
              <Heart size={40} fill="white" className="text-white" />
              <span className="absolute -top-1 right-2 text-xl font-black text-white/90">+</span>
            </div>
          </div>
          <h1 className="text-5xl font-extrabold text-white mb-3 tracking-tight">MedCare+</h1>
          <p className="text-xl text-blue-100 mb-9">Hệ thống quản lý bệnh viện toàn diện</p>
          <div className="flex flex-col gap-3">
            {['Quản lý lịch hẹn thông minh', 'Hồ sơ bệnh án điện tử', 'Kết nối bác sĩ – bệnh nhân'].map((f) => (
              <div key={f} className="text-base font-medium text-blue-100">✦ {f}</div>
            ))}
          </div>
        </div>
        {/* Decorations */}
        <div className="absolute w-96 h-96 bg-white/5 rounded-full -top-24 -right-24" />
        <div className="absolute w-60 h-60 bg-white/5 rounded-full bottom-12 -left-20" />
        <div className="absolute w-40 h-40 bg-white/5 rounded-full top-1/2 right-10" />
      </div>

      {/* Right Form */}
      <div className="flex-1 flex items-center justify-center p-8 bg-white">
        <div className="w-full max-w-sm">
          <div className="flex items-center gap-2.5 mb-7">
            <div className="relative w-7 h-7 bg-gradient-to-br from-blue-600 to-blue-800 rounded-lg flex items-center justify-center">
              <Heart size={14} fill="white" className="text-white" />
              <span className="absolute -top-0.5 right-0.5 text-[9px] font-black text-white">+</span>
            </div>
            <span className="text-base font-bold text-blue-600">MedCare+</span>
          </div>
          <h2 className="text-2xl font-bold text-gray-900 mb-1.5">Đăng nhập hệ thống</h2>
          <p className="text-sm text-gray-500 mb-6">Chào mừng trở lại! Vui lòng đăng nhập để tiếp tục.</p>

          {successMessage && !error && (
            <div className="mb-4 px-4 py-2.5 rounded-lg bg-green-50 border border-green-200 text-green-800 text-sm">
              {successMessage}
            </div>
          )}

          {error && (
            <div id="login-error" className="mb-4 px-4 py-2.5 rounded-lg bg-red-50 border border-red-200 text-red-800 text-sm">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} id="login-form" className="space-y-4" noValidate>
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="login-username">
                Tên đăng nhập
              </label>
              <input
                id="login-username"
                type="text"
                className={inputCls('username')}
                placeholder="Nhập tên đăng nhập"
                value={username}
                onChange={(e) => {
                  setUsername(e.target.value);
                  if (errors.username) setErrors((prev) => ({ ...prev, username: '' }));
                }}
                autoComplete="username"
              />
              {errors.username && <p className="text-xs text-red-500 mt-1">{errors.username}</p>}
            </div>

            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="login-password">
                Mật khẩu
              </label>
              <div className="relative flex items-center">
                <input
                  id="login-password"
                  type={showPwd ? 'text' : 'password'}
                  className={`${inputCls('password')} pr-11`}
                  placeholder="Nhập mật khẩu"
                  value={password}
                  onChange={(e) => {
                    setPassword(e.target.value);
                    if (errors.password) setErrors((prev) => ({ ...prev, password: '' }));
                  }}
                  autoComplete="current-password"
                />
                <button
                  type="button"
                  id="toggle-password"
                  className="absolute right-3 text-gray-400 hover:text-blue-600 transition-colors"
                  onClick={() => setShowPwd(!showPwd)}
                >
                  {showPwd ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
              {errors.password && <p className="text-xs text-red-500 mt-1">{errors.password}</p>}
            </div>

            <div className="flex justify-between items-center">
              <label className="flex items-center gap-2 text-sm text-gray-700 cursor-pointer">
                <input
                  type="checkbox"
                  id="login-remember"
                  className="accent-blue-600 w-4 h-4"
                  checked={remember}
                  onChange={(e) => setRemember(e.target.checked)}
                />
                Ghi nhớ đăng nhập
              </label>
              <Link id="forgot-link" to="/forgot-password" className="text-sm font-medium text-blue-600 hover:text-blue-800">
                Quên mật khẩu?
              </Link>
            </div>

            <button
              type="submit"
              id="login-submit"
              className="w-full flex items-center justify-center gap-2 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors disabled:opacity-60 disabled:cursor-not-allowed"
              disabled={loading}
            >
              {loading ? <><Loader2 size={18} className="spin" /> Đang đăng nhập...</> : 'Đăng nhập'}
            </button>
          </form>

          <div className="mt-5 p-3.5 rounded-xl bg-slate-50 border border-gray-100 text-xs text-gray-600 space-y-1.5 text-center">
            <p>
              <strong>Chưa có tài khoản bệnh nhân?</strong> Tài khoản được cấp tự động ngay sau khi bạn đặt lịch khám và hoàn tất thanh toán.
            </p>
            <div className="flex items-center justify-center gap-3 pt-1">
              <Link to="/booking" className="font-semibold text-blue-600 hover:text-blue-800">
                Đặt lịch khám ngay
              </Link>
              <span className="text-gray-300">•</span>
              <Link to="/" className="font-semibold text-gray-600 hover:text-blue-700">
                ← Trang phòng khám
              </Link>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default LoginPage;
