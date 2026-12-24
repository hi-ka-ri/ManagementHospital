import React, { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Loader2, CalendarCheck, Clock } from 'lucide-react';
import { patientApi, publicApi } from '../../services/api';
import type { AvailableSlot } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';

interface Doctor { id: number; fullName: string; specialization?: string; }

const BookAppointmentPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const queryDoctorId = searchParams.get('doctorId') || '';
  const { toasts, addToast, removeToast } = useToast();
  const [doctors, setDoctors] = useState<Doctor[]>([]);
  const [slots, setSlots] = useState<AvailableSlot[]>([]);
  const [loadingSlots, setLoadingSlots] = useState(false);
  const today = new Date().toISOString().split('T')[0];

  const [form, setForm] = useState({
    doctorId: queryDoctorId,
    appointmentDate: today,
    appointmentTime: '',
    reason: '',
  });
  const [loading, setLoading] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    patientApi
      .getDoctors()
      .then((res) => {
        const payload = res.data?.data ?? res.data;
        if (Array.isArray(payload)) setDoctors(payload);
      })
      .catch(() => {});
  }, []);

  useEffect(() => {
    if (!form.doctorId || !form.appointmentDate) {
      setSlots([]);
      return;
    }
    setLoadingSlots(true);
    publicApi
      .getAvailableSlots(Number(form.doctorId), form.appointmentDate)
      .then((res) => {
        setSlots(res.data?.data ?? res.data ?? []);
      })
      .catch(() => setSlots([]))
      .finally(() => setLoadingSlots(false));
  }, [form.doctorId, form.appointmentDate]);

  const validate = () => {
    const e: Record<string, string> = {};
    if (!form.doctorId) e.doctorId = 'Vui lòng chọn bác sĩ';
    if (!form.appointmentDate) e.appointmentDate = 'Vui lòng chọn ngày khám';
    else if (form.appointmentDate < today) e.appointmentDate = 'Không thể chọn ngày trong quá khứ';
    if (!form.appointmentTime) e.appointmentTime = 'Vui lòng chọn một khung giờ trống 30 phút';
    if (!form.reason.trim()) e.reason = 'Vui lòng nhập lý do khám';
    return e;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const errs = validate();
    if (Object.keys(errs).length) { setErrors(errs); return; }
    setLoading(true);
    try {
      await patientApi.createAppointment({
        doctorId: Number(form.doctorId),
        appointmentTime: form.appointmentTime,
        symptomDescription: form.reason.trim(),
      });
      addToast('Đặt lịch thành công!', 'success');
      setTimeout(() => navigate('/patient/appointments'), 1200);
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Đặt lịch thất bại. Vui lòng thử lại.', 'error');
    } finally {
      setLoading(false);
    }
  };

  const handleChange = (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>) => {
    const { name, value } = e.target;
    setForm((p) => ({
      ...p,
      [name]: value,
      ...(name === 'doctorId' || name === 'appointmentDate' ? { appointmentTime: '' } : {}),
    }));
    setErrors((p) => ({ ...p, [name]: '' }));
  };

  const inp = (err?: string) =>
    `w-full px-3 py-2.5 border rounded-lg text-sm text-gray-900 outline-none transition-all bg-white placeholder:text-gray-400 ${
      err
        ? 'border-red-300 focus:border-red-400 focus:ring-2 focus:ring-red-100'
        : 'border-gray-200 focus:border-blue-600 focus:ring-2 focus:ring-blue-100'
    }`;

  return (
    <div className="p-7 max-w-[1280px]">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Đặt lịch khám</h1>
        <p className="text-sm text-gray-500 mt-1">
          Chọn bác sĩ, ngày khám và khung giờ trống 30 phút theo lịch làm việc thực tế của bác sĩ
        </p>
      </div>

      <div className="max-w-2xl mx-auto">
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="flex items-center gap-3 px-6 py-4 border-b border-gray-100">
            <div className="w-9 h-9 rounded-xl bg-blue-50 flex items-center justify-center text-blue-600">
              <CalendarCheck size={20} />
            </div>
            <h2 className="text-base font-semibold text-gray-900">Thông tin đặt lịch</h2>
          </div>

          <div className="p-6">
            <form onSubmit={handleSubmit} id="book-appointment-form" className="space-y-5" noValidate>
              <div>
                <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="book-doctor">
                  Chọn bác sĩ <span className="text-red-500">*</span>
                </label>
                <select
                  id="book-doctor"
                  name="doctorId"
                  className={inp(errors.doctorId)}
                  value={form.doctorId}
                  onChange={handleChange}
                >
                  <option value="">-- Chọn bác sĩ --</option>
                  {doctors.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.fullName}{d.specialization ? ` — ${d.specialization}` : ''}
                    </option>
                  ))}
                </select>
                {errors.doctorId && <p className="text-xs text-red-500 mt-1">{errors.doctorId}</p>}
              </div>

              <div>
                <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="book-date">
                  Ngày khám <span className="text-red-500">*</span>
                </label>
                <input
                  id="book-date"
                  name="appointmentDate"
                  type="date"
                  className={inp(errors.appointmentDate)}
                  value={form.appointmentDate}
                  min={today}
                  onChange={handleChange}
                />
                {errors.appointmentDate && <p className="text-xs text-red-500 mt-1">{errors.appointmentDate}</p>}
              </div>

              <div>
                <label className="block text-[13px] font-medium text-gray-700 mb-1.5 flex items-center gap-1.5">
                  <Clock size={14} /> Khung giờ trống 30 phút <span className="text-red-500">*</span>
                </label>
                {!form.doctorId ? (
                  <p className="text-xs text-gray-400 py-2">Vui lòng chọn bác sĩ để xem khung giờ trống.</p>
                ) : loadingSlots ? (
                  <div className="flex items-center gap-2 text-xs text-blue-600 py-2">
                    <Loader2 size={14} className="animate-spin" /> Đang kiểm tra lịch trống...
                  </div>
                ) : slots.length === 0 ? (
                  <div className="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-lg px-3 py-2.5">
                    Bác sĩ không có ca làm việc hoặc đang nghỉ phép vào ngày này. Vui lòng chọn ngày khác.
                  </div>
                ) : (
                  <div className="grid grid-cols-4 sm:grid-cols-7 gap-2">
                    {slots.map((slot) => {
                      const selected = form.appointmentTime === slot.dateTime;
                      return (
                        <button
                          key={slot.time}
                          type="button"
                          disabled={!slot.available}
                          onClick={() => {
                            setForm((p) => ({ ...p, appointmentTime: slot.dateTime }));
                            setErrors((p) => ({ ...p, appointmentTime: '' }));
                          }}
                          className={`py-2 px-1 rounded-lg text-xs font-semibold border transition-all ${
                            !slot.available
                              ? 'bg-gray-100 text-gray-400 border-gray-100 cursor-not-allowed line-through'
                              : selected
                              ? 'bg-blue-600 text-white border-blue-600 shadow-sm'
                              : 'bg-white text-gray-700 border-gray-200 hover:border-blue-500 hover:text-blue-600'
                          }`}
                        >
                          {slot.time}
                        </button>
                      );
                    })}
                  </div>
                )}
                {errors.appointmentTime && <p className="text-xs text-red-500 mt-1">{errors.appointmentTime}</p>}
              </div>

              <div>
                <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="book-reason">
                  Lý do khám / Triệu chứng <span className="text-red-500">*</span>
                </label>
                <textarea
                  id="book-reason"
                  name="reason"
                  className={`${inp(errors.reason)} resize-none`}
                  rows={4}
                  placeholder="Mô tả triệu chứng hoặc lý do bạn muốn khám..."
                  value={form.reason}
                  onChange={handleChange}
                />
                {errors.reason && <p className="text-xs text-red-500 mt-1">{errors.reason}</p>}
              </div>

              <button
                type="submit"
                id="confirm-booking-btn"
                disabled={loading}
                className="w-full flex items-center justify-center gap-2 py-3 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors disabled:opacity-60 disabled:cursor-not-allowed"
              >
                {loading ? (
                  <><Loader2 size={18} className="animate-spin" /> Đang đặt lịch...</>
                ) : (
                  'Xác nhận đặt lịch'
                )}
              </button>
            </form>
          </div>
        </div>
      </div>
    </div>
  );
};

export default BookAppointmentPage;
