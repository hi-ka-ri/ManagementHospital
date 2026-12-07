import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { ArrowLeft, Download, Paperclip, FileText, Loader2 } from 'lucide-react';
import { doctorApi } from '../../services/api';
import type { MedicalRecord } from '../../types';

const InfoRow = ({ label, value }: { label: string; value: string }) => (
  <div className="py-3 border-b border-gray-50 last:border-0">
    <p className="text-xs font-medium text-gray-400 mb-0.5">{label}</p>
    <p className="text-sm font-medium text-gray-900">{value || '—'}</p>
  </div>
);

const DoctorRecordDetailPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [record, setRecord] = useState<MedicalRecord | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const load = async () => {
      setLoading(true);
      try {
        const res = await doctorApi.getRecordById(Number(id));
        const payload = res.data?.data ?? res.data;
        setRecord(payload);
      } catch {
        setRecord(null);
      } finally {
        setLoading(false);
      }
    };
    load();
  }, [id]);

  if (loading) return <div className="flex justify-center items-center h-64 text-blue-600"><Loader2 size={36} className="animate-spin" /></div>;
  if (!record) return <div className="p-7"><p>Không tìm thấy hồ sơ bệnh án.</p></div>;

  const fmtDate = (s?: string) => {
    if (!s) return '—';
    try { return new Date(s).toLocaleString('vi-VN'); } catch { return s; }
  };

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <button id="back-btn" onClick={() => navigate(-1)} className="inline-flex items-center gap-2 text-sm text-gray-500 hover:text-blue-600 transition-colors mb-2">
          <ArrowLeft size={18} /> Quay lại danh sách
        </button>
        <h1 className="text-2xl font-bold text-gray-900">Chi tiết hồ sơ bệnh án #{record.id}</h1>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-[280px_1fr] gap-5">
        {/* Info card */}
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-5 h-fit">
          <h2 className="text-base font-semibold text-gray-900 mb-3">Thông tin chung</h2>
          <InfoRow label="Bệnh nhân" value={record.patientName} />
          <InfoRow label="Bác sĩ phụ trách" value={record.doctorName} />
          <InfoRow label="Ngày tạo hồ sơ" value={fmtDate(record.createdAt)} />
        </div>

        {/* Detail column */}
        <div className="flex flex-col gap-4">
          {record.symptomDescription && (
            <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-5">
              <h2 className="text-base font-semibold text-gray-900 mb-3">Lý do khám</h2>
              <p className="text-sm leading-relaxed text-gray-700">{record.symptomDescription}</p>
            </div>
          )}

          <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-5">
            <h2 className="text-base font-semibold text-gray-900 mb-3">Chẩn đoán bệnh</h2>
            <p className="text-sm leading-relaxed text-blue-800 font-semibold">{record.diagnosis || '—'}</p>
          </div>

          {record.medicines && record.medicines.length > 0 && (
            <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-5">
              <h2 className="text-base font-semibold text-gray-900 mb-3">Đơn thuốc điều trị</h2>
              <div className="overflow-x-auto border border-gray-100 rounded-lg">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="bg-gray-50/75">
                      <th className="text-left px-4 py-2.5 text-xs font-semibold text-gray-500">Tên thuốc</th>
                      <th className="text-left px-4 py-2.5 text-xs font-semibold text-gray-500">Số lượng</th>
                      <th className="text-left px-4 py-2.5 text-xs font-semibold text-gray-500">Đơn vị</th>
                      <th className="text-left px-4 py-2.5 text-xs font-semibold text-gray-500">Cách dùng</th>
                    </tr>
                  </thead>
                  <tbody>
                    {record.medicines.map((m) => (
                      <tr key={m.id} className="border-t border-gray-50 hover:bg-gray-50/30">
                        <td className="px-4 py-2.5 font-medium text-gray-900">{m.medicineName}</td>
                        <td className="px-4 py-2.5 text-gray-700 font-semibold">{m.quantity}</td>
                        <td className="px-4 py-2.5 text-gray-500">{m.unit}</td>
                        <td className="px-4 py-2.5 text-gray-600 italic">{m.instruction || 'Không có hướng dẫn'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* Attachment */}
          {record.fileUrl && (
            <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-5">
              <h2 className="flex items-center gap-2 text-base font-semibold text-gray-900 mb-4">
                <Paperclip size={18} className="text-blue-600" /> Tài liệu đính kèm
              </h2>
              <div className="flex items-center gap-3 p-3 bg-gray-50 rounded-xl border border-gray-100">
                <div className="text-blue-600 flex-shrink-0">
                  <FileText size={22} />
                </div>
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-medium text-gray-900 truncate">Hồ sơ bệnh án đính kèm</p>
                  <p className="text-xs text-gray-400">Tài liệu hoặc kết quả xét nghiệm</p>
                </div>
                <a
                  id="download-att"
                  href={record.fileUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 border border-blue-200 text-blue-600 text-xs font-semibold rounded-lg hover:bg-blue-50 transition-colors"
                >
                  <Download size={13} /> Xem / Tải xuống
                </a>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default DoctorRecordDetailPage;
