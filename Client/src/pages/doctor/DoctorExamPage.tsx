import React, { useEffect, useState, useCallback } from 'react';
import {
  Stethoscope, Loader2, Plus, Trash2, ClipboardCheck, Activity
} from 'lucide-react';
import Badge from '../../components/common/Badge';
import Modal from '../../components/common/Modal';
import { doctorApi, doctorExamApi } from '../../services/api';
import type { Appointment, Medicine } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';

interface MedRow {
  medicineId: string;
  quantity: number;
  instruction: string;
}

const DoctorExamPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [appointments, setAppointments] = useState<Appointment[]>([]);
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [loading, setLoading] = useState(true);
  const [activeAppt, setActiveAppt] = useState<Appointment | null>(null);
  const [saving, setSaving] = useState(false);

  const [form, setForm] = useState({
    diagnosis: '',
    bloodPressure: '',
    heartRate: '',
    temperature: '',
    spo2: '',
    weightKg: '',
    doctorReview: '',
    doctorAdvice: '',
    followUpDate: '',
  });
  const [medRows, setMedRows] = useState<MedRow[]>([]);
  const [errors, setErrors] = useState<Record<string, string>>({});

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [apptRes, medRes] = await Promise.all([
        doctorExamApi.getExamAppointments(),
        doctorApi.getMedicines(),
      ]);
      setAppointments(apptRes.data?.data ?? apptRes.data ?? []);
      setMedicines(medRes.data?.data ?? medRes.data ?? []);
    } catch {
      addToast('Không thể tải danh sách lịch khám', 'error');
    } finally {
      setLoading(false);
    }
  }, [addToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openExamModal = (apt: Appointment) => {
    setActiveAppt(apt);
    setForm({
      diagnosis: '',
      bloodPressure: '',
      heartRate: '',
      temperature: '',
      spo2: '',
      weightKg: '',
      doctorReview: '',
      doctorAdvice: '',
      followUpDate: '',
    });
    setMedRows([]);
    setErrors({});
  };

  const setField = (key: string, val: string) => {
    setForm((p) => ({ ...p, [key]: val }));
    if (errors[key]) setErrors((prev) => ({ ...prev, [key]: '' }));
  };

  const validate = () => {
    const e: Record<string, string> = {};
    if (!form.diagnosis.trim()) e.diagnosis = 'Vui lòng nhập chẩn đoán lâm sàng';
    if (!form.doctorReview.trim()) e.doctorReview = 'Vui lòng nhập nhận xét chi tiết của bác sĩ';
    if (form.heartRate && (Number(form.heartRate) < 30 || Number(form.heartRate) > 220)) {
      e.heartRate = 'Nhịp tim hợp lệ từ 30 – 220 bpm';
    }
    if (form.temperature && (Number(form.temperature) < 34 || Number(form.temperature) > 43)) {
      e.temperature = 'Thân nhiệt hợp lệ từ 34.0 – 43.0 °C';
    }
    if (form.spo2 && (Number(form.spo2) < 50 || Number(form.spo2) > 100)) {
      e.spo2 = 'SpO2 hợp lệ từ 50 – 100%';
    }
    if (form.weightKg && (Number(form.weightKg) < 1 || Number(form.weightKg) > 300)) {
      e.weightKg = 'Cân nặng hợp lệ từ 1 – 300 kg';
    }
    medRows.forEach((row, idx) => {
      if (!row.medicineId) e[`med_${idx}`] = 'Vui lòng chọn thuốc';
      if (row.quantity <= 0) e[`qty_${idx}`] = 'Số lượng phải > 0';
    });
    return e;
  };

  const handleSaveExam = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeAppt) return;
    const nextErrors = validate();
    if (Object.keys(nextErrors).length > 0) {
      setErrors(nextErrors);
      return;
    }
    setSaving(true);
    try {
      await doctorExamApi.completeExamination(activeAppt.id, {
        diagnosis: form.diagnosis.trim(),
        bloodPressure: form.bloodPressure.trim() || undefined,
        heartRate: form.heartRate ? Number(form.heartRate) : undefined,
        temperature: form.temperature ? Number(form.temperature) : undefined,
        spo2: form.spo2 ? Number(form.spo2) : undefined,
        weightKg: form.weightKg ? Number(form.weightKg) : undefined,
        doctorReview: form.doctorReview.trim(),
        doctorAdvice: form.doctorAdvice.trim() || undefined,
        followUpDate: form.followUpDate || undefined,
        medicines: medRows.map((r) => ({
          medicineId: Number(r.medicineId),
          quantity: r.quantity,
          instruction: r.instruction.trim() || undefined,
        })),
      });
      addToast('Đã lưu kết quả khám, sinh hiệu và nhận xét! Bệnh nhân có thể xem ngay trên Cổng Bệnh nhân.', 'success');
      setActiveAppt(null);
      loadData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Lưu kết quả khám thất bại', 'error');
    } finally {
      setSaving(false);
    }
  };

  const inp = (field: string) =>
    `w-full px-3 py-2 border rounded-lg text-sm outline-none focus:ring-2 transition-all bg-white ${
      errors[field]
        ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
        : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
    }`;

  return (
    <div className="p-6 sm:p-7 max-w-[1280px] space-y-6 fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div>
        <h1 className="text-2xl font-bold text-gray-900">Khám bệnh, Nhập Sinh hiệu & Nhận xét Lâm sàng</h1>
        <p className="text-sm text-gray-500 mt-1">
          Danh sách các lịch hẹn đã xác nhận thanh toán. Ngay khi lưu kết quả, bệnh nhân sẽ nhìn thấy trên Cổng Hồ sơ Bệnh nhân.
        </p>
      </div>

      <div className="bg-white rounded-2xl border border-gray-100 shadow-sm overflow-hidden">
        {loading ? (
          <div className="flex justify-center py-16 text-blue-600">
            <Loader2 size={30} className="animate-spin" />
          </div>
        ) : appointments.length === 0 ? (
          <div className="py-16 text-center text-sm text-gray-400">
            Chưa có lịch hẹn nào đã xác nhận thanh toán.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-gray-50 text-xs font-semibold text-gray-500 uppercase">
                <tr>
                  <th className="text-left px-4 py-3">Mã / Bệnh nhân</th>
                  <th className="text-left px-4 py-3">Giờ khám</th>
                  <th className="text-left px-4 py-3">Triệu chứng ban đầu</th>
                  <th className="text-left px-4 py-3">Trạng thái</th>
                  <th className="text-right px-4 py-3">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {appointments.map((apt) => (
                  <tr key={apt.id} className="border-t border-gray-100 hover:bg-gray-50/50">
                    <td className="px-4 py-3">
                      <div className="font-semibold text-gray-900">{apt.patientName}</div>
                      {apt.bookingCode && <code className="text-xs text-blue-700">{apt.bookingCode}</code>}
                    </td>
                    <td className="px-4 py-3 text-xs text-gray-700 whitespace-nowrap">
                      {new Date(apt.appointmentTime).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' })}
                    </td>
                    <td className="px-4 py-3 text-xs text-gray-600 max-w-xs truncate">{apt.symptomDescription}</td>
                    <td className="px-4 py-3"><Badge status={apt.status} /></td>
                    <td className="px-4 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => openExamModal(apt)}
                        className="inline-flex items-center gap-1.5 px-3.5 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold rounded-lg transition-colors"
                      >
                        <Stethoscope size={14} /> {apt.status === 'COMPLETED' ? 'Cập nhật kết quả' : 'Khám & Ghi nhận xét'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Clinical Exam Modal */}
      <Modal
        isOpen={!!activeAppt}
        onClose={() => setActiveAppt(null)}
        title={`Phiếu khám & Nhận xét — ${activeAppt?.patientName || ''}`}
        size="lg"
      >
        <form onSubmit={handleSaveExam} id="doctor-exam-form" className="space-y-4" noValidate>
          {/* Vitals */}
          <div className="bg-slate-50 rounded-xl p-4 space-y-3">
            <div className="text-xs font-bold uppercase tracking-wide text-gray-600 flex items-center gap-1.5">
              <Activity size={14} className="text-blue-600" /> Chỉ số sinh hiệu
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
              <div>
                <label className="block text-[11px] font-semibold text-gray-600 mb-1">Huyết áp</label>
                <input
                  className={inp('bloodPressure')}
                  placeholder="120/80 mmHg"
                  value={form.bloodPressure}
                  onChange={(e) => setField('bloodPressure', e.target.value)}
                />
              </div>
              <div>
                <label className="block text-[11px] font-semibold text-gray-600 mb-1">Nhịp tim (bpm)</label>
                <input
                  type="number"
                  className={inp('heartRate')}
                  placeholder="78"
                  value={form.heartRate}
                  onChange={(e) => setField('heartRate', e.target.value)}
                />
                {errors.heartRate && <p className="text-[11px] text-red-500 mt-1">{errors.heartRate}</p>}
              </div>
              <div>
                <label className="block text-[11px] font-semibold text-gray-600 mb-1">Thân nhiệt (°C)</label>
                <input
                  type="number"
                  step="0.1"
                  className={inp('temperature')}
                  placeholder="36.8"
                  value={form.temperature}
                  onChange={(e) => setField('temperature', e.target.value)}
                />
                {errors.temperature && <p className="text-[11px] text-red-500 mt-1">{errors.temperature}</p>}
              </div>
              <div>
                <label className="block text-[11px] font-semibold text-gray-600 mb-1">SpO2 (%)</label>
                <input
                  type="number"
                  className={inp('spo2')}
                  placeholder="98"
                  value={form.spo2}
                  onChange={(e) => setField('spo2', e.target.value)}
                />
                {errors.spo2 && <p className="text-[11px] text-red-500 mt-1">{errors.spo2}</p>}
              </div>
              <div>
                <label className="block text-[11px] font-semibold text-gray-600 mb-1">Cân nặng (kg)</label>
                <input
                  type="number"
                  step="0.1"
                  className={inp('weightKg')}
                  placeholder="62"
                  value={form.weightKg}
                  onChange={(e) => setField('weightKg', e.target.value)}
                />
                {errors.weightKg && <p className="text-[11px] text-red-500 mt-1">{errors.weightKg}</p>}
              </div>
            </div>
          </div>

          {/* Diagnosis & Review */}
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Chẩn đoán / Kết luận lâm sàng *</label>
            <input
              className={inp('diagnosis')}
              placeholder="Ví dụ: Viêm dạ dày trào ngược mức độ nhẹ"
              value={form.diagnosis}
              onChange={(e) => setField('diagnosis', e.target.value)}
            />
            {errors.diagnosis && <p className="text-xs text-red-500 mt-1">{errors.diagnosis}</p>}
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Nhận xét chi tiết của Bác sĩ khám *</label>
            <textarea
              rows={3}
              className={inp('doctorReview')}
              placeholder="Ghi nhận tình trạng thực thể, đánh giá diễn tiến sức khỏe..."
              value={form.doctorReview}
              onChange={(e) => setField('doctorReview', e.target.value)}
            />
            {errors.doctorReview && <p className="text-xs text-red-500 mt-1">{errors.doctorReview}</p>}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-gray-700 mb-1">Lời dặn dò sinh hoạt</label>
              <input
                className={inp('doctorAdvice')}
                placeholder="Kiêng đồ chua cay, ngủ đủ giấc, uống nhiều nước ấm..."
                value={form.doctorAdvice}
                onChange={(e) => setField('doctorAdvice', e.target.value)}
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Ngày hẹn tái khám</label>
              <input
                type="date"
                className={inp('followUpDate')}
                value={form.followUpDate}
                onChange={(e) => setField('followUpDate', e.target.value)}
              />
            </div>
          </div>

          {/* Prescriptions */}
          <div className="space-y-2.5 pt-2 border-t border-gray-100">
            <div className="flex items-center justify-between">
              <span className="text-xs font-bold uppercase tracking-wide text-gray-600">Đơn thuốc kê cho bệnh nhân</span>
              <button
                type="button"
                onClick={() => setMedRows((p) => [...p, { medicineId: '', quantity: 1, instruction: '' }])}
                className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-semibold text-blue-600 border border-blue-600 rounded-lg hover:bg-blue-50"
              >
                <Plus size={13} /> Thêm thuốc
              </button>
            </div>
            {medRows.map((row, idx) => (
              <div key={idx} className="grid grid-cols-12 gap-2 items-start bg-slate-50 p-2.5 rounded-xl">
                <div className="col-span-5">
                  <select
                    className={inp(`med_${idx}`)}
                    value={row.medicineId}
                    onChange={(e) => {
                      const v = e.target.value;
                      setMedRows((p) => p.map((r, i) => (i === idx ? { ...r, medicineId: v } : r)));
                      if (errors[`med_${idx}`]) setErrors((prev) => ({ ...prev, [`med_${idx}`]: '' }));
                    }}
                  >
                    <option value="">-- Chọn thuốc --</option>
                    {medicines.map((m) => (
                      <option key={m.id} value={m.id}>
                        {m.name} ({m.unit}, tồn: {m.quantity})
                      </option>
                    ))}
                  </select>
                  {errors[`med_${idx}`] && <p className="text-[11px] text-red-500 mt-0.5">{errors[`med_${idx}`]}</p>}
                </div>
                <div className="col-span-2">
                  <input
                    type="number"
                    className={inp(`qty_${idx}`)}
                    value={row.quantity}
                    onChange={(e) => {
                      const v = Number(e.target.value);
                      setMedRows((p) => p.map((r, i) => (i === idx ? { ...r, quantity: v } : r)));
                      if (errors[`qty_${idx}`]) setErrors((prev) => ({ ...prev, [`qty_${idx}`]: '' }));
                    }}
                  />
                  {errors[`qty_${idx}`] && <p className="text-[11px] text-red-500 mt-0.5">{errors[`qty_${idx}`]}</p>}
                </div>
                <div className="col-span-4">
                  <input
                    className={inp('instruction')}
                    placeholder="Liều dùng, thời điểm uống..."
                    value={row.instruction}
                    onChange={(e) => {
                      const v = e.target.value;
                      setMedRows((p) => p.map((r, i) => (i === idx ? { ...r, instruction: v } : r)));
                    }}
                  />
                </div>
                <div className="col-span-1 flex justify-end pt-1.5">
                  <button
                    type="button"
                    onClick={() => setMedRows((p) => p.filter((_, i) => i !== idx))}
                    className="text-gray-400 hover:text-red-500"
                  >
                    <Trash2 size={15} />
                  </button>
                </div>
              </div>
            ))}
          </div>

          <div className="flex justify-end gap-2.5 pt-3 border-t border-gray-100">
            <button
              type="button"
              onClick={() => setActiveAppt(null)}
              className="px-4 py-2 border border-gray-200 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50"
            >
              Hủy
            </button>
            <button
              type="submit"
              disabled={saving}
              className="inline-flex items-center gap-1.5 px-5 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg disabled:opacity-60"
            >
              {saving ? <><Loader2 size={15} className="animate-spin" /> Đang lưu...</> : <><ClipboardCheck size={15} /> Lưu kết quả khám</>}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export default DoctorExamPage;
