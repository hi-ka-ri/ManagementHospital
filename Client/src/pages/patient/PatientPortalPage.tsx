import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  UserCheck, Activity, HeartPulse, Thermometer, Wind, Scale,
  Stethoscope, Pill, Bot, Loader2, CalendarClock, DoorOpen, ClipboardCheck,
  FileDown, CreditCard, AlertTriangle, FlaskConical, QrCode, ExternalLink
} from 'lucide-react';
import Badge from '../../components/common/Badge';
import { patientPortalApi } from '../../services/api';
import type { PatientPortalOverview } from '../../types';
import { triggerBlobDownload } from '../../utils/pdfDownload';

const fmtVnd = (n?: number) =>
  typeof n === 'number' ? new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n) : '—';

const PatientPortalPage: React.FC = () => {
  const [overview, setOverview] = useState<PatientPortalOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [explainingId, setExplainingId] = useState<number | null>(null);
  const [explanations, setExplanations] = useState<Record<number, string>>({});
  const [explainErrors, setExplainErrors] = useState<Record<number, string>>({});

  useEffect(() => {
    let mounted = true;
    patientPortalApi
      .getOverview()
      .then((res) => {
        if (!mounted) return;
        setOverview(res.data?.data ?? res.data);
      })
      .catch(() => {
        if (mounted) setError('Không thể tải dữ liệu Cổng Hồ sơ Bệnh nhân.');
      })
      .finally(() => {
        if (mounted) setLoading(false);
      });
    return () => {
      mounted = false;
    };
  }, []);

  const handleDownloadInvoicePdf = async (invoiceCode: string) => {
    try {
      const res = await patientPortalApi.downloadInvoicePdf(invoiceCode);
      triggerBlobDownload(res, `HoaDon-${invoiceCode}.pdf`);
    } catch {
      setError('Không thể tải file PDF hóa đơn lúc này.');
    }
  };

  const handleDownloadCombinedPdf = async (appointmentId: number) => {
    try {
      const res = await patientPortalApi.downloadCombinedInvoicePdf(appointmentId);
      triggerBlobDownload(res, `HoaDonTongHop-${appointmentId}.pdf`);
    } catch {
      setError('Không thể tải file PDF hóa đơn tổng hợp lúc này.');
    }
  };

  const handleDownloadPrescriptionPdf = async (recordId: number) => {
    try {
      const res = await patientPortalApi.downloadPrescriptionPdf(recordId);
      triggerBlobDownload(res, `DonThuoc-${recordId}.pdf`);
    } catch {
      setError('Không thể tải file PDF đơn thuốc lúc này.');
    }
  };

  const handleExplainPrescription = async (recordId: number) => {
    setExplainingId(recordId);
    setExplainErrors((prev) => ({ ...prev, [recordId]: '' }));
    try {
      const res = await patientPortalApi.explainPrescription(recordId);
      const reply: string = res.data?.data?.reply ?? res.data?.reply ?? '';
      setExplanations((prev) => ({ ...prev, [recordId]: reply }));
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setExplainErrors((prev) => ({
        ...prev,
        [recordId]: apiErr.response?.data?.message || 'Không thể giải thích đơn thuốc lúc này.',
      }));
    } finally {
      setExplainingId(null);
    }
  };

  if (loading) {
    return (
      <div className="flex justify-center py-20 text-blue-600">
        <Loader2 size={32} className="animate-spin" />
      </div>
    );
  }

  if (error || !overview) {
    return (
      <div className="p-7 max-w-5xl">
        <div className="bg-red-50 border border-red-200 text-red-700 rounded-xl p-5 text-sm">
          {error || 'Không có dữ liệu hồ sơ.'}
        </div>
      </div>
    );
  }

  return (
    <div className="p-6 sm:p-7 max-w-[1200px] space-y-6 fade-in">
      <div>
        <h1 className="text-2xl font-bold text-gray-900">Cổng Hồ sơ Sức khỏe & Nhận xét của Bác sĩ</h1>
        <p className="text-sm text-gray-500 mt-1">
          Theo dõi trạng thái các đợt khám, chỉ số sinh hiệu, nhận xét lâm sàng của bác sĩ và hướng dẫn uống thuốc an toàn.
        </p>
      </div>

      {/* Patient Administrative Profile Card */}
      <div className="bg-gradient-to-r from-blue-600 to-indigo-700 text-white rounded-2xl p-6 shadow-sm">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-center gap-3.5">
            <div className="w-12 h-12 rounded-xl bg-white/15 flex items-center justify-center">
              <UserCheck size={24} />
            </div>
            <div>
              <div className="text-xs text-blue-100">Hồ sơ bệnh nhân điện tử</div>
              <h2 className="text-xl font-bold">{overview.fullName}</h2>
            </div>
          </div>
          <div className="bg-white/15 backdrop-blur px-4 py-2 rounded-xl text-sm">
            <span className="text-blue-100 text-xs block">Mã bệnh nhân</span>
            <strong className="font-mono text-base tracking-wide">{overview.patientCode}</strong>
          </div>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-5 pt-4 border-t border-white/15 text-xs">
          <div>
            <span className="text-blue-200 block">Số điện thoại / Tài khoản</span>
            <strong className="text-white">{overview.phone || overview.username}</strong>
          </div>
          <div>
            <span className="text-blue-200 block">CCCD / CMND</span>
            <strong className="text-white">{overview.cccd || 'Chưa cập nhật'}</strong>
          </div>
          <div>
            <span className="text-blue-200 block">Ngày sinh / Giới tính</span>
            <strong className="text-white">
              {overview.dateOfBirth ? new Date(overview.dateOfBirth).toLocaleDateString('vi-VN') : '—'}
              {overview.gender ? ` • ${overview.gender}` : ''}
            </strong>
          </div>
          <div>
            <span className="text-blue-200 block">Email</span>
            <strong className="text-white truncate block">{overview.email || '—'}</strong>
          </div>
        </div>

        {(overview.allergies || overview.chronicConditions) && (
          <div className="mt-4 pt-3 border-t border-white/15 flex flex-wrap gap-2 text-xs">
            {overview.allergies && (
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-red-500/25 border border-red-300/40 text-white font-semibold">
                <AlertTriangle size={13} /> Dị ứng: {overview.allergies}
              </span>
            )}
            {overview.chronicConditions && (
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-amber-400/25 border border-amber-200/40 text-white font-semibold">
                <HeartPulse size={13} /> Bệnh nền / Mãn tính: {overview.chronicConditions}
              </span>
            )}
          </div>
        )}
      </div>

      {/* Visits Timeline */}
      <div className="space-y-4">
        <h3 className="text-base font-bold text-gray-900">
          Dòng thời gian khám bệnh — Mới nhất trước ({overview.visits.length} lượt)
        </h3>

        {overview.visits.length === 0 ? (
          <div className="bg-white rounded-2xl border border-gray-100 p-10 text-center text-sm text-gray-500">
            Bạn chưa có đợt khám nào được ghi nhận.
          </div>
        ) : (
          <div className="relative pl-6 border-l-2 border-blue-200 space-y-5">
          {overview.visits.map((visit) => {
            const rec = visit.medicalRecord;
            return (
              <div
                key={visit.appointmentId}
                className="relative bg-white rounded-2xl border border-gray-100 shadow-sm overflow-hidden"
              >
                <span className="w-3.5 h-3.5 rounded-full bg-blue-600 absolute -left-[32px] top-5 ring-4 ring-slate-50" />
                {/* Visit header */}
                <div className="px-6 py-4 bg-slate-50/70 border-b border-gray-100 flex flex-wrap items-center justify-between gap-3">
                  <div className="space-y-0.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-sm font-bold text-gray-900">{visit.specialtyName || 'Khám đa khoa'}</span>
                      {visit.roomNumber && (
                        <span className="inline-flex items-center gap-1 text-xs font-medium text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded-md">
                          <DoorOpen size={12} /> {visit.roomNumber}
                        </span>
                      )}
                      {visit.bookingCode && (
                        <code className="text-xs text-gray-500 bg-white px-2 py-0.5 rounded border border-gray-200">
                          {visit.bookingCode}
                        </code>
                      )}
                    </div>
                    <div className="text-xs text-gray-500">
                      Bác sĩ: <strong className="text-gray-700">{visit.doctorName}</strong> • Thời gian:{' '}
                      <strong className="text-gray-700">
                        {new Date(visit.appointmentTime).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' })}
                      </strong>
                    </div>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge status={visit.appointmentStatus} />
                    {visit.invoiceStatus && <Badge status={visit.invoiceStatus} />}
                    {visit.invoiceCode && (
                      <button
                        type="button"
                        onClick={() => handleDownloadInvoicePdf(visit.invoiceCode!)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 bg-white border border-gray-200 hover:bg-gray-50 text-xs font-semibold text-gray-700 rounded-lg"
                      >
                        <FileDown size={13} /> PDF Phí khám
                      </button>
                    )}
                  </div>
                </div>

                {/* Medicine invoice bar (if doctor prescribed medicines) */}
                {visit.medicineInvoiceCode && (
                  <div className="px-6 py-3 bg-indigo-50/60 border-b border-indigo-100 flex flex-wrap items-center justify-between gap-2 text-xs">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-bold text-indigo-900">Hóa đơn tiền thuốc:</span>
                      <code className="bg-white px-2 py-0.5 rounded border border-indigo-200 font-semibold text-indigo-700">
                        {visit.medicineInvoiceCode}
                      </code>
                      <strong className="text-gray-900">{fmtVnd(visit.medicineInvoiceAmount)}</strong>
                      {visit.medicineInvoiceStatus && <Badge status={visit.medicineInvoiceStatus} />}
                    </div>
                    <div className="flex items-center gap-2">
                      {visit.medicineInvoiceStatus === 'UNPAID' && (
                        <Link
                          to={`/booking/${encodeURIComponent(visit.medicineInvoiceCode)}`}
                          className="inline-flex items-center gap-1 px-3 py-1 bg-indigo-600 hover:bg-indigo-700 text-white font-semibold rounded-lg no-underline"
                        >
                          <CreditCard size={13} /> Thanh toán ngay
                        </Link>
                      )}
                      <button
                        type="button"
                        onClick={() => handleDownloadInvoicePdf(visit.medicineInvoiceCode!)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 bg-white border border-indigo-200 hover:bg-indigo-100 text-indigo-700 font-semibold rounded-lg"
                      >
                        <FileDown size={13} /> PDF thuốc
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDownloadCombinedPdf(visit.appointmentId)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 bg-blue-600 hover:bg-blue-700 text-white font-semibold rounded-lg"
                      >
                        <FileDown size={13} /> PDF Tổng hợp (Khám + Thuốc)
                      </button>
                    </div>
                  </div>
                )}

                <div className="p-6 space-y-5">
                  {visit.symptomDescription && (
                    <div className="text-xs text-gray-600">
                      <span className="font-semibold text-gray-700">Triệu chứng ban đầu:</span> {visit.symptomDescription}
                    </div>
                  )}

                  {!rec ? (
                    <div className="bg-blue-50/60 border border-blue-100 rounded-xl p-4 text-xs text-blue-900">
                      Đợt khám này đang ở trạng thái chờ/đang thăm khám. Ngay khi bác sĩ hoàn tất khám và lưu nhận xét lâm sàng, kết quả sẽ hiển thị tại đây.
                    </div>
                  ) : (
                    <>
                      {/* Vitals grid */}
                      {(rec.bloodPressure || rec.heartRate || rec.temperature || rec.spo2 || rec.weightKg) && (
                        <div>
                          <div className="text-xs font-bold uppercase tracking-wide text-gray-500 mb-2.5 flex items-center gap-1.5">
                            <Activity size={14} className="text-blue-600" /> Chỉ số sinh hiệu
                          </div>
                          <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
                            <div className="bg-slate-50 rounded-xl p-3 border border-gray-100">
                              <div className="text-[11px] text-gray-500 flex items-center gap-1"><Activity size={12} /> Huyết áp</div>
                              <div className="text-sm font-bold text-gray-900 mt-0.5">{rec.bloodPressure || '—'}</div>
                            </div>
                            <div className="bg-slate-50 rounded-xl p-3 border border-gray-100">
                              <div className="text-[11px] text-gray-500 flex items-center gap-1"><HeartPulse size={12} /> Nhịp tim</div>
                              <div className="text-sm font-bold text-gray-900 mt-0.5">{rec.heartRate ? `${rec.heartRate} bpm` : '—'}</div>
                            </div>
                            <div className="bg-slate-50 rounded-xl p-3 border border-gray-100">
                              <div className="text-[11px] text-gray-500 flex items-center gap-1"><Thermometer size={12} /> Thân nhiệt</div>
                              <div className="text-sm font-bold text-gray-900 mt-0.5">{rec.temperature ? `${rec.temperature} °C` : '—'}</div>
                            </div>
                            <div className="bg-slate-50 rounded-xl p-3 border border-gray-100">
                              <div className="text-[11px] text-gray-500 flex items-center gap-1"><Wind size={12} /> SpO2</div>
                              <div className="text-sm font-bold text-gray-900 mt-0.5">{rec.spo2 ? `${rec.spo2}%` : '—'}</div>
                            </div>
                            <div className="bg-slate-50 rounded-xl p-3 border border-gray-100">
                              <div className="text-[11px] text-gray-500 flex items-center gap-1"><Scale size={12} /> Cân nặng</div>
                              <div className="text-sm font-bold text-gray-900 mt-0.5">{rec.weightKg ? `${rec.weightKg} kg` : '—'}</div>
                            </div>
                          </div>
                        </div>
                      )}

                      {/* Diagnosis & Doctor Review */}
                      <div className="bg-emerald-50/60 border border-emerald-200 rounded-xl p-4 space-y-2.5">
                        <div className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wide text-emerald-800">
                          <ClipboardCheck size={15} /> Chẩn đoán & Nhận xét chi tiết của Bác sĩ khám
                        </div>
                        <div className="text-sm text-gray-900">
                          <span className="font-semibold">Kết luận / Chẩn đoán:</span> {rec.diagnosis}
                        </div>
                        {rec.doctorReview && (
                          <div className="text-sm text-gray-800 whitespace-pre-line leading-relaxed">
                            <span className="font-semibold">Nhận xét lâm sàng:</span> {rec.doctorReview}
                          </div>
                        )}
                        {rec.doctorAdvice && (
                          <div className="text-xs text-gray-700 bg-white/80 rounded-lg p-3 border border-emerald-100">
                            <span className="font-semibold text-emerald-800">Lời dặn dò sinh hoạt:</span> {rec.doctorAdvice}
                          </div>
                        )}
                        {rec.followUpDate && (
                          <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-blue-700 bg-blue-50 px-3 py-1 rounded-lg">
                            <CalendarClock size={14} /> Hẹn tái khám ngày:{' '}
                            {new Date(rec.followUpDate).toLocaleDateString('vi-VN')}
                          </div>
                        )}
                      </div>

                      {/* Structured Lab Results */}
                      {rec.labResults && rec.labResults.length > 0 && (
                        <div className="space-y-2.5">
                          <div className="text-xs font-bold uppercase tracking-wide text-purple-700 flex items-center gap-1.5">
                            <FlaskConical size={14} /> Kết quả Xét nghiệm / Cận lâm sàng ({rec.labResults.length})
                          </div>
                          <div className="overflow-x-auto border border-purple-100 rounded-xl">
                            <table className="w-full text-xs">
                              <thead className="bg-purple-50/70 text-purple-800 uppercase">
                                <tr>
                                  <th className="text-left px-3.5 py-2">Tên xét nghiệm</th>
                                  <th className="text-left px-3.5 py-2">Kết quả</th>
                                  <th className="text-left px-3.5 py-2">Khoảng tham chiếu</th>
                                  <th className="text-left px-3.5 py-2">Đánh giá / Ghi chú</th>
                                  <th className="text-right px-3.5 py-2">Tệp</th>
                                </tr>
                              </thead>
                              <tbody>
                                {rec.labResults.map((lr, idx) => (
                                  <tr key={lr.id ?? idx} className="border-t border-purple-50">
                                    <td className="px-3.5 py-2 font-semibold text-gray-900">{lr.testName}</td>
                                    <td className={`px-3.5 py-2 font-bold ${lr.abnormal ? 'text-red-600' : 'text-gray-900'}`}>
                                      {lr.resultValue} {lr.unit || ''}
                                    </td>
                                    <td className="px-3.5 py-2 text-gray-500">{lr.referenceRange || '—'}</td>
                                    <td className="px-3.5 py-2">
                                      {lr.abnormal ? (
                                        <span className="inline-block px-2 py-0.5 rounded-full bg-red-100 text-red-700 font-semibold mr-1.5">Bất thường</span>
                                      ) : (
                                        <span className="inline-block px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 font-semibold mr-1.5">Bình thường</span>
                                      )}
                                      {lr.note && <span className="text-gray-600">{lr.note}</span>}
                                    </td>
                                    <td className="px-3.5 py-2 text-right">
                                      {lr.attachmentUrl ? (
                                        <a href={lr.attachmentUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-blue-600 hover:underline font-semibold">
                                          <ExternalLink size={12} /> Xem
                                        </a>
                                      ) : '—'}
                                    </td>
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>
                        </div>
                      )}

                      {/* Prescribed Medicines + PDF QR + AI Explain */}
                      {rec.medicines && rec.medicines.length > 0 && (
                        <div className="space-y-3">
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <div className="text-xs font-bold uppercase tracking-wide text-gray-500 flex items-center gap-1.5">
                              <Pill size={14} className="text-blue-600" /> Đơn thuốc đã kê ({rec.medicines.length} loại)
                              {rec.prescriptionCode && (
                                <code className="ml-1 px-2 py-0.5 rounded bg-teal-50 text-teal-700 border border-teal-200 font-mono text-[11px] normal-case">
                                  {rec.prescriptionCode}
                                </code>
                              )}
                            </div>
                            <div className="flex flex-wrap items-center gap-2">
                              <button
                                type="button"
                                onClick={() => handleDownloadPrescriptionPdf(rec.id)}
                                className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-teal-600 hover:bg-teal-700 text-white text-xs font-semibold rounded-lg transition-colors"
                              >
                                <FileDown size={14} /> Đơn thuốc PDF (có QR)
                              </button>
                              {rec.prescriptionCode && (
                                <Link
                                  to={`/verify/prescription/${encodeURIComponent(rec.prescriptionCode)}`}
                                  className="inline-flex items-center gap-1 px-2.5 py-1.5 bg-teal-50 hover:bg-teal-100 text-teal-700 border border-teal-200 text-xs font-semibold rounded-lg no-underline"
                                >
                                  <QrCode size={13} /> Xác thực QR
                                </Link>
                              )}
                              <button
                                type="button"
                                onClick={() => handleExplainPrescription(rec.id)}
                                disabled={explainingId === rec.id}
                                className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-indigo-50 hover:bg-indigo-100 text-indigo-700 text-xs font-semibold rounded-lg transition-colors disabled:opacity-60"
                              >
                                {explainingId === rec.id ? (
                                  <><Loader2 size={13} className="animate-spin" /> Đang giải thích...</>
                                ) : (
                                  <><Bot size={14} /> AI Giải thích đơn thuốc</>
                                )}
                              </button>
                            </div>
                          </div>

                          <div className="overflow-x-auto border border-gray-100 rounded-xl">
                            <table className="w-full text-xs">
                              <thead className="bg-gray-50 text-gray-500 uppercase">
                                <tr>
                                  <th className="text-left px-3.5 py-2.5">Tên thuốc</th>
                                  <th className="text-left px-3.5 py-2.5">Số lượng</th>
                                  <th className="text-left px-3.5 py-2.5">Chỉ dẫn của bác sĩ</th>
                                </tr>
                              </thead>
                              <tbody>
                                {rec.medicines.map((m) => (
                                  <tr key={m.id} className="border-t border-gray-100">
                                    <td className="px-3.5 py-2.5 font-semibold text-gray-900">{m.medicineName}</td>
                                    <td className="px-3.5 py-2.5 text-gray-700 whitespace-nowrap">{m.quantity} {m.unit}</td>
                                    <td className="px-3.5 py-2.5 text-gray-700">{m.instruction || 'Theo hướng dẫn bác sĩ'}</td>
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>

                          {explainErrors[rec.id] && (
                            <div className="text-xs text-red-600 bg-red-50 border border-red-200 rounded-lg p-3">
                              {explainErrors[rec.id]}
                            </div>
                          )}

                          {explanations[rec.id] && (
                            <div className="bg-indigo-50/70 border border-indigo-200 rounded-xl p-4 text-xs text-gray-800 whitespace-pre-line leading-relaxed">
                              <div className="flex items-center gap-1.5 font-bold text-indigo-800 mb-1.5">
                                <Stethoscope size={14} /> Giải thích đơn thuốc từ Trợ lý AI (Bám sát chỉ dẫn bác sĩ)
                              </div>
                              {explanations[rec.id]}
                            </div>
                          )}
                        </div>
                      )}
                    </>
                  )}
                </div>
              </div>
            );
          })}
          </div>
        )}
      </div>
    </div>
  );
};

export default PatientPortalPage;
