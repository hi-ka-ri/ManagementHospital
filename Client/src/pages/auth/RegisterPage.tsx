import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Eye, EyeOff, Heart, Loader2, Check } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { authApi } from '../../services/api';

const RegisterPage: React.FC = () => {
  const navigate = useNavigate();
  const { login } = useAuth();
  const [form, setForm] = useState({ fullName:'', username:'', email:'', phone:'', password:'', confirmPassword:'' });
  const [showPwd, setShowPwd] = useState(false);
  const [agreed, setAgreed] = useState(false);
  const [loading, setLoading] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});

  const getPwdStrength = (pwd: string) => {
    let s = 0;
    if (pwd.length >= 8) s++;
    if (/[A-Z]/.test(pwd)) s++;
    if (/[0-9]/.test(pwd)) s++;
    if (/[^A-Za-z0-9]/.test(pwd)) s++;
    return s;
  };
  const pwdStrength = getPwdStrength(form.password);
  const pwdColors = ['', 'bg-red-400','bg-yellow-400','bg-teal-400','bg-green-500'];
  const pwdLabels = ['', 'Yếu','Trung bình','Khá','Mạnh'];

  const validate = () => {
    const e: Record<string,string> = {};
    if (!form.fullName.trim()) e.fullName = 'Vui lòng nhập họ tên';
    if (!form.username.trim()) e.username = 'Vui lòng nhập tên đăng nhập';
    if (!form.email.trim()) e.email = 'Vui lòng nhập email';
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) e.email = 'Email không hợp lệ';
    if (!form.phone.trim()) e.phone = 'Vui lòng nhập số điện thoại';
    if (!form.password) e.password = 'Vui lòng nhập mật khẩu';
    else if (form.password.length < 6) e.password = 'Mật khẩu tối thiểu 6 ký tự';
    if (!form.confirmPassword) e.confirmPassword = 'Vui lòng nhập lại mật khẩu';
    else if (form.password !== form.confirmPassword) e.confirmPassword = 'Mật khẩu không khớp';
    if (!agreed) e.agreed = 'Vui lòng đồng ý với điều khoản';
    return e;
  };

  const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setForm(p => ({ ...p, [e.target.name]: e.target.value }));
    setErrors(p => ({ ...p, [e.target.name]: '' }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const errs = validate();
    if (Object.keys(errs).length) { setErrors(errs); return; }
    setLoading(true);
    try {
      const res = await authApi.register({ fullName:form.fullName, username:form.username, email:form.email, phone:form.phone, password:form.password });
      login(res.data);
      navigate('/patient/home');
    } catch (err: any) {
      const status = err.response?.status;
      const msg = err.response?.data?.message || err.response?.data || 'Đăng ký thất bại';
      const msgLower = String(msg).toLowerCase();

      if (status === 409) {
        // Tài khoản hoặc email đã tồn tại
        if (msgLower.includes('username') || msgLower.includes('user')) {
          setErrors({ username: 'Tên đăng nhập đã tồn tại, vui lòng chọn tên khác' });
        } else if (msgLower.includes('email')) {
          setErrors({ email: 'Email đã được sử dụng, vui lòng dùng email khác' });
        } else if (msgLower.includes('phone')) {
          setErrors({ phone: 'Số điện thoại đã được sử dụng' });
        } else {
          // Không biết field nào → hiển thị ở username (thường là do username trùng)
          setErrors({ username: 'Tên đăng nhập hoặc email đã tồn tại' });
        }
      } else {
        setErrors({ fullName: String(msg) });
      }
    } finally { setLoading(false); }
  };

  const inputCls = (field: string) =>
    `w-full px-3 py-2.5 border rounded-lg text-sm text-gray-900 bg-white outline-none focus:ring-2 transition-all placeholder:text-gray-400 ${errors[field] ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'}`;

  return (
    <div className="flex min-h-screen">
      {/* Banner */}
      <div className="hidden lg:flex flex-[0_0_58%] bg-gradient-to-br from-blue-600 via-blue-700 to-blue-900 relative overflow-hidden items-center justify-center p-16">
        <div className="relative z-10 max-w-md text-white">
          <div className="mb-7">
            <div className="w-20 h-20 bg-white/20 backdrop-blur-sm rounded-2xl flex items-center justify-center relative">
              <Heart size={40} fill="white" />
              <span className="absolute -top-1 right-2 text-xl font-black text-white/90">+</span>
            </div>
          </div>
          <h1 className="text-5xl font-extrabold text-white mb-3 tracking-tight">MedCare+</h1>
          <p className="text-xl text-blue-100 mb-9">Tạo tài khoản và bắt đầu hành trình chăm sóc sức khỏe</p>
          {['Đặt lịch khám trực tuyến','Theo dõi hồ sơ bệnh án','Kết nối với bác sĩ chuyên khoa'].map(f => (
            <div key={f} className="text-base font-medium text-blue-100 mb-2.5">✦ {f}</div>
          ))}
        </div>
        <div className="absolute w-96 h-96 bg-white/5 rounded-full -top-24 -right-24" />
        <div className="absolute w-60 h-60 bg-white/5 rounded-full bottom-12 -left-20" />
      </div>

      {/* Form */}
      <div className="flex-1 flex items-start justify-center p-8 bg-white overflow-y-auto">
        <div className="w-full max-w-sm py-6">
          <div className="flex items-center gap-2.5 mb-7">
            <div className="relative w-7 h-7 bg-gradient-to-br from-blue-600 to-blue-800 rounded-lg flex items-center justify-center">
              <Heart size={14} fill="white" />
              <span className="absolute -top-0.5 right-0.5 text-[9px] font-black text-white">+</span>
            </div>
            <span className="text-base font-bold text-blue-600">MedCare+</span>
          </div>
          <h2 className="text-2xl font-bold text-gray-900 mb-1.5">Tạo tài khoản mới</h2>
          <p className="text-sm text-gray-500 mb-6">Điền thông tin để đăng ký tài khoản bệnh nhân.</p>

          <form onSubmit={handleSubmit} id="register-form" className="space-y-4" noValidate>
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Họ tên đầy đủ</label>
              <input id="reg-fullName" name="fullName" type="text" className={inputCls('fullName')} placeholder="Nguyễn Văn A" value={form.fullName} onChange={handleChange} />
              {errors.fullName && <p className="text-xs text-red-500 mt-1">{errors.fullName}</p>}
            </div>
            <div className="grid grid-cols-2 gap-4">
              <div>
                <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Tên đăng nhập</label>
                <input id="reg-username" name="username" type="text" className={inputCls('username')} placeholder="nguyenvana" value={form.username} onChange={handleChange} />
                {errors.username && <p className="text-xs text-red-500 mt-1">{errors.username}</p>}
              </div>
              <div>
                <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Số điện thoại</label>
                <input id="reg-phone" name="phone" type="tel" className={inputCls('phone')} placeholder="0901234567" value={form.phone} onChange={handleChange} />
                {errors.phone && <p className="text-xs text-red-500 mt-1">{errors.phone}</p>}
              </div>
            </div>
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Email</label>
              <input id="reg-email" name="email" type="email" className={inputCls('email')} placeholder="email@example.com" value={form.email} onChange={handleChange} />
              {errors.email && <p className="text-xs text-red-500 mt-1">{errors.email}</p>}
            </div>
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Mật khẩu</label>
              <div className="relative flex items-center">
                <input id="reg-password" name="password" type={showPwd ? 'text' : 'password'} className={`${inputCls('password')} pr-11`} placeholder="Tối thiểu 6 ký tự" value={form.password} onChange={handleChange} />
                <button type="button" id="toggle-reg-password" className="absolute right-3 text-gray-400 hover:text-blue-600" onClick={() => setShowPwd(!showPwd)}>
                  {showPwd ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
              {form.password && (
                <div className="flex items-center gap-2 mt-2">
                  <div className="flex gap-1 flex-1">
                    {[1,2,3,4].map(i => (
                      <div key={i} className={`h-1 flex-1 rounded-sm transition-colors ${i <= pwdStrength ? pwdColors[pwdStrength] : 'bg-gray-200'}`} />
                    ))}
                  </div>
                  <span className="text-xs font-medium text-gray-600">{pwdLabels[pwdStrength]}</span>
                </div>
              )}
              {errors.password && <p className="text-xs text-red-500 mt-1">{errors.password}</p>}
            </div>
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Nhập lại mật khẩu</label>
              <div className="relative flex items-center">
                <input id="reg-confirm" name="confirmPassword" type={showPwd ? 'text' : 'password'} className={`${inputCls('confirmPassword')} pr-11`} placeholder="Nhập lại mật khẩu" value={form.confirmPassword} onChange={handleChange} />
                {form.confirmPassword && form.confirmPassword === form.password && (
                  <span className="absolute right-3 text-green-500"><Check size={18} /></span>
                )}
              </div>
              {errors.confirmPassword && <p className="text-xs text-red-500 mt-1">{errors.confirmPassword}</p>}
            </div>
            <label className="flex items-center gap-2 text-sm text-gray-700 cursor-pointer">
              <input
                type="checkbox"
                id="reg-agree"
                className="accent-blue-600 w-4 h-4"
                checked={agreed}
                onChange={e => {
                  setAgreed(e.target.checked);
                  if (errors.agreed) setErrors(p => ({ ...p, agreed: '' }));
                }}
              />
              Tôi đồng ý với <Link to="#" className="text-blue-600 font-medium">điều khoản sử dụng</Link>
            </label>
            {errors.agreed && <p className="text-xs text-red-500 mt-1">{errors.agreed}</p>}

            <button type="submit" id="register-submit" disabled={loading}
              className="w-full flex items-center justify-center gap-2 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors disabled:opacity-60">
              {loading ? <><Loader2 size={18} className="spin" /> Đang đăng ký...</> : 'Đăng ký tài khoản'}
            </button>
          </form>
          <p className="text-center text-sm text-gray-500 mt-5">
            Đã có tài khoản? <Link id="login-link" to="/login" className="font-medium text-blue-600 hover:text-blue-800">Đăng nhập</Link>
          </p>
        </div>
      </div>
    </div>
  );
};

export default RegisterPage;
