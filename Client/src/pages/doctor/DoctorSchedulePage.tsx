import React, { useEffect, useState, useCallback } from 'react';
import {
  CalendarClock, Plus, Trash2, Save, Loader2, CalendarOff, Sparkles
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { doctorScheduleApi, publicApi } from '../../services/api';
import type { DoctorLeaveItem, DoctorScheduleItem, PublicDoctor } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';

const DAYS = [
  { value: 1, label: 'Thứ 2' },
  { value: 2, label: 'Thứ 3' },
  { value: 3, label: 'Thứ 4' },
  { value: 4, label: 'Thứ 5' },
  { value: 5, label: 'Thứ 6' },
  { value: 6, label: 'Thứ 7' },
  { value: 7, label: 'Chủ nhật' },
];

const TIME_OPTIONS: string[] = [];
for (let h = 7; h <= 20; h++) {
  TIME_OPTIONS.push(`${String(h).padStart(2, '0')}:00`);
  if (h < 20) TIME_OPTIONS.push(`${String(h).padStart(2, '0')}:30`);
}

const inp =
  'w-full px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 bg-white';

const normalizeTime = (t?: string | null) => (t ? t.slice(0, 5) : '08:00');

const DoctorSchedulePage: React.FC = () => {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const { toasts, addToast, removeToast } = useToast();

  const [doctors, setDoctors] = useState<PublicDoctor[]>([]);
  const [selectedDoctorId, setSelectedDoctorId] = useState<number | null>(null);
  const [shifts, setShifts] = useState<DoctorScheduleItem[]>([]);
  const [leaves, setLeaves] = useState<DoctorLeaveItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [savingShifts, setSavingShifts] = useState(false);

  // Add Leave form
  const [leaveDate, setLeaveDate] = useState('');
  const [fullDay, setFullDay] = useState(true);
  const [leaveStart, setLeaveStart] = useState('08:00');
  const [leaveEnd, setLeaveEnd] = useState('11:30');
  const [leaveReason, setLeaveReason] = useState('');
  const [leaveErrors, setLeaveErrors] = useState<Record<string, string>>({});
  const [savingLeave, setSavingLeave] = useState(false);

  useEffect(() => {
    if (!isAdmin) return;
    publicApi.getDoctors().then((res) => {
      const list: PublicDoctor[] = res.data?.data ?? res.data ?? [];
      setDoctors(list);
      if (list.length > 0) {
        setSelectedDoctorId(list[0].id);
      }
    }).catch(() => {
      addToast('Không thể tải danh sách bác sĩ', 'error');
    });
  }, [isAdmin, addToast]);

  const loadData = useCallback(async () => {
    if (isAdmin && !selectedDoctorId) return;
    setLoading(true);
    try {
      const [schedRes, leaveRes] = isAdmin
        ? await Promise.all([
            doctorScheduleApi.getDoctorSchedules(selectedDoctorId!),
            doctorScheduleApi.getDoctorLeaves(selectedDoctorId!),
          ])
        : await Promise.all([
            doctorScheduleApi.getMySchedules(),
            doctorScheduleApi.getMyLeaves(),
          ]);

      const rawShifts: DoctorScheduleItem[] = schedRes.data?.data ?? schedRes.data ?? [];
      setShifts(
        rawShifts.map((s) => ({
          ...s,
          startTime: normalizeTime(s.startTime),
          endTime: normalizeTime(s.endTime),
        }))
      );
      setLeaves(leaveRes.data?.data ?? leaveRes.data ?? []);
    } catch {
      addToast('Không thể tải lịch làm việc và ngày nghỉ', 'error');
    } finally {
      setLoading(false);
    }
  }, [isAdmin, selectedDoctorId, addToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const addShiftRow = (dayOfWeek: number) => {
    setShifts((prev) => [
      ...prev,
      { dayOfWeek, startTime: '08:00', endTime: '11:30', active: true },
    ]);
  };

  const applyDefaultShifts = () => {
    const defaults: DoctorScheduleItem[] = [];
    for (let d = 1; d <= 6; d++) {
      defaults.push({ dayOfWeek: d, startTime: '08:00', endTime: '11:30', active: true });
      defaults.push({ dayOfWeek: d, startTime: '13:30', endTime: '17:00', active: true });
    }
    setShifts(defaults);
  };

  const updateShift = (index: number, patch: Partial<DoctorScheduleItem>) => {
    setShifts((prev) => prev.map((item, idx) => (idx === index ? { ...item, ...patch } : item)));
  };

  const removeShift = (index: number) => {
    setShifts((prev) => prev.filter((_, idx) => idx !== index));
  };

  const handleSaveShifts = async () => {
    for (const s of shifts) {
      if (s.endTime <= s.startTime) {
        addToast('Giờ kết thúc ca phải lớn hơn giờ bắt đầu', 'error');
        return;
      }
    }
    setSavingShifts(true);
    try {
      const payload = shifts.map((s) => ({
        dayOfWeek: s.dayOfWeek,
        startTime: `${s.startTime}:00`,
        endTime: `${s.endTime}:00`,
        active: s.active,
      }));
      if (isAdmin && selectedDoctorId) {
        await doctorScheduleApi.saveDoctorSchedules(selectedDoctorId, payload);
      } else {
        await doctorScheduleApi.saveMySchedules(payload);
      }
      addToast('Đã lưu cấu hình ca làm việc thành công!', 'success');
      loadData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Lưu ca làm việc thất bại', 'error');
    } finally {
      setSavingShifts(false);
    }
  };

  const handleAddLeave = async (e: React.FormEvent) => {
    e.preventDefault();
    const errs: Record<string, string> = {};
    if (!leaveDate) errs.leaveDate = 'Vui lòng chọn ngày nghỉ';
    if (!fullDay && leaveEnd <= leaveStart) {
      errs.leaveEnd = 'Giờ kết thúc nghỉ phải lớn hơn giờ bắt đầu';
    }
    setLeaveErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSavingLeave(true);
    try {
      const payload = {
        leaveDate,
        startTime: fullDay ? null : `${leaveStart}:00`,
        endTime: fullDay ? null : `${leaveEnd}:00`,
        reason: leaveReason.trim() || null,
      };
      if (isAdmin && selectedDoctorId) {
        await doctorScheduleApi.addDoctorLeave(selectedDoctorId, payload);
      } else {
        await doctorScheduleApi.addMyLeave(payload);
      }
      addToast('Đã thêm lịch nghỉ thành công!', 'success');
      setLeaveDate('');
      setLeaveReason('');
      setFullDay(true);
      loadData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Thêm lịch nghỉ thất bại', 'error');
    } finally {
      setSavingLeave(false);
    }
  };

  const handleDeleteLeave = async (leaveId: number) => {
    try {
      if (isAdmin && selectedDoctorId) {
        await doctorScheduleApi.deleteDoctorLeave(selectedDoctorId, leaveId);
      } else {
        await doctorScheduleApi.deleteMyLeave(leaveId);
      }
      addToast('Đã xóa lịch nghỉ', 'success');
      loadData();
    } catch {
      addToast('Không thể xóa lịch nghỉ', 'error');
    }
  };

  return (
    <div className="p-6 sm:p-7 max-w-[1280px] space-y-6 fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Ca làm việc & Ngày nghỉ Bác sĩ</h1>
          <p className="text-sm text-gray-500 mt-1">
            Cấu hình khung giờ khám 30 phút khả dụng theo từng thứ trong tuần và đăng ký ngày nghỉ phép để hệ thống tự động chặn đặt trùng giờ.
          </p>
        </div>

        {isAdmin && (
          <div className="min-w-[260px]">
            <label className="block text-xs font-semibold text-gray-600 mb-1">Chọn bác sĩ quản lý</label>
            <select
              id="admin-schedule-doctor-select"
              className={inp}
              value={selectedDoctorId ?? ''}
              onChange={(e) => setSelectedDoctorId(Number(e.target.value))}
            >
              {doctors.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.fullName} {d.specialtyName ? `— ${d.specialtyName}` : ''}
                </option>
              ))}
            </select>
          </div>
        )}
      </div>

      {loading ? (
        <div className="flex justify-center py-16 text-blue-600">
          <Loader2 size={30} className="animate-spin" />
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left: Weekly Shifts */}
          <div className="lg:col-span-7 bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-gray-100 pb-4">
              <div className="flex items-center gap-2 font-bold text-gray-900">
                <CalendarClock size={18} className="text-blue-600" /> Lịch ca làm việc hàng tuần
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={applyDefaultShifts}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-slate-100 hover:bg-slate-200 text-gray-700 text-xs font-semibold rounded-lg"
                >
                  <Sparkles size={13} /> Mẫu hành chính T2–T7
                </button>
                <button
                  type="button"
                  id="save-doctor-schedule-btn"
                  disabled={savingShifts}
                  onClick={handleSaveShifts}
                  className="inline-flex items-center gap-1.5 px-4 py-1.5 bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold rounded-lg disabled:opacity-60"
                >
                  {savingShifts ? <Loader2 size={14} className="animate-spin" /> : <Save size={14} />}
                  Lưu lịch ca
                </button>
              </div>
            </div>

            <div className="space-y-3">
              {DAYS.map((day) => {
                const dayShifts = shifts
                  .map((s, idx) => ({ s, idx }))
                  .filter((x) => x.s.dayOfWeek === day.value);
                return (
                  <div key={day.value} className="border border-gray-100 rounded-xl p-3.5 bg-slate-50/50">
                    <div className="flex items-center justify-between mb-2">
                      <span className="text-sm font-bold text-gray-900">{day.label}</span>
                      <button
                        type="button"
                        onClick={() => addShiftRow(day.value)}
                        className="inline-flex items-center gap-1 text-xs font-semibold text-blue-600 hover:text-blue-700"
                      >
                        <Plus size={13} /> Thêm ca
                      </button>
                    </div>
                    {dayShifts.length === 0 ? (
                      <p className="text-xs text-gray-400 italic">Nghỉ (không có ca khám trong ngày này)</p>
                    ) : (
                      <div className="space-y-2">
                        {dayShifts.map(({ s, idx }) => (
                          <div key={idx} className="flex flex-wrap items-center gap-2 bg-white p-2 rounded-lg border border-gray-200">
                            <select
                              className="px-2.5 py-1.5 border border-gray-200 rounded-md text-xs font-medium"
                              value={s.startTime}
                              onChange={(e) => updateShift(idx, { startTime: e.target.value })}
                            >
                              {TIME_OPTIONS.map((t) => (
                                <option key={t} value={t}>{t}</option>
                              ))}
                            </select>
                            <span className="text-xs text-gray-400">đến</span>
                            <select
                              className="px-2.5 py-1.5 border border-gray-200 rounded-md text-xs font-medium"
                              value={s.endTime}
                              onChange={(e) => updateShift(idx, { endTime: e.target.value })}
                            >
                              {TIME_OPTIONS.map((t) => (
                                <option key={t} value={t}>{t}</option>
                              ))}
                            </select>
                            <label className="inline-flex items-center gap-1.5 text-xs text-gray-600 ml-2 cursor-pointer">
                              <input
                                type="checkbox"
                                checked={s.active}
                                onChange={(e) => updateShift(idx, { active: e.target.checked })}
                              />
                              Mở đặt
                            </label>
                            <button
                              type="button"
                              onClick={() => removeShift(idx)}
                              className="ml-auto p-1 text-red-500 hover:bg-red-50 rounded"
                              title="Xóa ca"
                            >
                              <Trash2 size={14} />
                            </button>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </div>

          {/* Right: Leaves */}
          <div className="lg:col-span-5 space-y-5">
            <form
              onSubmit={handleAddLeave}
              noValidate
              className="bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-4"
            >
              <div className="flex items-center gap-2 font-bold text-gray-900 border-b border-gray-100 pb-3">
                <CalendarOff size={18} className="text-orange-600" /> Đăng ký ngày nghỉ / bận đột xuất
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1">Ngày nghỉ *</label>
                <input
                  type="date"
                  className={`${inp} ${leaveErrors.leaveDate ? 'border-red-500' : ''}`}
                  value={leaveDate}
                  onChange={(e) => {
                    setLeaveDate(e.target.value);
                    if (leaveErrors.leaveDate) setLeaveErrors((p) => ({ ...p, leaveDate: '' }));
                  }}
                />
                {leaveErrors.leaveDate && <p className="text-xs text-red-500 mt-1">{leaveErrors.leaveDate}</p>}
              </div>

              <label className="inline-flex items-center gap-2 text-sm text-gray-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={fullDay}
                  onChange={(e) => setFullDay(e.target.checked)}
                />
                Nghỉ cả ngày
              </label>

              {!fullDay && (
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-semibold text-gray-700 mb-1">Từ giờ</label>
                    <select className={inp} value={leaveStart} onChange={(e) => setLeaveStart(e.target.value)}>
                      {TIME_OPTIONS.map((t) => <option key={t} value={t}>{t}</option>)}
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-gray-700 mb-1">Đến giờ</label>
                    <select className={inp} value={leaveEnd} onChange={(e) => setLeaveEnd(e.target.value)}>
                      {TIME_OPTIONS.map((t) => <option key={t} value={t}>{t}</option>)}
                    </select>
                    {leaveErrors.leaveEnd && <p className="text-xs text-red-500 mt-1">{leaveErrors.leaveEnd}</p>}
                  </div>
                </div>
              )}

              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1">Lý do nghỉ</label>
                <input
                  className={inp}
                  placeholder="VD: Tham dự hội thảo chuyên khoa, nghỉ phép năm..."
                  value={leaveReason}
                  onChange={(e) => setLeaveReason(e.target.value)}
                />
              </div>

              <button
                type="submit"
                disabled={savingLeave}
                className="w-full inline-flex items-center justify-center gap-1.5 py-2.5 bg-orange-600 hover:bg-orange-700 text-white text-sm font-semibold rounded-xl disabled:opacity-60"
              >
                {savingLeave ? <Loader2 size={15} className="animate-spin" /> : <Plus size={15} />}
                Thêm lịch nghỉ
              </button>
            </form>

            <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-3">
              <h3 className="text-sm font-bold text-gray-900">Danh sách ngày nghỉ đã đăng ký ({leaves.length})</h3>
              {leaves.length === 0 ? (
                <p className="text-xs text-gray-400">Chưa có lịch nghỉ nào.</p>
              ) : (
                <div className="space-y-2 max-h-80 overflow-y-auto">
                  {leaves.map((l) => (
                    <div key={l.id} className="flex items-start justify-between gap-2 p-3 rounded-xl bg-orange-50/60 border border-orange-100 text-xs">
                      <div>
                        <div className="font-bold text-gray-900">
                          {new Date(l.leaveDate).toLocaleDateString('vi-VN')} •{' '}
                          <span className="text-orange-700">
                            {l.fullDay ? 'Nghỉ cả ngày' : `${normalizeTime(l.startTime)} – ${normalizeTime(l.endTime)}`}
                          </span>
                        </div>
                        {l.reason && <div className="text-gray-600 mt-0.5">{l.reason}</div>}
                      </div>
                      <button
                        type="button"
                        onClick={() => handleDeleteLeave(l.id)}
                        className="p-1 text-red-500 hover:bg-red-100 rounded"
                        title="Xóa ngày nghỉ"
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default DoctorSchedulePage;
