import React, { useEffect, useState, useCallback } from 'react';
import {
  Pill, Plus, Edit2, Trash2, Mail, Clock, Loader2, Power, History, RefreshCw
} from 'lucide-react';
import Modal from '../../components/common/Modal';
import ToastContainer from '../../components/common/Toast';
import { useToast } from '../../hooks/useToast';
import { medicationReminderApi, notificationApi } from '../../services/api';
import type { EmailNotificationLogItem, MedicationReminderItem } from '../../types';

const inp =
  'w-full px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 bg-white';

const HH_MM_REGEX = /^([01]\d|2[0-3]):[0-5]\d$/;

const MedicationRemindersPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [tab, setTab] = useState<'reminders' | 'emails'>('reminders');
  const [reminders, setReminders] = useState<MedicationReminderItem[]>([]);
  const [emailLogs, setEmailLogs] = useState<EmailNotificationLogItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [sendingTestId, setSendingTestId] = useState<number | null>(null);

  // Modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<MedicationReminderItem | null>(null);
  const today = new Date().toISOString().split('T')[0];
  const [form, setForm] = useState({
    medicineName: '',
    dosageInstruction: '',
    reminderTimes: '07:30,19:30',
    chronic: true,
    startDate: today,
    endDate: '',
    active: true,
  });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [remRes, logRes] = await Promise.all([
        medicationReminderApi.getMyReminders(),
        notificationApi.getMyEmailLogs(),
      ]);
      setReminders(remRes.data?.data ?? remRes.data ?? []);
      setEmailLogs(logRes.data?.data ?? logRes.data ?? []);
    } catch {
      addToast('Không thể tải dữ liệu lịch nhắc uống thuốc', 'error');
    } finally {
      setLoading(false);
    }
  }, [addToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openAdd = () => {
    setEditing(null);
    setForm({
      medicineName: '',
      dosageInstruction: '',
      reminderTimes: '07:30,19:30',
      chronic: true,
      startDate: today,
      endDate: '',
      active: true,
    });
    setErrors({});
    setModalOpen(true);
  };

  const openEdit = (item: MedicationReminderItem) => {
    setEditing(item);
    setForm({
      medicineName: item.medicineName,
      dosageInstruction: item.dosageInstruction,
      reminderTimes: item.reminderTimes,
      chronic: item.chronic,
      startDate: item.startDate,
      endDate: item.endDate || '',
      active: item.active,
    });
    setErrors({});
    setModalOpen(true);
  };

  const validate = () => {
    const e: Record<string, string> = {};
    if (!form.medicineName.trim()) e.medicineName = 'Vui lòng nhập tên thuốc cần nhắc';
    if (!form.dosageInstruction.trim()) e.dosageInstruction = 'Vui lòng nhập hướng dẫn liều dùng';
    const slots = form.reminderTimes.split(',').map((s) => s.trim()).filter(Boolean);
    if (slots.length === 0) {
      e.reminderTimes = 'Vui lòng nhập ít nhất 1 khung giờ (VD: 07:30,19:30)';
    } else if (slots.some((s) => !HH_MM_REGEX.test(s))) {
      e.reminderTimes = 'Khung giờ phải đúng định dạng HH:mm cách nhau dấu phẩy (VD: 07:30,12:00,19:30)';
    }
    if (!form.startDate) e.startDate = 'Vui lòng chọn ngày bắt đầu';
    if (!form.chronic && form.endDate && form.endDate < form.startDate) {
      e.endDate = 'Ngày kết thúc phải >= ngày bắt đầu';
    }
    return e;
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const errs = validate();
    if (Object.keys(errs).length > 0) {
      setErrors(errs);
      return;
    }
    setSaving(true);
    try {
      const payload = {
        medicineName: form.medicineName.trim(),
        dosageInstruction: form.dosageInstruction.trim(),
        reminderTimes: form.reminderTimes.trim(),
        chronic: form.chronic,
        startDate: form.startDate,
        endDate: form.chronic ? null : (form.endDate || null),
        active: form.active,
      };
      if (editing) {
        await medicationReminderApi.updateMyReminder(editing.id, payload);
        addToast('Cập nhật lịch nhắc uống thuốc thành công!', 'success');
      } else {
        await medicationReminderApi.createMyReminder(payload);
        addToast('Đã tạo lịch nhắc uống thuốc tự động qua Email!', 'success');
      }
      setModalOpen(false);
      loadData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Lưu lịch nhắc thất bại', 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleToggle = async (item: MedicationReminderItem) => {
    try {
      await medicationReminderApi.toggleMyReminder(item.id, !item.active);
      addToast(!item.active ? 'Đã bật lại lịch nhắc uống thuốc' : 'Đã tạm dừng lịch nhắc', 'success');
      loadData();
    } catch {
      addToast('Không thể thay đổi trạng thái lịch nhắc', 'error');
    }
  };

  const handleDelete = async (item: MedicationReminderItem) => {
    if (!window.confirm(`Xóa lịch nhắc uống thuốc "${item.medicineName}"?`)) return;
    try {
      await medicationReminderApi.deleteMyReminder(item.id);
      addToast('Đã xóa lịch nhắc uống thuốc', 'success');
      loadData();
    } catch {
      addToast('Xóa lịch nhắc thất bại', 'error');
    }
  };

  const handleSendTest = async (item: MedicationReminderItem) => {
    setSendingTestId(item.id);
    try {
      await medicationReminderApi.sendTestEmailNow(item.id);
      addToast('Đã gửi email nhắc uống thuốc thử & đẩy thông báo Real-time!', 'success');
      loadData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Gửi thử thất bại', 'error');
    } finally {
      setSendingTestId(null);
    }
  };

  const emailTypeLabel: Record<string, string> = {
    MEDICATION_REMINDER: 'Nhắc uống thuốc',
    MEDICAL_RECORD_SUMMARY: 'Kết quả bệnh án',
    APPOINTMENT_REMINDER_24H: 'Nhắc lịch khám 24h',
    FOLLOW_UP_REMINDER_24H: 'Nhắc tái khám 24h',
    APPOINTMENT_STATUS: 'Trạng thái lịch khám',
  };

  return (
    <div className="p-6 sm:p-7 max-w-[1200px] space-y-6 fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Nhắc uống thuốc tự động qua Email (Bệnh mãn tính)</h1>
          <p className="text-sm text-gray-500 mt-1">
            Hệ thống tự động gửi email và thông báo tức thời đúng khung giờ hàng ngày giúp bệnh nhân (đặc biệt bệnh mãn tính) uống thuốc đều đặn theo chỉ định bác sĩ.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={loadData}
            className="p-2 border border-gray-200 bg-white hover:bg-gray-50 rounded-lg text-gray-600"
            title="Làm mới"
          >
            <RefreshCw size={16} className={loading ? 'animate-spin' : ''} />
          </button>
          <button
            type="button"
            id="add-reminder-btn"
            onClick={openAdd}
            className="inline-flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg"
          >
            <Plus size={16} /> Thêm lịch nhắc thuốc
          </button>
        </div>
      </div>

      {/* Tabs */}
      <div className="flex gap-2 border-b border-gray-200 pb-2">
        <button
          type="button"
          onClick={() => setTab('reminders')}
          className={`inline-flex items-center gap-1.5 px-4 py-2 rounded-lg text-sm font-semibold ${
            tab === 'reminders' ? 'bg-blue-600 text-white' : 'bg-white border border-gray-200 text-gray-600 hover:bg-gray-50'
          }`}
        >
          <Pill size={15} /> Lịch nhắc uống thuốc ({reminders.length})
        </button>
        <button
          type="button"
          onClick={() => setTab('emails')}
          className={`inline-flex items-center gap-1.5 px-4 py-2 rounded-lg text-sm font-semibold ${
            tab === 'emails' ? 'bg-blue-600 text-white' : 'bg-white border border-gray-200 text-gray-600 hover:bg-gray-50'
          }`}
        >
          <History size={15} /> Lịch sử Email thông báo ({emailLogs.length})
        </button>
      </div>

      {loading ? (
        <div className="flex justify-center py-16 text-blue-600">
          <Loader2 size={30} className="animate-spin" />
        </div>
      ) : tab === 'reminders' ? (
        reminders.length === 0 ? (
          <div className="bg-white rounded-2xl border border-gray-100 p-12 text-center text-sm text-gray-500 space-y-3">
            <Pill size={36} className="mx-auto text-gray-300" />
            <p>Chưa có lịch nhắc uống thuốc nào. Bấm <strong>Thêm lịch nhắc thuốc</strong> để nhận email nhắc tự động hàng ngày.</p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {reminders.map((r) => (
              <div
                key={r.id}
                className={`bg-white rounded-2xl border p-5 shadow-sm space-y-3 ${
                  r.active ? 'border-blue-100' : 'border-gray-200 opacity-75'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h3 className="text-base font-bold text-gray-900">{r.medicineName}</h3>
                      {r.chronic ? (
                        <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-amber-100 text-amber-800">
                          Bệnh mãn tính • Hàng ngày
                        </span>
                      ) : (
                        <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-blue-50 text-blue-700">
                          Theo đợt điều trị
                        </span>
                      )}
                    </div>
                    <p className="text-xs text-gray-600 mt-1">{r.dosageInstruction}</p>
                  </div>
                  <span className={`px-2 py-0.5 rounded-full text-[11px] font-semibold flex-shrink-0 ${
                    r.active ? 'bg-emerald-50 text-emerald-700' : 'bg-gray-100 text-gray-500'
                  }`}>
                    {r.active ? 'Đang bật' : 'Tạm dừng'}
                  </span>
                </div>

                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <span className="inline-flex items-center gap-1 text-gray-500 font-medium">
                    <Clock size={13} className="text-blue-600" /> Giờ nhắc:
                  </span>
                  {r.reminderTimes.split(',').map((t) => (
                    <span key={t} className="px-2.5 py-0.5 rounded-md bg-blue-50 text-blue-700 font-mono font-bold">
                      {t.trim()}
                    </span>
                  ))}
                </div>

                <div className="text-[11px] text-gray-500 flex flex-wrap justify-between gap-2 pt-2 border-t border-gray-100">
                  <span>
                    Bắt đầu: <strong>{new Date(r.startDate).toLocaleDateString('vi-VN')}</strong>
                    {r.endDate ? ` — Kết thúc: ${new Date(r.endDate).toLocaleDateString('vi-VN')}` : ' — Duy trì liên tục'}
                  </span>
                  {r.createdBy && <span>Thiết lập bởi: {r.createdBy}</span>}
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 pt-2">
                  <button
                    type="button"
                    disabled={sendingTestId === r.id}
                    onClick={() => handleSendTest(r)}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-teal-50 hover:bg-teal-100 text-teal-700 border border-teal-200 text-xs font-semibold rounded-lg disabled:opacity-60"
                  >
                    {sendingTestId === r.id ? <Loader2 size={13} className="animate-spin" /> : <Mail size={13} />}
                    Gửi mail nhắc thử ngay
                  </button>
                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => handleToggle(r)}
                      className="p-1.5 rounded-lg border border-gray-200 hover:bg-gray-50 text-gray-600"
                      title={r.active ? 'Tạm dừng' : 'Bật lại'}
                    >
                      <Power size={14} />
                    </button>
                    <button
                      type="button"
                      onClick={() => openEdit(r)}
                      className="p-1.5 rounded-lg text-blue-600 hover:bg-blue-50"
                      title="Chỉnh sửa"
                    >
                      <Edit2 size={14} />
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDelete(r)}
                      className="p-1.5 rounded-lg text-red-500 hover:bg-red-50"
                      title="Xóa"
                    >
                      <Trash2 size={14} />
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )
      ) : (
        <div className="bg-white rounded-2xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-gray-50 text-xs font-semibold text-gray-500 uppercase">
                <tr>
                  <th className="text-left px-4 py-3">Thời gian</th>
                  <th className="text-left px-4 py-3">Loại email</th>
                  <th className="text-left px-4 py-3">Tiêu đề / Người nhận</th>
                  <th className="text-left px-4 py-3">Trạng thái</th>
                </tr>
              </thead>
              <tbody>
                {emailLogs.length === 0 ? (
                  <tr><td colSpan={4} className="py-12 text-center text-sm text-gray-400">Chưa có email thông báo tự động nào.</td></tr>
                ) : emailLogs.map((l) => (
                  <tr key={l.id} className="border-t border-gray-100">
                    <td className="px-4 py-3 text-xs text-gray-600 whitespace-nowrap">
                      {new Date(l.sentAt).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' })}
                    </td>
                    <td className="px-4 py-3 text-xs font-semibold text-blue-700 whitespace-nowrap">
                      {emailTypeLabel[l.notificationType] || l.notificationType}
                    </td>
                    <td className="px-4 py-3">
                      <div className="text-xs font-semibold text-gray-900">{l.subject}</div>
                      <div className="text-[11px] text-gray-500">{l.recipientEmail}</div>
                      {l.errorMessage && <div className="text-[11px] text-amber-700 mt-0.5">{l.errorMessage}</div>}
                    </td>
                    <td className="px-4 py-3">
                      <span className={`px-2 py-0.5 rounded-full text-xs font-semibold ${
                        l.status === 'SENT' ? 'bg-emerald-50 text-emerald-700'
                          : l.status === 'SKIPPED' ? 'bg-amber-50 text-amber-700'
                          : 'bg-red-50 text-red-700'
                      }`}>
                        {l.status === 'SENT' ? 'Đã gửi SMTP' : l.status === 'SKIPPED' ? 'Đã ghi log (Dev)' : 'Lỗi gửi'}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Modal Add / Edit Reminder */}
      <Modal
        isOpen={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? 'Chỉnh sửa lịch nhắc uống thuốc' : 'Tạo lịch nhắc uống thuốc qua Email'}
      >
        <form onSubmit={handleSave} noValidate className="space-y-4">
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Tên thuốc cần nhắc *</label>
            <input
              className={`${inp} ${errors.medicineName ? 'border-red-500' : ''}`}
              placeholder="VD: Amlodipine 5mg (Huyết áp)"
              value={form.medicineName}
              onChange={(e) => { setForm({ ...form, medicineName: e.target.value }); if (errors.medicineName) setErrors({ ...errors, medicineName: '' }); }}
            />
            {errors.medicineName && <p className="text-xs text-red-500 mt-1">{errors.medicineName}</p>}
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Liều dùng & hướng dẫn bác sĩ *</label>
            <input
              className={`${inp} ${errors.dosageInstruction ? 'border-red-500' : ''}`}
              placeholder="VD: Uống 1 viên sau ăn sáng, không tự ý bỏ liều"
              value={form.dosageInstruction}
              onChange={(e) => { setForm({ ...form, dosageInstruction: e.target.value }); if (errors.dosageInstruction) setErrors({ ...errors, dosageInstruction: '' }); }}
            />
            {errors.dosageInstruction && <p className="text-xs text-red-500 mt-1">{errors.dosageInstruction}</p>}
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Khung giờ nhắc mỗi ngày (HH:mm, cách nhau dấu phẩy) *</label>
            <input
              className={`${inp} font-mono ${errors.reminderTimes ? 'border-red-500' : ''}`}
              placeholder="07:30,12:00,19:30"
              value={form.reminderTimes}
              onChange={(e) => { setForm({ ...form, reminderTimes: e.target.value }); if (errors.reminderTimes) setErrors({ ...errors, reminderTimes: '' }); }}
            />
            {errors.reminderTimes && <p className="text-xs text-red-500 mt-1">{errors.reminderTimes}</p>}
          </div>

          <label className="inline-flex items-center gap-2 text-sm text-gray-800 cursor-pointer">
            <input
              type="checkbox"
              checked={form.chronic}
              onChange={(e) => setForm({ ...form, chronic: e.target.checked })}
            />
            Thuốc điều trị bệnh mãn tính (nhắc đều đặn hàng ngày, không giới hạn ngày kết thúc)
          </label>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Ngày bắt đầu *</label>
              <input
                type="date"
                className={`${inp} ${errors.startDate ? 'border-red-500' : ''}`}
                value={form.startDate}
                onChange={(e) => setForm({ ...form, startDate: e.target.value })}
              />
              {errors.startDate && <p className="text-xs text-red-500 mt-1">{errors.startDate}</p>}
            </div>
            {!form.chronic && (
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1">Ngày kết thúc</label>
                <input
                  type="date"
                  className={`${inp} ${errors.endDate ? 'border-red-500' : ''}`}
                  value={form.endDate}
                  onChange={(e) => setForm({ ...form, endDate: e.target.value })}
                />
                {errors.endDate && <p className="text-xs text-red-500 mt-1">{errors.endDate}</p>}
              </div>
            )}
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalOpen(false)} className="px-4 py-2 border border-gray-200 rounded-lg text-sm">Hủy</button>
            <button type="submit" disabled={saving} className="px-5 py-2 bg-blue-600 text-white rounded-lg text-sm font-semibold disabled:opacity-60">
              {saving ? 'Đang lưu...' : 'Lưu lịch nhắc'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export default MedicationRemindersPage;
