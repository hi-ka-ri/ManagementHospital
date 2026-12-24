import React, { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  CalendarCheck, Clock, QrCode, Banknote, Loader2, ShieldCheck, DoorOpen
} from 'lucide-react';
import PublicHeader from '../../components/Layout/PublicHeader';
import { publicApi } from '../../services/api';
import type { AvailableSlot, BookingType, PaymentMethod, PublicDoctor, SpecialtyItem } from '../../types';

const fmtVnd = (n?: number) =>
  typeof n === 'number' ? new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n) : '—';

const PublicBookingPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const initialSpecialtyId = searchParams.get('specialtyId') || '';
  const initialSymptoms = searchParams.get('symptoms') || '';

  const today = new Date().toISOString().split('T')[0];

  const [specialties, setSpecialties] = useState<SpecialtyItem[]>([]);
  const [doctors, setDoctors] = useState<PublicDoctor[]>([]);
  const [slots, setSlots] = useState<AvailableSlot[]>([]);
  const [loadingSlots, setLoadingSlots] = useState(false);

  const [form, setForm] = useState({
    specialtyId: initialSpecialtyId,
    doctorId: '',
    appointmentDate: today,
    appointmentTime: '',
    bookingType: 'ONLINE' as BookingType,
    paymentMethod: 'QR_TRANSFER' as PaymentMethod,
    fullName: '',
    phone: '',
    cccd: '',
    dateOfBirth: '',
    gender: 'Nam',
    email: '',
    symptoms: initialSymptoms,
  });

  const [errors, setErrors] = useState<Record<string, string>>({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    publicApi.getSpecialties().then((res) => {
      const list: SpecialtyItem[] = res.data?.data ?? res.data ?? [];
      setSpecialties(list);
    }).catch(() => {});
  }, []);

  useEffect(() => {
    if (!form.specialtyId) {
      setDoctors([]);
      return;
    }
    publicApi.getDoctors(Number(form.specialtyId)).then((res) => {
      const list: PublicDoctor[] = res.data?.data ?? res.data ?? [];
      setDoctors(list);
      setForm((prev) => ({
        ...prev,
        doctorId: list.some((d) => String(d.id) === prev.doctorId) ? prev.doctorId : (list[0] ? String(list[0].id) : ''),
        appointmentTime: '',
      }));
    }).catch(() => setDoctors([]));
  }, [form.specialtyId]);

  useEffect(() => {
    if (!form.doctorId || !form.appointmentDate) {
      setSlots([]);
      return;
    }
    setLoadingSlots(true);
    publicApi.getAvailableSlots(Number(form.doctorId), form.appointmentDate)
      .then((res) => {
        const list: AvailableSlot[] = res.data?.data ?? res.data ?? [];
        setSlots(list);
      })
      .catch(() => setSlots([]))
      .finally(() => setLoadingSlots(false));
  }, [form.doctorId, form.appointmentDate]);

  const selectedSpecialty = specialties.find((s) => String(s.id) === form.specialtyId);
  const selectedDoctor = doctors.find((d) => String(d.id) === form.doctorId);
  const fee = selectedDoctor?.consultationFee ?? selectedSpecialty?.consultationFee;

  const setField = (name: string, value: string) => {
    setForm((prev) => ({ ...prev, [name]: value }));
    if (errors[name]) setErrors((prev) => ({ ...prev, [name]: '' }));
  };

  const selectFlow = (type: BookingType) => {
    setForm((prev) => ({
      ...prev,
      bookingType: type,
      paymentMethod: type === 'ONLINE' ? 'QR_TRANSFER' : 'CASH',
    }));
  };

  const validate = () => {
    const e: Record<string, string> = {};
    if (!form.specialtyId) e.specialtyId = 'Vui lòng chọn chuyên khoa khám';
    if (!form.doctorId) e.doctorId = 'Vui lòng chọn bác sĩ phụ trách';
    if (!form.appointmentDate) e.appointmentDate = 'Vui lòng chọn ngày khám';
    else if (form.appointmentDate < today) e.appointmentDate = 'Không thể chọn ngày trong quá khứ';
    if (!form.appointmentTime) e.appointmentTime = 'Vui lòng chọn một khung giờ trống 30 phút';
    if (!form.fullName.trim()) e.fullName = 'Vui lòng nhập họ tên bệnh nhân';
    if (!form.phone.trim()) e.phone = 'Vui lòng nhập số điện thoại';
    else if (!/^(0[35789])[0-9]{8}$/.test(form.phone.trim())) e.phone = 'Số điện thoại không hợp lệ (10 chữ số bắt đầu bằng 0)';
    if (!form.cccd.trim()) e.cccd = 'Vui lòng nhập số CCCD/CMND';
    else if (!/^[0-9]{9,12}$/.test(form.cccd.trim())) e.cccd = 'Số CCCD phải gồm 9 đến 12 chữ số';
    if (!form.dateOfBirth) e.dateOfBirth = 'Vui lòng chọn ngày sinh';
    if (!form.gender) e.gender = 'Vui lòng chọn giới tính';
    if (form.email.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      e.email = 'Email không hợp lệ';
    }
    if (!form.symptoms.trim()) e.symptoms = 'Vui lòng mô tả triệu chứng hoặc lý do khám';
    return e;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setApiError('');
    const nextErrors = validate();
    if (Object.keys(nextErrors).length > 0) {
      setErrors(nextErrors);
      return;
    }
    setSubmitting(true);
    try {
      const res = await publicApi.createBooking({
        specialtyId: Number(form.specialtyId),
        doctorId: Number(form.doctorId),
        appointmentTime: form.appointmentTime,
        bookingType: form.bookingType,
        paymentMethod: form.paymentMethod,
        fullName: form.fullName.trim(),
        phone: form.phone.trim(),
        cccd: form.cccd.trim(),
        dateOfBirth: form.dateOfBirth,
        gender: form.gender,
        email: form.email.trim() || undefined,
        symptoms: form.symptoms.trim(),
      });
      const booking = res.data?.data ?? res.data;
      navigate(`/booking/${booking.bookingCode}`, { state: { booking } });
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setApiError(apiErr.response?.data?.message || 'Đặt lịch thất bại. Vui lòng kiểm tra lại thông tin.');
    } finally {
      setSubmitting(false);
    }
  };

  const inp = (field: string) =>
    `w-full px-3 py-2.5 border rounded-lg text-sm text-gray-900 bg-white outline-none focus:ring-2 transition-all placeholder:text-gray-400 ${
      errors[field]
        ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
        : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
    }`;

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      <PublicHeader />

      <main className="max-w-4xl mx-auto px-4 sm:px-6 py-9 flex-1 w-full">
        <div className="mb-6">
          <h1 className="text-2xl font-bold text-gray-900">Đăng ký Lịch khám & Xuất Hóa đơn</h1>
          <p className="text-sm text-gray-500 mt-1">
            Điền thông tin bệnh nhân, chọn khung giờ trống 30 phút và hình thức thanh toán. Tài khoản bệnh nhân sẽ được cấp ngay sau khi thanh toán thành công.
          </p>
        </div>

        <form onSubmit={handleSubmit} id="public-booking-form" className="space-y-6" noValidate>
          {apiError && (
            <div className="px-4 py-3 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm font-medium">
              {apiError}
            </div>
          )}

          {/* Section 1: Specialty, Doctor & 30-min Slot */}
          <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-4">
            <h2 className="text-base font-bold text-gray-900 flex items-center gap-2">
              <CalendarCheck size={18} className="text-blue-600" /> 1. Chọn Chuyên khoa, Bác sĩ & Khung giờ 30 phút
            </h2>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Chuyên khoa *</label>
                <select
                  id="booking-specialty"
                  className={inp('specialtyId')}
                  value={form.specialtyId}
                  onChange={(e) => setField('specialtyId', e.target.value)}
                >
                  <option value="">-- Chọn chuyên khoa --</option>
                  {specialties.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name} ({s.roomNumber}) — {fmtVnd(s.consultationFee)}
                    </option>
                  ))}
                </select>
                {errors.specialtyId && <p className="text-xs text-red-500 mt-1">{errors.specialtyId}</p>}
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Bác sĩ phụ trách *</label>
                <select
                  id="booking-doctor"
                  className={inp('doctorId')}
                  value={form.doctorId}
                  onChange={(e) => {
                    setField('doctorId', e.target.value);
                    setForm((p) => ({ ...p, appointmentTime: '' }));
                  }}
                  disabled={!form.specialtyId}
                >
                  <option value="">-- Chọn bác sĩ --</option>
                  {doctors.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.degree ? `${d.degree} ` : ''}{d.fullName} ({d.experienceYears} năm KN)
                    </option>
                  ))}
                </select>
                {errors.doctorId && <p className="text-xs text-red-500 mt-1">{errors.doctorId}</p>}
              </div>
            </div>

            {selectedSpecialty && (
              <div className="flex flex-wrap items-center gap-3 text-xs bg-blue-50/70 border border-blue-100 rounded-xl px-4 py-2.5 text-blue-900">
                <span className="inline-flex items-center gap-1 font-semibold">
                  <DoorOpen size={14} /> {selectedDoctor?.roomNumber || selectedSpecialty.roomNumber}
                </span>
                <span>•</span>
                <span>Phí khám: <strong>{fmtVnd(fee)}</strong></span>
              </div>
            )}

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 items-start">
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Ngày khám *</label>
                <input
                  id="booking-date"
                  type="date"
                  className={inp('appointmentDate')}
                  value={form.appointmentDate}
                  min={today}
                  onChange={(e) => {
                    setField('appointmentDate', e.target.value);
                    setForm((p) => ({ ...p, appointmentTime: '' }));
                  }}
                />
                {errors.appointmentDate && <p className="text-xs text-red-500 mt-1">{errors.appointmentDate}</p>}
              </div>

              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-gray-700 mb-1.5 flex items-center gap-1.5">
                  <Clock size={14} /> Khung giờ trống 30 phút *
                </label>
                {!form.doctorId ? (
                  <div className="text-xs text-gray-400 py-2.5">Vui lòng chọn chuyên khoa và bác sĩ để xem khung giờ trống.</div>
                ) : loadingSlots ? (
                  <div className="flex items-center gap-2 text-xs text-blue-600 py-2.5">
                    <Loader2 size={15} className="animate-spin" /> Đang kiểm tra lịch trống...
                  </div>
                ) : slots.length === 0 ? (
                  <div className="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-xl px-3.5 py-2.5">
                    Bác sĩ không có ca làm việc hoặc đang nghỉ phép vào ngày này. Vui lòng chọn ngày khám khác.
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
                          onClick={() => setField('appointmentTime', slot.dateTime)}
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
            </div>
          </div>

          {/* Section 2: Patient Info */}
          <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-4">
            <h2 className="text-base font-bold text-gray-900">2. Thông tin hành chính Bệnh nhân</h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Họ và tên đầy đủ *</label>
                <input
                  id="booking-fullname"
                  className={inp('fullName')}
                  placeholder="Nguyễn Văn An"
                  value={form.fullName}
                  onChange={(e) => setField('fullName', e.target.value)}
                />
                {errors.fullName && <p className="text-xs text-red-500 mt-1">{errors.fullName}</p>}
              </div>
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Số điện thoại (dùng làm tên đăng nhập sau thanh toán) *</label>
                <input
                  id="booking-phone"
                  type="tel"
                  className={inp('phone')}
                  placeholder="0901234567"
                  value={form.phone}
                  onChange={(e) => setField('phone', e.target.value)}
                />
                {errors.phone && <p className="text-xs text-red-500 mt-1">{errors.phone}</p>}
              </div>
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Số CCCD / CMND *</label>
                <input
                  id="booking-cccd"
                  className={inp('cccd')}
                  placeholder="079099001234"
                  value={form.cccd}
                  onChange={(e) => setField('cccd', e.target.value)}
                />
                {errors.cccd && <p className="text-xs text-red-500 mt-1">{errors.cccd}</p>}
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-gray-700 mb-1.5">Ngày sinh *</label>
                  <input
                    id="booking-dob"
                    type="date"
                    className={inp('dateOfBirth')}
                    value={form.dateOfBirth}
                    onChange={(e) => setField('dateOfBirth', e.target.value)}
                  />
                  {errors.dateOfBirth && <p className="text-xs text-red-500 mt-1">{errors.dateOfBirth}</p>}
                </div>
                <div>
                  <label className="block text-xs font-semibold text-gray-700 mb-1.5">Giới tính *</label>
                  <select
                    id="booking-gender"
                    className={inp('gender')}
                    value={form.gender}
                    onChange={(e) => setField('gender', e.target.value)}
                  >
                    <option value="Nam">Nam</option>
                    <option value="Nữ">Nữ</option>
                    <option value="Khác">Khác</option>
                  </select>
                  {errors.gender && <p className="text-xs text-red-500 mt-1">{errors.gender}</p>}
                </div>
              </div>
              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Email nhận phiếu khám & tài khoản (không bắt buộc)</label>
                <input
                  id="booking-email"
                  type="email"
                  className={inp('email')}
                  placeholder="email@example.com"
                  value={form.email}
                  onChange={(e) => setField('email', e.target.value)}
                />
                {errors.email && <p className="text-xs text-red-500 mt-1">{errors.email}</p>}
              </div>
              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-gray-700 mb-1.5">Triệu chứng / Lý do khám *</label>
                <textarea
                  id="booking-symptoms"
                  rows={3}
                  className={inp('symptoms')}
                  placeholder="Mô tả ngắn gọn triệu chứng hiện tại để bác sĩ chuẩn bị trước..."
                  value={form.symptoms}
                  onChange={(e) => setField('symptoms', e.target.value)}
                />
                {errors.symptoms && <p className="text-xs text-red-500 mt-1">{errors.symptoms}</p>}
              </div>
            </div>
          </div>

          {/* Section 3: Dual Payment Flow */}
          <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-4">
            <h2 className="text-base font-bold text-gray-900">3. Chọn Hình thức Đặt lịch & Thanh toán Hóa đơn</h2>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <button
                type="button"
                id="choose-online-qr"
                onClick={() => selectFlow('ONLINE')}
                className={`text-left p-4 rounded-xl border-2 transition-all ${
                  form.bookingType === 'ONLINE'
                    ? 'border-blue-600 bg-blue-50/60'
                    : 'border-gray-200 hover:border-blue-300 bg-white'
                }`}
              >
                <div className="flex items-center gap-2.5 font-bold text-gray-900 text-sm">
                  <QrCode size={18} className="text-blue-600" /> Đặt lịch Online — Chuyển khoản QR
                </div>
                <p className="text-xs text-gray-600 mt-1.5 leading-relaxed">
                  Sinh mã <strong>VietQR</strong> kèm nội dung chuyển khoản và giữ chỗ <strong>15 phút</strong>. Thanh toán xong nhận ngay tài khoản Hồ sơ Bệnh nhân để đăng nhập.
                </p>
              </button>

              <button
                type="button"
                id="choose-counter-cash"
                onClick={() => selectFlow('AT_COUNTER')}
                className={`text-left p-4 rounded-xl border-2 transition-all ${
                  form.bookingType === 'AT_COUNTER'
                    ? 'border-emerald-600 bg-emerald-50/60'
                    : 'border-gray-200 hover:border-emerald-300 bg-white'
                }`}
              >
                <div className="flex items-center gap-2.5 font-bold text-gray-900 text-sm">
                  <Banknote size={18} className="text-emerald-600" /> Đặt lịch Tại quầy — Tiền mặt
                </div>
                <p className="text-xs text-gray-600 mt-1.5 leading-relaxed">
                  Nhận <strong>Mã đặt lịch & QR Check-in</strong>. Thanh toán tiền mặt tại quầy lễ tân trước giờ hẹn 15 phút để được kích hoạt tài khoản bệnh nhân.
                </p>
              </button>
            </div>

            <div className="flex items-start gap-2 text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-xl p-3">
              <ShieldCheck size={15} className="mt-0.5 flex-shrink-0 text-amber-600" />
              <span>
                <strong>Lưu ý quan trọng:</strong> Ngay sau bước đặt lịch, hóa đơn ở trạng thái <strong>Chưa thanh toán (UNPAID)</strong> nên tài khoản bệnh nhân <strong>chưa được cấp</strong>. Hệ thống chỉ tự động khởi tạo tài khoản khi hóa đơn chuyển sang <strong>Đã thanh toán (PAID)</strong>.
              </span>
            </div>
          </div>

          <div className="flex items-center justify-between gap-4">
            <div className="text-sm text-gray-600">
              Tổng phí khám: <strong className="text-lg text-blue-700">{fmtVnd(fee)}</strong>
            </div>
            <button
              type="submit"
              id="public-booking-submit"
              disabled={submitting}
              className="inline-flex items-center gap-2 px-6 py-3 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-xl shadow-sm transition-colors disabled:opacity-60"
            >
              {submitting ? <><Loader2 size={17} className="animate-spin" /> Đang xuất hóa đơn...</> : 'Xác nhận đặt lịch & Xuất hóa đơn'}
            </button>
          </div>
        </form>
      </main>
    </div>
  );
};

export default PublicBookingPage;
