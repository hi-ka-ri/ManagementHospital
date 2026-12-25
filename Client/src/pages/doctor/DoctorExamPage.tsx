import React, { useEffect, useState, useCallback } from 'react';
import {
  Stethoscope, Loader2, Plus, Trash2, ClipboardCheck, Activity,
  AlertTriangle, History, FlaskConical, Upload, FileDown, ChevronDown, ChevronUp, ExternalLink
} from 'lucide-react';
import Badge from '../../components/common/Badge';
import Modal from '../../components/common/Modal';
import { doctorApi, doctorExamApi } from '../../services/api';
import type { Appointment, DoctorExamContext, LabResult, Medicine } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';
import { triggerBlobDownload } from '../../utils/pdfDownload';

interface MedRow {
  medicineId: string;
  quantity: number;
  instruction: string;
}

interface LabRow {
  testName: string;
  resultValue: string;
  unit: string;
  referenceRange: string;
  abnormal: boolean;
  note: string;
  attachmentUrl: string;
}

const BP_REGEX = /^\s*(\d{2,3})\s*\/\s*(\d{2,3})(?:\s*mmhg)?\s*$/i;

const DoctorExamPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [appointments, setAppointments] = useState<Appointment[]>([]);
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [loading, setLoading] = useState(true);

  const [activeAppt, setActiveAppt] = useState<Appointment | null>(null);
  const [context, setContext] = useState<DoctorExamContext | null>(null);
  const [loadingCtx, setLoadingCtx] = useState(false);
  const [showTimeline, setShowTimeline] = useState(false);
  const [saving, setSaving] = useState(false);
  const [uploadingLabIdx, setUploadingLabIdx] = useState<number | null>(null);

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
    allergies: '',
    chronicConditions: '',
    autoCreateMedicationReminders: false,
    chronicMedicationSchedule: true,
    medicationReminderTimes: '07:30,19:30',
  });
  const [medRows, setMedRows] = useState<MedRow[]>([]);
  const [labRows, setLabRows] = useState<LabRow[]>([]);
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

  const openExamModal = async (apt: Appointment) => {
    setActiveAppt(apt);
    setContext(null);
    setShowTimeline(false);
    setErrors({});
    setLoadingCtx(true);
    try {
      const res = await doctorExamApi.getExamContext(apt.id);
      const ctx: DoctorExamContext = res.data?.data ?? res.data;
      setContext(ctx);
      const rec = ctx.currentRecord;
      setForm({
        diagnosis: rec?.diagnosis || '',
        bloodPressure: rec?.bloodPressure || '',
        heartRate: rec?.heartRate != null ? String(rec.heartRate) : '',
        temperature: rec?.temperature != null ? String(rec.temperature) : '',
        spo2: rec?.spo2 != null ? String(rec.spo2) : '',
        weightKg: rec?.weightKg != null ? String(rec.weightKg) : '',
        doctorReview: rec?.doctorReview || '',
        doctorAdvice: rec?.doctorAdvice || '',
        followUpDate: rec?.followUpDate || '',
        allergies: ctx.allergies || '',
        chronicConditions: ctx.chronicConditions || '',
        autoCreateMedicationReminders: false,
        chronicMedicationSchedule: Boolean(ctx.chronicConditions),
        medicationReminderTimes: '07:30,19:30',
      });
      setMedRows(
        rec?.medicines?.map((m) => ({
          medicineId: String(m.medicineId),
          quantity: m.quantity,
          instruction: m.instruction || '',
        })) || []
      );
      setLabRows(
        rec?.labResults?.map((lr: LabResult) => ({
          testName: lr.testName,
          resultValue: lr.resultValue,
          unit: lr.unit || '',
          referenceRange: lr.referenceRange || '',
          abnormal: lr.abnormal,
          note: lr.note || '',
          attachmentUrl: lr.attachmentUrl || '',
        })) || []
      );
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Không thể tải bối cảnh hồ sơ bệnh nhân', 'error');
      setForm({
        diagnosis: '', bloodPressure: '', heartRate: '', temperature: '', spo2: '',
        weightKg: '', doctorReview: '', doctorAdvice: '', followUpDate: '', allergies: '', chronicConditions: '',
        autoCreateMedicationReminders: false, chronicMedicationSchedule: true, medicationReminderTimes: '07:30,19:30',
      });
      setMedRows([]);
      setLabRows([]);
    } finally {
      setLoadingCtx(false);
    }
  };

  const setField = (key: string, val: string) => {
    setForm((p) => ({ ...p, [key]: val }));
    if (errors[key]) setErrors((prev) => ({ ...prev, [key]: '' }));
  };

  const validate = () => {
    const e: Record<string, string> = {};
    if (!form.diagnosis.trim()) e.diagnosis = 'Vui lòng nhập chẩn đoán lâm sàng';
    if (!form.doctorReview.trim()) e.doctorReview = 'Vui lòng nhập nhận xét chi tiết của bác sĩ';

    if (form.bloodPressure.trim()) {
      const m = form.bloodPressure.match(BP_REGEX);
      if (!m) {
        e.bloodPressure = 'Đúng định dạng Tâm thu/Tâm trương (VD: 120/80)';
      } else {
        const sys = Number(m[1]);
        const dia = Number(m[2]);
        if (sys < 70 || sys > 250 || dia < 40 || dia > 150) {
          e.bloodPressure = 'Huyết áp ngoài khoảng (70–250 / 40–150)';
        } else if (sys <= dia) {
          e.bloodPressure = 'Tâm thu phải lớn hơn tâm trương';
        }
      }
    }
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
    labRows.forEach((row, idx) => {
      if (!row.testName.trim()) e[`lab_name_${idx}`] = 'Nhập tên xét nghiệm';
      if (!row.resultValue.trim()) e[`lab_val_${idx}`] = 'Nhập kết quả đo';
    });
    medRows.forEach((row, idx) => {
      if (!row.medicineId) e[`med_${idx}`] = 'Vui lòng chọn thuốc';
      if (row.quantity <= 0) e[`qty_${idx}`] = 'Số lượng phải > 0';
    });
    return e;
  };

  const handleUploadLabFile = async (idx: number, file: File | null) => {
    if (!file) return;
    setUploadingLabIdx(idx);
    try {
      const res = await doctorExamApi.uploadLabAttachment(file);
      const url: string = res.data?.data?.fileUrl ?? res.data?.fileUrl ?? '';
      if (url) {
        setLabRows((prev) => prev.map((r, i) => (i === idx ? { ...r, attachmentUrl: url } : r)));
        addToast('Đã tải lên tệp kết quả xét nghiệm!', 'success');
      }
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Tải tệp kết quả xét nghiệm thất bại', 'error');
    } finally {
      setUploadingLabIdx(null);
    }
  };

  const handleDownloadPrescriptionPdf = async (recordId: number) => {
    try {
      const res = await doctorExamApi.downloadPrescriptionPdf(recordId);
      triggerBlobDownload(res, `DonThuoc-${recordId}.pdf`);
    } catch {
      addToast('Không thể tải đơn thuốc PDF', 'error');
    }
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
        allergies: form.allergies.trim(),
        chronicConditions: form.chronicConditions.trim(),
        autoCreateMedicationReminders: form.autoCreateMedicationReminders,
        chronicMedicationSchedule: form.chronicMedicationSchedule,
        medicationReminderTimes: form.medicationReminderTimes.trim() || '07:30,19:30',
        labResults: labRows.map((l) => ({
          testName: l.testName.trim(),
          resultValue: l.resultValue.trim(),
          unit: l.unit.trim() || undefined,
          referenceRange: l.referenceRange.trim() || undefined,
          abnormal: l.abnormal,
          note: l.note.trim() || undefined,
          attachmentUrl: l.attachmentUrl.trim() || undefined,
        })),
        medicines: medRows.map((r) => ({
          medicineId: Number(r.medicineId),
          quantity: r.quantity,
          instruction: r.instruction.trim() || undefined,
        })),
      });
      addToast('Đã lưu kết quả khám, sinh hiệu, xét nghiệm & đơn thuốc QR! Bệnh nhân có thể xem ngay.', 'success');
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
        <h1 className="text-2xl font-bold text-gray-900">Khám bệnh, Sinh hiệu, Xét nghiệm & Kê đơn (EMR)</h1>
        <p className="text-sm text-gray-500 mt-1">
          Xem nhanh dòng thời gian khám cũ & dị ứng bệnh nhân, ghi nhận chỉ số sinh hiệu chuẩn hóa, kết quả xét nghiệm và kê đơn thuốc điện tử có mã QR.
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
                        <Stethoscope size={14} /> {apt.status === 'COMPLETED' ? 'Xem & Cập nhật EMR' : 'Khám & Ghi nhận xét'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Clinical Exam Modal with Patient Timeline, Allergies, Vitals, Lab Results & Rx */}
      <Modal
        isOpen={!!activeAppt}
        onClose={() => setActiveAppt(null)}
        title={`Phiếu khám EMR — ${activeAppt?.patientName || ''} ${context?.patientCode ? `(${context.patientCode})` : ''}`}
        size="lg"
      >
        {loadingCtx ? (
          <div className="flex justify-center py-12 text-blue-600">
            <Loader2 size={28} className="animate-spin" />
          </div>
        ) : (
          <form onSubmit={handleSaveExam} id="doctor-exam-form" className="space-y-4" noValidate>
            {/* Allergy & Chronic Conditions Alert + Inline Editor */}
            <div className={`rounded-xl p-3.5 border space-y-2.5 ${
              form.allergies ? 'bg-red-50/70 border-red-200' : 'bg-amber-50/60 border-amber-200'
            }`}>
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="text-xs font-bold uppercase tracking-wide text-red-700 flex items-center gap-1.5">
                  <AlertTriangle size={14} /> Dị ứng & Bệnh nền (Mãn tính)
                </div>
                {context && context.timeline.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setShowTimeline((v) => !v)}
                    className="inline-flex items-center gap-1 px-2.5 py-1 bg-white border border-blue-200 text-blue-700 rounded-lg text-xs font-semibold hover:bg-blue-50"
                  >
                    <History size={13} /> Dòng thời gian khám ({context.timeline.length} lần)
                    {showTimeline ? <ChevronUp size={13} /> : <ChevronDown size={13} />}
                  </button>
                )}
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                <div>
                  <label className="block text-[11px] font-semibold text-gray-700 mb-1">Tiền sử dị ứng (thuốc / thức ăn)</label>
                  <input
                    className={inp('allergies')}
                    placeholder="VD: Dị ứng Penicillin, hải sản..."
                    value={form.allergies}
                    onChange={(e) => setField('allergies', e.target.value)}
                  />
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-gray-700 mb-1">Bệnh mãn tính đang theo dõi</label>
                  <input
                    className={inp('chronicConditions')}
                    placeholder="VD: Tăng huyết áp, đái tháo đường type 2..."
                    value={form.chronicConditions}
                    onChange={(e) => setField('chronicConditions', e.target.value)}
                  />
                </div>
              </div>
            </div>

            {/* Collapsible Patient Visit Timeline (Newest first) */}
            {showTimeline && context && context.timeline.length > 0 && (
              <div className="bg-slate-50 border border-slate-200 rounded-xl p-4 space-y-3 max-h-60 overflow-y-auto">
                <div className="text-xs font-bold text-slate-700 uppercase tracking-wide">
                  Lịch sử khám bệnh gần nhất
                </div>
                <div className="relative pl-4 border-l-2 border-blue-200 space-y-3">
                  {context.timeline.map((rec) => (
                    <div key={rec.id} className="relative bg-white rounded-lg p-3 border border-gray-100 text-xs space-y-1">
                      <span className="w-2.5 h-2.5 rounded-full bg-blue-600 absolute -left-[22px] top-3.5 ring-4 ring-slate-50" />
                      <div className="flex flex-wrap justify-between gap-1 text-[11px] text-gray-500">
                        <strong className="text-gray-800">{new Date(rec.createdAt).toLocaleString('vi-VN')}</strong>
                        <span>BS: {rec.doctorName}</span>
                      </div>
                      <div className="font-semibold text-blue-800">Chẩn đoán: {rec.diagnosis}</div>
                      {(rec.bloodPressure || rec.heartRate || rec.temperature || rec.spo2) && (
                        <div className="text-[11px] text-gray-600">
                          Sinh hiệu: {rec.bloodPressure || '—'} | Nhịp tim: {rec.heartRate ?? '—'} | Nhiệt: {rec.temperature ?? '—'}°C | SpO2: {rec.spo2 ?? '—'}%
                        </div>
                      )}
                      {rec.labResults && rec.labResults.length > 0 && (
                        <div className="text-[11px] text-purple-700">
                          Xét nghiệm: {rec.labResults.map((l) => `${l.testName}: ${l.resultValue}${l.unit ? ' ' + l.unit : ''}${l.abnormal ? ' (Bất thường)' : ''}`).join(' • ')}
                        </div>
                      )}
                      {rec.medicines && rec.medicines.length > 0 && (
                        <div className="text-[11px] text-gray-600">
                          Đơn thuốc: {rec.medicines.map((m) => `${m.medicineName} (${m.quantity} ${m.unit})`).join(', ')}
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            )}

            {/* Vitals */}
            <div className="bg-slate-50 rounded-xl p-4 space-y-3">
              <div className="text-xs font-bold uppercase tracking-wide text-gray-600 flex items-center gap-1.5">
                <Activity size={14} className="text-blue-600" /> Chỉ số sinh hiệu (Có kiểm tra khoảng hợp lệ)
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
                <div>
                  <label className="block text-[11px] font-semibold text-gray-600 mb-1">Huyết áp (mmHg)</label>
                  <input
                    className={inp('bloodPressure')}
                    placeholder="120/80"
                    value={form.bloodPressure}
                    onChange={(e) => setField('bloodPressure', e.target.value)}
                  />
                  {errors.bloodPressure && <p className="text-[11px] text-red-500 mt-1">{errors.bloodPressure}</p>}
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-gray-600 mb-1">Nhịp tim (bpm)</label>
                  <input type="number" className={inp('heartRate')} placeholder="78" value={form.heartRate} onChange={(e) => setField('heartRate', e.target.value)} />
                  {errors.heartRate && <p className="text-[11px] text-red-500 mt-1">{errors.heartRate}</p>}
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-gray-600 mb-1">Thân nhiệt (°C)</label>
                  <input type="number" step="0.1" className={inp('temperature')} placeholder="36.8" value={form.temperature} onChange={(e) => setField('temperature', e.target.value)} />
                  {errors.temperature && <p className="text-[11px] text-red-500 mt-1">{errors.temperature}</p>}
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-gray-600 mb-1">SpO2 (%)</label>
                  <input type="number" className={inp('spo2')} placeholder="98" value={form.spo2} onChange={(e) => setField('spo2', e.target.value)} />
                  {errors.spo2 && <p className="text-[11px] text-red-500 mt-1">{errors.spo2}</p>}
                </div>
                <div>
                  <label className="block text-[11px] font-semibold text-gray-600 mb-1">Cân nặng (kg)</label>
                  <input type="number" step="0.1" className={inp('weightKg')} placeholder="60" value={form.weightKg} onChange={(e) => setField('weightKg', e.target.value)} />
                  {errors.weightKg && <p className="text-[11px] text-red-500 mt-1">{errors.weightKg}</p>}
                </div>
              </div>
            </div>

            {/* Diagnosis & Clinical Review */}
            <div className="space-y-3">
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1">Chẩn đoán / Kết luận lâm sàng *</label>
                <input className={inp('diagnosis')} placeholder="VD: Viêm họng cấp / Trào ngược dạ dày thực quản..." value={form.diagnosis} onChange={(e) => setField('diagnosis', e.target.value)} />
                {errors.diagnosis && <p className="text-xs text-red-500 mt-1">{errors.diagnosis}</p>}
              </div>
              <div>
                <label className="block text-xs font-semibold text-gray-700 mb-1">Nhận xét chi tiết của Bác sĩ khám *</label>
                <textarea rows={3} className={inp('doctorReview')} placeholder="Mô tả kết quả thăm khám, diễn tiến bệnh..." value={form.doctorReview} onChange={(e) => setField('doctorReview', e.target.value)} />
                {errors.doctorReview && <p className="text-xs text-red-500 mt-1">{errors.doctorReview}</p>}
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                <div className="sm:col-span-2">
                  <label className="block text-xs font-semibold text-gray-700 mb-1">Lời dặn dò sinh hoạt</label>
                  <input className={inp('doctorAdvice')} placeholder="Chế độ ăn uống, nghỉ ngơi, dấu hiệu cần tái khám sớm..." value={form.doctorAdvice} onChange={(e) => setField('doctorAdvice', e.target.value)} />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-gray-700 mb-1">Ngày hẹn tái khám</label>
                  <input type="date" className={inp('followUpDate')} value={form.followUpDate} onChange={(e) => setField('followUpDate', e.target.value)} />
                </div>
              </div>
            </div>

            {/* Structured Lab Results */}
            <div className="border border-purple-100 bg-purple-50/30 rounded-xl p-4 space-y-3">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold uppercase tracking-wide text-purple-800 flex items-center gap-1.5">
                  <FlaskConical size={14} /> Kết quả Xét nghiệm / Cận lâm sàng ({labRows.length})
                </span>
                <button
                  type="button"
                  onClick={() =>
                    setLabRows((prev) => [
                      ...prev,
                      { testName: '', resultValue: '', unit: '', referenceRange: '', abnormal: false, note: '', attachmentUrl: '' },
                    ])
                  }
                  className="inline-flex items-center gap-1 px-2.5 py-1 bg-purple-600 text-white text-xs font-semibold rounded-lg hover:bg-purple-700"
                >
                  <Plus size={13} /> Thêm xét nghiệm
                </button>
              </div>
              {labRows.map((row, idx) => (
                <div key={idx} className="bg-white rounded-lg p-3 border border-purple-100 space-y-2">
                  <div className="grid grid-cols-1 sm:grid-cols-12 gap-2 items-start">
                    <div className="sm:col-span-4">
                      <input
                        className={inp(`lab_name_${idx}`)}
                        placeholder="Tên xét nghiệm (VD: Glucose máu)"
                        value={row.testName}
                        onChange={(e) => setLabRows((p) => p.map((r, i) => (i === idx ? { ...r, testName: e.target.value } : r)))}
                      />
                      {errors[`lab_name_${idx}`] && <p className="text-[11px] text-red-500 mt-0.5">{errors[`lab_name_${idx}`]}</p>}
                    </div>
                    <div className="sm:col-span-3">
                      <input
                        className={inp(`lab_val_${idx}`)}
                        placeholder="Kết quả (VD: 6.8)"
                        value={row.resultValue}
                        onChange={(e) => setLabRows((p) => p.map((r, i) => (i === idx ? { ...r, resultValue: e.target.value } : r)))}
                      />
                      {errors[`lab_val_${idx}`] && <p className="text-[11px] text-red-500 mt-0.5">{errors[`lab_val_${idx}`]}</p>}
                    </div>
                    <div className="sm:col-span-2">
                      <input
                        className={inp('unit')}
                        placeholder="ĐVT (mmol/L)"
                        value={row.unit}
                        onChange={(e) => setLabRows((p) => p.map((r, i) => (i === idx ? { ...r, unit: e.target.value } : r)))}
                      />
                    </div>
                    <div className="sm:col-span-2">
                      <input
                        className={inp('ref')}
                        placeholder="Tham chiếu"
                        value={row.referenceRange}
                        onChange={(e) => setLabRows((p) => p.map((r, i) => (i === idx ? { ...r, referenceRange: e.target.value } : r)))}
                      />
                    </div>
                    <div className="sm:col-span-1 flex justify-end">
                      <button
                        type="button"
                        onClick={() => setLabRows((p) => p.filter((_, i) => i !== idx))}
                        className="p-2 text-red-500 hover:bg-red-50 rounded-lg"
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  </div>
                  <div className="flex flex-wrap items-center gap-3 text-xs">
                    <label className="inline-flex items-center gap-1.5 font-semibold text-red-700 cursor-pointer">
                      <input
                        type="checkbox"
                        checked={row.abnormal}
                        onChange={(e) => setLabRows((p) => p.map((r, i) => (i === idx ? { ...r, abnormal: e.target.checked } : r)))}
                      />
                      Chỉ số bất thường
                    </label>
                    <input
                      className="flex-1 min-w-[160px] px-2.5 py-1 border border-gray-200 rounded-lg text-xs"
                      placeholder="Ghi chú cận lâm sàng..."
                      value={row.note}
                      onChange={(e) => setLabRows((p) => p.map((r, i) => (i === idx ? { ...r, note: e.target.value } : r)))}
                    />
                    <label className="inline-flex items-center gap-1 px-2.5 py-1 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-lg font-semibold cursor-pointer">
                      {uploadingLabIdx === idx ? <Loader2 size={12} className="animate-spin" /> : <Upload size={12} />}
                      Đính kèm ảnh/PDF
                      <input
                        type="file"
                        accept="image/*,.pdf"
                        className="hidden"
                        onChange={(e) => handleUploadLabFile(idx, e.target.files?.[0] || null)}
                      />
                    </label>
                    {row.attachmentUrl && (
                      <a href={row.attachmentUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-blue-600 hover:underline font-semibold">
                        <ExternalLink size={12} /> Xem tệp
                      </a>
                    )}
                  </div>
                </div>
              ))}

              {medRows.length > 0 && (
                <div className="mt-2 pt-3 border-t border-gray-100 space-y-2 bg-blue-50/40 rounded-lg p-3">
                  <label className="inline-flex items-center gap-2 text-xs font-semibold text-blue-900 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={form.autoCreateMedicationReminders}
                      onChange={(e) => setForm((p) => ({ ...p, autoCreateMedicationReminders: e.target.checked }))}
                    />
                    Tự động tạo lịch nhắc uống thuốc hàng ngày qua Email cho đơn thuốc này
                  </label>
                  {form.autoCreateMedicationReminders && (
                    <div className="flex flex-wrap items-center gap-3 pl-5 text-xs">
                      <label className="inline-flex items-center gap-1.5 text-gray-700 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={form.chronicMedicationSchedule}
                          onChange={(e) => setForm((p) => ({ ...p, chronicMedicationSchedule: e.target.checked }))}
                        />
                        Bệnh mãn tính (nhắc liên tục hàng ngày)
                      </label>
                      <div className="flex items-center gap-1.5">
                        <span className="text-gray-600 font-medium">Giờ nhắc:</span>
                        <input
                          className="px-2.5 py-1 border border-gray-200 rounded-md font-mono text-xs bg-white w-40"
                          value={form.medicationReminderTimes}
                          onChange={(e) => setForm((p) => ({ ...p, medicationReminderTimes: e.target.value }))}
                          placeholder="07:30,19:30"
                        />
                      </div>
                    </div>
                  )}
                </div>
              )}
            </div>

            {/* Prescribed Medicines */}
            <div className="border border-gray-200 rounded-xl p-4 space-y-3">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold uppercase tracking-wide text-gray-600">
                  Kê đơn thuốc (Xuất kho FEFO & Tự tạo mã QR đơn thuốc)
                </span>
                <button
                  type="button"
                  onClick={() => setMedRows((p) => [...p, { medicineId: '', quantity: 1, instruction: '' }])}
                  className="inline-flex items-center gap-1 px-2.5 py-1 bg-blue-50 text-blue-700 text-xs font-semibold rounded-lg hover:bg-blue-100"
                >
                  <Plus size={13} /> Thêm thuốc
                </button>
              </div>
              {medRows.map((row, idx) => (
                <div key={idx} className="grid grid-cols-1 sm:grid-cols-12 gap-2 items-start">
                  <div className="sm:col-span-5">
                    <select
                      className={inp(`med_${idx}`)}
                      value={row.medicineId}
                      onChange={(e) => setMedRows((p) => p.map((r, i) => (i === idx ? { ...r, medicineId: e.target.value } : r)))}
                    >
                      <option value="">-- Chọn thuốc --</option>
                      {medicines.map((m) => (
                        <option key={m.id} value={m.id}>
                          {m.name} (Còn: {m.quantity} {m.unit})
                        </option>
                      ))}
                    </select>
                    {errors[`med_${idx}`] && <p className="text-[11px] text-red-500 mt-0.5">{errors[`med_${idx}`]}</p>}
                  </div>
                  <div className="sm:col-span-2">
                    <input
                      type="number"
                      className={inp(`qty_${idx}`)}
                      value={row.quantity}
                      onChange={(e) => setMedRows((p) => p.map((r, i) => (i === idx ? { ...r, quantity: Number(e.target.value) } : r)))}
                    />
                    {errors[`qty_${idx}`] && <p className="text-[11px] text-red-500 mt-0.5">{errors[`qty_${idx}`]}</p>}
                  </div>
                  <div className="sm:col-span-4">
                    <input
                      className={inp('inst')}
                      placeholder="Sáng 1 viên, tối 1 viên sau ăn"
                      value={row.instruction}
                      onChange={(e) => setMedRows((p) => p.map((r, i) => (i === idx ? { ...r, instruction: e.target.value } : r)))}
                    />
                  </div>
                  <div className="sm:col-span-1 flex justify-end">
                    <button type="button" onClick={() => setMedRows((p) => p.filter((_, i) => i !== idx))} className="p-2 text-red-500 hover:bg-red-50 rounded-lg">
                      <Trash2 size={15} />
                    </button>
                  </div>
                </div>
              ))}

              {medRows.length > 0 && (
                <div className="mt-2 pt-3 border-t border-gray-100 space-y-2 bg-blue-50/40 rounded-lg p-3">
                  <label className="inline-flex items-center gap-2 text-xs font-semibold text-blue-900 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={form.autoCreateMedicationReminders}
                      onChange={(e) => setForm((p) => ({ ...p, autoCreateMedicationReminders: e.target.checked }))}
                    />
                    Tự động tạo lịch nhắc uống thuốc hàng ngày qua Email cho đơn thuốc này
                  </label>
                  {form.autoCreateMedicationReminders && (
                    <div className="flex flex-wrap items-center gap-3 pl-5 text-xs">
                      <label className="inline-flex items-center gap-1.5 text-gray-700 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={form.chronicMedicationSchedule}
                          onChange={(e) => setForm((p) => ({ ...p, chronicMedicationSchedule: e.target.checked }))}
                        />
                        Bệnh mãn tính (nhắc liên tục hàng ngày)
                      </label>
                      <div className="flex items-center gap-1.5">
                        <span className="text-gray-600 font-medium">Giờ nhắc:</span>
                        <input
                          className="px-2.5 py-1 border border-gray-200 rounded-md font-mono text-xs bg-white w-40"
                          value={form.medicationReminderTimes}
                          onChange={(e) => setForm((p) => ({ ...p, medicationReminderTimes: e.target.value }))}
                          placeholder="07:30,19:30"
                        />
                      </div>
                    </div>
                  )}
                </div>
              )}
            </div>

            <div className="flex flex-wrap justify-between items-center gap-2 pt-3 border-t border-gray-100">
              <div>
                {context?.currentRecord && context.currentRecord.medicines && context.currentRecord.medicines.length > 0 && (
                  <button
                    type="button"
                    onClick={() => handleDownloadPrescriptionPdf(context.currentRecord!.id)}
                    className="inline-flex items-center gap-1.5 px-3.5 py-2 bg-teal-50 hover:bg-teal-100 text-teal-700 border border-teal-200 text-xs font-semibold rounded-lg"
                  >
                    <FileDown size={14} /> Xuất Đơn thuốc PDF (có QR)
                  </button>
                )}
              </div>
              <div className="flex gap-2">
                <button type="button" onClick={() => setActiveAppt(null)} className="px-4 py-2 border border-gray-200 text-gray-600 text-sm font-semibold rounded-lg hover:bg-gray-50">
                  Hủy
                </button>
                <button type="submit" disabled={saving} className="inline-flex items-center gap-1.5 px-5 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg disabled:opacity-60">
                  {saving ? <Loader2 size={15} className="animate-spin" /> : <ClipboardCheck size={15} />}
                  Lưu kết quả khám & Kê đơn
                </button>
              </div>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
};

export default DoctorExamPage;
