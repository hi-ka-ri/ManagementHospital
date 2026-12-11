import React, { useState, useEffect, useCallback } from 'react';
import { Search, Plus, Edit2, Loader2, KeyRound, UserCheck, UserX, Copy, Check } from 'lucide-react';
import Badge from '../../components/common/Badge';
import Modal from '../../components/common/Modal';
import Pagination from '../../components/common/Pagination';
import { adminApi, adminUserApi } from '../../services/api';
import type { User } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';
import { extractPageData } from '../../utils/apiResponse';

const ROLES = ['DOCTOR', 'PATIENT'] as const;
const emptyForm = { fullName:'', username:'', email:'', phone:'', password:'', role:'PATIENT' as 'DOCTOR'|'PATIENT', active:true };

const inp = 'w-full px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 transition-all placeholder:text-gray-400';

const UsersPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [users, setUsers] = useState<User[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [modalOpen, setModalOpen] = useState(false);
  const [editUser, setEditUser] = useState<User | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<User | null>(null);
  const [form, setForm] = useState(emptyForm);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [resetResult, setResetResult] = useState<{ fullName: string; username: string; temporaryPassword: string } | null>(null);
  const [copiedTempPwd, setCopiedTempPwd] = useState(false);

  const [errors, setErrors] = useState<Record<string, string>>({});

  const fetchUsers = useCallback(async () => {
    setLoading(true);
    try {
      const res = await adminApi.getUsers({ page, size: pageSize, search, role: roleFilter || undefined });
      const pageData = extractPageData<User>(res);
      if (pageData?.content) {
        const nonAdminUsers = pageData.content.filter(u => u.role !== 'ADMIN');
        setUsers(nonAdminUsers);
        setTotalPages(pageData.totalPages || 1);
        setTotalElements(pageData.totalElements || pageData.content.length);
      }
      } catch { /* ignore fetch error */ } finally { setLoading(false); }
  }, [page, pageSize, search, roleFilter]);

  useEffect(() => { fetchUsers(); }, [fetchUsers]);

  const openAdd = () => { setEditUser(null); setForm(emptyForm); setErrors({}); setModalOpen(true); };
  const openEdit = (u: User) => { setEditUser(u); setForm({ fullName:u.fullName, username:u.username, email:u.email, phone:u.phone||'', password:'', role:u.role as 'DOCTOR'|'PATIENT', active:u.active }); setErrors({}); setModalOpen(true); };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const nextErrors: Record<string, string> = {};

    if (!form.fullName.trim()) {
      nextErrors.fullName = 'Họ tên không được để trống';
    }
    if (!editUser) {
      if (!form.username.trim()) {
        nextErrors.username = 'Username không được để trống';
      } else if (form.username.trim().length < 3) {
        nextErrors.username = 'Username phải có ít nhất 3 ký tự';
      }
      if (!form.password) {
        nextErrors.password = 'Mật khẩu không được để trống';
      } else if (form.password.length < 6) {
        nextErrors.password = 'Mật khẩu phải có ít nhất 6 ký tự';
      }
    }
    
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!form.email.trim()) {
      nextErrors.email = 'Email không được để trống';
    } else if (!emailRegex.test(form.email.trim())) {
      nextErrors.email = 'Email không hợp lệ';
    }

    const phoneRegex = /^(0[3|5|7|8|9])+([0-9]{8})$/;
    if (!form.phone.trim()) {
      nextErrors.phone = 'Số điện thoại không được để trống';
    } else if (!phoneRegex.test(form.phone.trim())) {
      nextErrors.phone = 'Số điện thoại không hợp lệ (10 chữ số bắt đầu bằng 0)';
    }

    if (Object.keys(nextErrors).length > 0) {
      setErrors(nextErrors);
      addToast('Vui lòng sửa các lỗi nhập liệu bên dưới', 'error');
      return;
    }

    setSaving(true);
    try {
      // When editing, send null password if not changing it (backend ignores null password)
      const payload = {
        ...form,
        active: form.active,
        password: form.password.trim() || null,
      };
      if (editUser) {
        await adminApi.updateUser(editUser.id, payload);
        setUsers(p => p.map(u => u.id === editUser.id ? { ...u, fullName:form.fullName, email:form.email, phone:form.phone, role:form.role, active:form.active } : u));
        addToast('Cập nhật thành công!', 'success');
      } else {
        const res = await adminApi.createUser(payload);
        setUsers(p => [res.data?.data ?? res.data, ...p]);
        addToast('Thêm thành công!', 'success');
      }
      setModalOpen(false);
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Lỗi lưu người dùng', 'error');
    }
    finally { setSaving(false); }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try { await adminApi.deleteUser(deleteTarget.id); setUsers(p => p.filter(u => u.id !== deleteTarget.id)); addToast('Đã khóa tài khoản!', 'success'); setDeleteTarget(null); }
    catch { addToast('Khóa thất bại', 'error'); } finally { setDeleting(false); }
  };

  const handleToggleActive = async (u: User) => {
    try {
      if (u.active) {
        await adminUserApi.deactivate(u.id);
        setUsers(prev => prev.map(item => item.id === u.id ? { ...item, active: false } : item));
        addToast(`Đã khóa tài khoản ${u.username}`, 'success');
      } else {
        await adminUserApi.activate(u.id);
        setUsers(prev => prev.map(item => item.id === u.id ? { ...item, active: true } : item));
        addToast(`Đã kích hoạt tài khoản ${u.username}`, 'success');
      }
    } catch {
      addToast('Thay đổi trạng thái thất bại', 'error');
    }
  };

  const handleResetPassword = async (u: User) => {
    if (!window.confirm(`Xác nhận tạo mật khẩu tạm ngẫu nhiên cho ${u.fullName}? Người dùng sẽ phải đổi mật khẩu ở lần đăng nhập tiếp theo.`)) return;
    try {
      const res = await adminUserApi.resetPassword(u.id);
      const temporaryPassword: string | undefined = res.data?.data?.temporaryPassword;
      if (temporaryPassword) {
        setCopiedTempPwd(false);
        setResetResult({ fullName: u.fullName, username: u.username, temporaryPassword });
      }
      addToast('Đặt lại mật khẩu tạm thành công!', 'success');
    } catch {
      addToast('Reset mật khẩu thất bại', 'error');
    }
  };

  const handleCopyTempPassword = async () => {
    if (!resetResult) return;
    try {
      await navigator.clipboard.writeText(resetResult.temporaryPassword);
      setCopiedTempPwd(true);
      addToast('Đã sao chép mật khẩu tạm!', 'success');
    } catch {
      addToast('Không thể sao chép tự động, vui lòng bôi đen và copy thủ công.', 'error');
    }
  };

  const filtered = users.filter((u) => {
    const q = search.toLowerCase();
    return (!search || u.fullName.toLowerCase().includes(q) || u.username.toLowerCase().includes(q) || u.email.toLowerCase().includes(q))
      && (!roleFilter || u.role === roleFilter);
  });

  const thCls = 'text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide bg-gray-50';
  const tdCls = 'px-4 py-3 border-t border-gray-50';

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />
      <div className="flex justify-between items-start mb-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Quản lý người dùng</h1>
          <p className="text-sm text-gray-500 mt-1">Danh sách tất cả người dùng trong hệ thống</p>
        </div>
        <button id="add-user-btn" onClick={openAdd} className="flex items-center gap-1.5 px-4 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors">
          <Plus size={16} /> Thêm người dùng
        </button>
      </div>

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        {/* Toolbar */}
        <div className="p-4 flex flex-wrap gap-3 border-b border-gray-100">
          <div className="relative flex items-center max-w-xs flex-1">
            <input id="user-search" className={`${inp} pr-10`} placeholder="Tìm theo tên, username, email..." value={search} onChange={e => { setSearch(e.target.value); setPage(0); }} />
            <Search size={16} className="absolute right-3 text-gray-400 pointer-events-none" />
          </div>
          <select id="role-filter" className={`${inp} w-auto`} value={roleFilter} onChange={e => { setRoleFilter(e.target.value); setPage(0); }}>
            <option value="">Tất cả vai trò</option>
            {ROLES.map(r => <option key={r} value={r}>{r}</option>)}
          </select>
        </div>

        {/* Table */}
        <div className="overflow-x-auto">
          {loading ? (
            <div className="flex justify-center py-12 text-blue-600"><Loader2 size={28} className="spin" /></div>
          ) : (
            <table className="w-full text-sm" id="users-table">
              <thead>
                <tr><th className={thCls}>#</th><th className={thCls}>Họ tên</th><th className={thCls}>Username</th><th className={thCls}>Email</th><th className={thCls}>SĐT</th><th className={thCls}>Vai trò</th><th className={thCls}>Trạng thái</th><th className={thCls}>Hành động</th></tr>
              </thead>
              <tbody>
                {filtered.map((u, i) => (
                  <tr key={u.id} className="hover:bg-gray-50/60 transition-colors">
                    <td className={tdCls + ' text-gray-500'}>{page * pageSize + i + 1}</td>
                    <td className={tdCls + ' font-medium text-gray-900'}>{u.fullName}</td>
                    <td className={tdCls + ' text-gray-600'}>{u.username}</td>
                    <td className={tdCls + ' text-gray-600'}>{u.email}</td>
                    <td className={tdCls + ' text-gray-600'}>{u.phone}</td>
                    <td className={tdCls}><Badge status={u.role} /></td>
                    <td className={tdCls}>
                      <span className={`inline-flex items-center gap-1.5 text-xs font-medium ${u.active ? 'text-green-600' : 'text-gray-400'}`}>
                        <span className={`w-1.5 h-1.5 rounded-full ${u.active ? 'bg-green-500' : 'bg-gray-300'}`} />
                        {u.active ? 'Hoạt động' : 'Bị khóa'}
                      </span>
                    </td>
                    <td className={tdCls}>
                      <div className="flex items-center gap-1.5">
                        <button id={`edit-user-${u.id}`} onClick={() => openEdit(u)} className="p-1.5 rounded-lg text-blue-600 hover:bg-blue-50 transition-colors" title="Sửa người dùng"><Edit2 size={15} /></button>
                        <button id={`reset-pwd-user-${u.id}`} onClick={() => handleResetPassword(u)} className="p-1.5 rounded-lg text-yellow-600 hover:bg-yellow-50 transition-colors" title="Đặt lại mật khẩu tạm thời"><KeyRound size={15} /></button>
                        <button id={`toggle-active-${u.id}`} onClick={() => handleToggleActive(u)} className={`p-1.5 rounded-lg transition-colors ${u.active ? 'text-red-500 hover:bg-red-50' : 'text-green-600 hover:bg-green-50'}`} title={u.active ? 'Khóa tài khoản' : 'Kích hoạt tài khoản'}>
                          {u.active ? <UserX size={15} /> : <UserCheck size={15} />}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
                {filtered.length === 0 && <tr><td colSpan={8} className="text-center py-10 text-gray-400">Không có dữ liệu</td></tr>}
              </tbody>
            </table>
          )}
        </div>
        <Pagination currentPage={page} totalPages={Math.max(totalPages,1)} onPageChange={setPage} pageSize={pageSize} onPageSizeChange={setPageSize} totalElements={totalElements} />
      </div>

      {/* Add/Edit Modal */}
      <Modal isOpen={modalOpen} onClose={() => setModalOpen(false)} title={editUser ? 'Sửa người dùng' : 'Thêm người dùng'}>
        <form onSubmit={handleSave} id="user-form" className="space-y-4" noValidate>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Họ tên</label>
              <input id="user-fullname" className={`${inp} ${errors.fullName ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`} value={form.fullName} onChange={e => { setForm(p => ({...p, fullName: e.target.value})); if (errors.fullName) setErrors(prev => ({...prev, fullName: ''})); }} placeholder="Họ tên đầy đủ" />
              {errors.fullName && <p className="text-xs text-red-500 mt-1">{errors.fullName}</p>}
            </div>
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Username</label>
              <input id="user-username" className={`${inp} ${errors.username ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`} value={form.username} onChange={e => { setForm(p => ({...p, username: e.target.value})); if (errors.username) setErrors(prev => ({...prev, username: ''})); }} disabled={!!editUser} />
              {errors.username && <p className="text-xs text-red-500 mt-1">{errors.username}</p>}
            </div>
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Email</label>
              <input id="user-email" type="email" className={`${inp} ${errors.email ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`} value={form.email} onChange={e => { setForm(p => ({...p, email: e.target.value})); if (errors.email) setErrors(prev => ({...prev, email: ''})); }} />
              {errors.email && <p className="text-xs text-red-500 mt-1">{errors.email}</p>}
            </div>
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Số điện thoại</label>
              <input id="user-phone" className={`${inp} ${errors.phone ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`} value={form.phone} onChange={e => { setForm(p => ({...p, phone: e.target.value})); if (errors.phone) setErrors(prev => ({...prev, phone: ''})); }} />
              {errors.phone && <p className="text-xs text-red-500 mt-1">{errors.phone}</p>}
            </div>
          </div>
          {!editUser && (
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Mật khẩu</label>
              <input id="user-password" type="password" className={`${inp} ${errors.password ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`} value={form.password} onChange={e => { setForm(p => ({...p, password: e.target.value})); if (errors.password) setErrors(prev => ({...prev, password: ''})); }} />
              {errors.password && <p className="text-xs text-red-500 mt-1">{errors.password}</p>}
            </div>
          )}
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Vai trò</label>
              <select id="user-role" className={inp} value={form.role} onChange={e => setForm(p => ({...p, role: e.target.value as 'DOCTOR' | 'PATIENT'}))}>
                {ROLES.map(r => <option key={r} value={r}>{r}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Kích hoạt</label>
              <label className="flex items-center gap-2.5 cursor-pointer mt-2.5">
                <div className={`relative w-11 h-6 rounded-full transition-colors ${form.active ? 'bg-blue-600' : 'bg-gray-300'}`} onClick={() => setForm(p => ({...p, active: !p.active}))}>
                  <div className={`absolute top-0.5 w-5 h-5 bg-white rounded-full shadow transition-transform ${form.active ? 'translate-x-5' : 'translate-x-0.5'}`} />
                </div>
                <span className="text-sm text-gray-700">{form.active ? 'Hoạt động' : 'Bị khóa'}</span>
              </label>
            </div>
          </div>
          <div className="flex justify-end gap-3 pt-4 border-t border-gray-100">
            <button type="button" id="cancel-user-btn" onClick={() => setModalOpen(false)} className="px-4 py-2 border border-blue-600 text-blue-600 text-sm font-semibold rounded-lg hover:bg-blue-50 transition-colors">Hủy</button>
            <button type="submit" id="save-user-btn" disabled={saving} className="flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg disabled:opacity-60">
              {saving ? <><Loader2 size={15} className="spin" /> Đang lưu...</> : 'Lưu'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Temporary Password Modal */}
      <Modal
        isOpen={!!resetResult}
        onClose={() => setResetResult(null)}
        title="Mật khẩu tạm thời"
        size="sm"
      >
        {resetResult && (
          <div className="space-y-4">
            <p className="text-sm text-gray-700">
              Mật khẩu tạm thời cho <strong className="text-gray-900">{resetResult.fullName}</strong> (<code>{resetResult.username}</code>):
            </p>
            <div className="flex items-center justify-between gap-2 px-3.5 py-2.5 bg-gray-50 border border-gray-200 rounded-lg">
              <code id="temp-password-value" className="text-base font-bold tracking-wider text-blue-700 select-all">
                {resetResult.temporaryPassword}
              </code>
              <button
                type="button"
                id="copy-temp-password-btn"
                onClick={handleCopyTempPassword}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold rounded-md transition-colors flex-shrink-0"
              >
                {copiedTempPwd ? <><Check size={14} /> Đã chép</> : <><Copy size={14} /> Sao chép</>}
              </button>
            </div>
            <div className="px-3.5 py-2.5 rounded-lg bg-amber-50 border border-amber-200 text-amber-800 text-xs leading-relaxed">
              <strong>Lưu ý bảo mật:</strong> Mật khẩu này chỉ hiển thị <strong>duy nhất một lần</strong> và không được lưu dạng rõ. Người dùng sẽ bắt buộc phải đổi mật khẩu mới ở lần đăng nhập kế tiếp.
            </div>
            <div className="flex justify-end pt-2 border-t border-gray-100">
              <button
                type="button"
                id="close-temp-password-btn"
                onClick={() => setResetResult(null)}
                className="px-4 py-2 bg-gray-900 hover:bg-gray-800 text-white text-sm font-semibold rounded-lg"
              >
                Đã lưu, đóng
              </button>
            </div>
          </div>
        )}
      </Modal>

      {/* Delete Confirm */}
      <Modal isOpen={!!deleteTarget} onClose={() => setDeleteTarget(null)} title="Xác nhận xóa" size="sm">
        <p className="text-gray-700">Bạn có chắc muốn xóa người dùng <strong className="text-gray-900">{deleteTarget?.fullName}</strong>?</p>
        <div className="flex justify-end gap-3 pt-4 mt-4 border-t border-gray-100">
          <button id="cancel-delete-btn" onClick={() => setDeleteTarget(null)} className="px-4 py-2 border border-gray-200 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50">Hủy</button>
          <button id="confirm-delete-btn" onClick={handleDelete} disabled={deleting} className="flex items-center gap-1.5 px-4 py-2 bg-red-500 hover:bg-red-600 text-white text-sm font-semibold rounded-lg disabled:opacity-60">
            {deleting ? <><Loader2 size={15} className="spin" /> Đang xóa...</> : 'Xóa'}
          </button>
        </div>
      </Modal>
    </div>
  );
};

export default UsersPage;
