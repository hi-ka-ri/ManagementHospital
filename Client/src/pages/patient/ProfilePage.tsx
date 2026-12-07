import React, { useState } from 'react';
import { User, Lock, Loader2, Eye, EyeOff, Mail, Shield } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { authApi, doctorApi, patientApi } from '../../services/api';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';

const roleLabel: Record<string, string> = {
  ADMIN: 'Quản trị viên',
  DOCTOR: 'Bác sĩ',
  PATIENT: 'Bệnh nhân',
};

const ProfilePage: React.FC = () => {
  const { user } = useAuth();
  const { toasts, addToast, removeToast } = useToast();
  const [activeTab, setActiveTab] = useState<'info' | 'password'>('info');

  // Profile form
  const [profile, setProfile] = useState({
    fullName: user?.fullName || '',
    email: user?.email || '',
    phone: '',
  });
  const [savingProfile, setSavingProfile] = useState(false);

  React.useEffect(() => {
    const fetchProfile = async () => {
      try {
        let res;
        if (user?.role === 'DOCTOR') {
          res = await doctorApi.getProfile();
        } else if (user?.role === 'PATIENT') {
          res = await patientApi.getProfile();
        } else {
          return;
        }
        const data = res.data?.data ?? res.data;
        if (data) {
          setProfile({
            fullName: data.fullName || '',
            email: data.email || '',
            phone: data.phone || '',
          });
        }
      } catch (err) {
        console.error('Lỗi khi tải thông tin hồ sơ', err);
      }
    };
    fetchProfile();
  }, [user]);

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingProfile(true);
    try {
      if (user?.role === 'DOCTOR') {
        await doctorApi.updateProfile({
          fullName: profile.fullName,
          phone: profile.phone,
        });
      } else if (user?.role === 'PATIENT') {
        await patientApi.updateProfile({
          fullName: profile.fullName,
          phone: profile.phone,
        });
      } else {
        // ADMIN or other role
        await new Promise((r) => setTimeout(r, 500));
      }
      
      // Update local storage and context
      const existingUserRaw = localStorage.getItem('hms_user');
      if (existingUserRaw) {
        const u = JSON.parse(existingUserRaw);
        u.fullName = profile.fullName;
        u.email = profile.email; // just in case
        localStorage.setItem('hms_user', JSON.stringify(u));
        // Trigger context update
        window.dispatchEvent(new Event('auth:token-updated'));
      }
      
      addToast('Cập nhật thông tin thành công!', 'success');
    } catch (err: any) {
      addToast(err.response?.data?.message || 'Cập nhật thất bại. Vui lòng thử lại.', 'error');
    } finally {
      setSavingProfile(false);
    }
  };

  // Password form
  const [pwdForm, setPwdForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [showPwd, setShowPwd] = useState(false);
  const [savingPwd, setSavingPwd] = useState(false);

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (pwdForm.newPassword !== pwdForm.confirmPassword) {
      addToast('Mật khẩu mới không khớp', 'error');
      return;
    }
    if (pwdForm.newPassword.length < 6) {
      addToast('Mật khẩu mới phải có ít nhất 6 ký tự', 'error');
      return;
    }
    setSavingPwd(true);
    try {
      await authApi.changePassword({
        currentPassword: pwdForm.currentPassword,
        newPassword: pwdForm.newPassword,
      });
      addToast('Đổi mật khẩu thành công!', 'success');
      setPwdForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
    } catch (err: any) {
      addToast(
        err.response?.data?.message || 'Đổi mật khẩu thất bại. Kiểm tra lại mật khẩu hiện tại.',
        'error'
      );
    } finally {
      setSavingPwd(false);
    }
  };

  const inp = 'w-full px-3 py-2.5 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 transition-all placeholder:text-gray-400 bg-white';
  const inpReadonly = 'w-full px-3 py-2.5 border border-gray-100 rounded-lg text-sm text-gray-500 bg-gray-50 outline-none cursor-not-allowed';

  return (
    <div className="p-7 max-w-[1280px]">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Hồ sơ cá nhân</h1>
        <p className="text-sm text-gray-500 mt-1">Quản lý thông tin tài khoản và bảo mật</p>
      </div>

      <div className="flex gap-6 flex-col lg:flex-row">
        {/* Avatar Card */}
        <div className="flex-shrink-0">
          <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-6 flex flex-col items-center gap-3 min-w-[220px]">
            {/* Avatar */}
            <div className="w-20 h-20 rounded-2xl bg-gradient-to-br from-blue-600 to-teal-500 flex items-center justify-center text-white text-3xl font-bold shadow-lg shadow-blue-200">
              {user?.fullName?.charAt(0).toUpperCase() || 'U'}
            </div>
            <div className="text-center">
              <h3 className="text-base font-bold text-gray-900 mt-1">{user?.fullName}</h3>
              <p className="text-sm text-gray-500">@{user?.username}</p>
            </div>
            <span className="px-3 py-1 bg-blue-50 text-blue-700 text-xs font-semibold rounded-full">
              {roleLabel[user?.role || ''] || user?.role}
            </span>
            {/* Meta info */}
            <div className="w-full mt-2 space-y-2 border-t border-gray-50 pt-3">
              <div className="flex items-center gap-2 text-xs text-gray-500">
                <Mail size={13} className="text-gray-400 flex-shrink-0" />
                <span className="truncate">{user?.email}</span>
              </div>
              <div className="flex items-center gap-2 text-xs text-gray-500">
                <Shield size={13} className="text-gray-400 flex-shrink-0" />
                <span>{roleLabel[user?.role || ''] || user?.role}</span>
              </div>
            </div>
          </div>
        </div>

        {/* Right panel */}
        <div className="flex-1">
          {/* Tab bar */}
          <div className="flex gap-1 p-1.5 bg-gray-100 rounded-xl mb-5">
            <button
              id="tab-info"
              onClick={() => setActiveTab('info')}
              className={`flex items-center gap-2 px-4 py-2.5 rounded-lg text-sm font-medium transition-all ${
                activeTab === 'info'
                  ? 'bg-white text-blue-700 shadow-sm font-semibold'
                  : 'text-gray-500 hover:text-blue-600'
              }`}
            >
              <User size={16} /> Thông tin cá nhân
            </button>
            <button
              id="tab-password"
              onClick={() => setActiveTab('password')}
              className={`flex items-center gap-2 px-4 py-2.5 rounded-lg text-sm font-medium transition-all ${
                activeTab === 'password'
                  ? 'bg-white text-blue-700 shadow-sm font-semibold'
                  : 'text-gray-500 hover:text-blue-600'
              }`}
            >
              <Lock size={16} /> Đổi mật khẩu
            </button>
          </div>

          {/* Tab: Info */}
          {activeTab === 'info' && (
            <div className="bg-white rounded-xl border border-gray-100 shadow-sm">
              <div className="px-6 py-4 border-b border-gray-100">
                <h2 className="text-base font-semibold text-gray-900">Thông tin cá nhân</h2>
              </div>
              <div className="p-6">
                <form onSubmit={handleSaveProfile} id="profile-form" className="space-y-4">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div>
                      <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="profile-fullname">
                        Họ tên
                      </label>
                      <input
                        id="profile-fullname"
                        type="text"
                        className={inp}
                        value={profile.fullName}
                        onChange={(e) => setProfile((p) => ({ ...p, fullName: e.target.value }))}
                      />
                    </div>
                    <div>
                      <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="profile-username">
                        Tên đăng nhập
                      </label>
                      <input
                        id="profile-username"
                        type="text"
                        className={inpReadonly}
                        value={user?.username || ''}
                        readOnly
                      />
                    </div>
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div>
                      <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="profile-email">
                        Email
                      </label>
                      <input
                        id="profile-email"
                        type="email"
                        className={inp}
                        value={profile.email}
                        onChange={(e) => setProfile((p) => ({ ...p, email: e.target.value }))}
                      />
                    </div>
                    <div>
                      <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="profile-phone">
                        Số điện thoại
                      </label>
                      <input
                        id="profile-phone"
                        type="tel"
                        className={inp}
                        placeholder="0901234567"
                        value={profile.phone}
                        onChange={(e) => setProfile((p) => ({ ...p, phone: e.target.value }))}
                      />
                    </div>
                  </div>
                  <div>
                    <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Vai trò</label>
                    <input
                      className={inpReadonly}
                      value={roleLabel[user?.role || ''] || user?.role || ''}
                      readOnly
                    />
                  </div>
                  <div className="flex justify-end pt-2">
                    <button
                      type="submit"
                      id="save-profile-btn"
                      disabled={savingProfile}
                      className="flex items-center gap-1.5 px-5 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg disabled:opacity-60 transition-colors"
                    >
                      {savingProfile ? (
                        <><Loader2 size={16} className="animate-spin" /> Đang lưu...</>
                      ) : (
                        'Lưu thay đổi'
                      )}
                    </button>
                  </div>
                </form>
              </div>
            </div>
          )}

          {/* Tab: Password */}
          {activeTab === 'password' && (
            <div className="bg-white rounded-xl border border-gray-100 shadow-sm">
              <div className="px-6 py-4 border-b border-gray-100">
                <h2 className="text-base font-semibold text-gray-900">Đổi mật khẩu</h2>
              </div>
              <div className="p-6">
                <form onSubmit={handleChangePassword} id="change-password-form" className="space-y-4">
                  <div>
                    <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="current-pwd">
                      Mật khẩu hiện tại
                    </label>
                    <div className="relative">
                      <input
                        id="current-pwd"
                        type={showPwd ? 'text' : 'password'}
                        className={`${inp} pr-11`}
                        placeholder="Nhập mật khẩu hiện tại"
                        value={pwdForm.currentPassword}
                        onChange={(e) => setPwdForm((p) => ({ ...p, currentPassword: e.target.value }))}
                        required
                      />
                      <button
                        type="button"
                        className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-400 hover:text-blue-600 transition-colors"
                        onClick={() => setShowPwd(!showPwd)}
                      >
                        {showPwd ? <EyeOff size={16} /> : <Eye size={16} />}
                      </button>
                    </div>
                  </div>
                  <div>
                    <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="new-pwd">
                      Mật khẩu mới
                    </label>
                    <input
                      id="new-pwd"
                      type={showPwd ? 'text' : 'password'}
                      className={inp}
                      placeholder="Tối thiểu 6 ký tự"
                      value={pwdForm.newPassword}
                      onChange={(e) => setPwdForm((p) => ({ ...p, newPassword: e.target.value }))}
                      required
                    />
                  </div>
                  <div>
                    <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="confirm-pwd">
                      Nhập lại mật khẩu mới
                    </label>
                    <input
                      id="confirm-pwd"
                      type={showPwd ? 'text' : 'password'}
                      className={`${inp} ${
                        pwdForm.confirmPassword && pwdForm.confirmPassword !== pwdForm.newPassword
                          ? 'border-red-300 focus:border-red-400 focus:ring-red-100'
                          : ''
                      }`}
                      placeholder="Nhập lại mật khẩu mới"
                      value={pwdForm.confirmPassword}
                      onChange={(e) => setPwdForm((p) => ({ ...p, confirmPassword: e.target.value }))}
                      required
                    />
                    {pwdForm.confirmPassword && pwdForm.confirmPassword !== pwdForm.newPassword && (
                      <p className="text-xs text-red-500 mt-1">Mật khẩu không khớp</p>
                    )}
                  </div>
                  <div className="flex justify-end pt-2">
                    <button
                      type="submit"
                      id="update-password-btn"
                      disabled={savingPwd}
                      className="flex items-center gap-1.5 px-5 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg disabled:opacity-60 transition-colors"
                    >
                      {savingPwd ? (
                        <><Loader2 size={16} className="animate-spin" /> Đang cập nhật...</>
                      ) : (
                        'Cập nhật mật khẩu'
                      )}
                    </button>
                  </div>
                </form>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default ProfilePage;
