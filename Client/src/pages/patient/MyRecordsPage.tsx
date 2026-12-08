import React, { useState, useEffect, useCallback } from 'react';
import { Download, ChevronDown, ChevronUp, Paperclip, Loader2, Search, FileText } from 'lucide-react';
import { patientApi } from '../../services/api';
import type { MedicalRecord } from '../../types';

const MyRecordsPage: React.FC = () => {
  const [records, setRecords] = useState<MedicalRecord[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [dateFrom, setDateFrom] = useState('');
  const [dateTo, setDateTo] = useState('');
  const [expandedId, setExpandedId] = useState<number | null>(null);

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      const res = await patientApi.getRecords({ page: 0, size: 50 });
      const payload = res.data?.data ?? res.data;
      const list = Array.isArray(payload) ? payload : (payload?.content ?? []);
      setRecords(list);
    } catch { /* ignore */ } finally { setLoading(false); }
  }, []);

  useEffect(() => { fetchData(); }, [fetchData]);

  const filtered = records.filter((r) => {
    const q = search.toLowerCase();
    return (
      (!search || r.doctorName.toLowerCase().includes(q) || r.diagnosis.toLowerCase().includes(q)) &&
      (!dateFrom || (r.createdAt && r.createdAt >= dateFrom)) &&
      (!dateTo || (r.createdAt && r.createdAt <= dateTo + 'T23:59:59'))
    );
  });

  const inp = 'px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 transition-all bg-white';

  const fmtDate = (s?: string) => {
    if (!s) return '—';
    try { return new Date(s).toLocaleDateString('vi-VN'); } catch { return s; }
  };

  return (
    <div className="p-7 max-w-[1280px]">
      {/* Header */}
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Hồ sơ bệnh án của tôi</h1>
        <p className="text-sm text-gray-500 mt-1">Lịch sử kết quả khám của bạn</p>
      </div>

      {/* Toolbar */}
      <div className="flex flex-wrap gap-3 mb-5">
        <div className="relative flex items-center flex-1 min-w-[200px]">
          <input
            id="myrecords-search"
            className={`${inp} w-full pr-10`}
            placeholder="Tìm bác sĩ, chẩn đoán..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <Search size={16} className="absolute right-3 text-gray-400 pointer-events-none" />
        </div>
        <input
          id="myrecords-date-from"
          type="date"
          className={inp}
          value={dateFrom}
          onChange={(e) => setDateFrom(e.target.value)}
        />
        <input
          id="myrecords-date-to"
          type="date"
          className={inp}
          value={dateTo}
          onChange={(e) => setDateTo(e.target.value)}
        />
      </div>

      {loading ? (
        <div className="flex justify-center py-16 text-blue-600">
          <Loader2 size={32} className="animate-spin" />
        </div>
      ) : filtered.length === 0 ? (
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm flex flex-col items-center gap-3 py-16 text-gray-400">
          <FileText size={40} className="opacity-30" />
          <p className="text-sm">Chưa có hồ sơ bệnh án nào</p>
        </div>
      ) : (
        <div className="flex flex-col gap-3">
          {filtered.map((r) => (
            <div
              key={r.id}
              className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden"
            >
              {/* Record header — clickable */}
              <div
                id={`record-toggle-${r.id}`}
                className="flex items-center justify-between px-5 py-4 cursor-pointer hover:bg-gray-50/60 transition-colors"
                onClick={() => setExpandedId(expandedId === r.id ? null : r.id)}
              >
                <div className="flex items-center gap-3 flex-wrap">
                  <span className="text-sm font-semibold text-blue-700 bg-blue-50 px-2.5 py-1 rounded-lg">
                    {fmtDate(r.createdAt)}
                  </span>
                  <span className="text-gray-300 hidden sm:block">•</span>
                  <span className="text-sm font-medium text-gray-700">{r.doctorName}</span>
                  {r.fileUrl && (
                    <span className="inline-flex items-center gap-1 text-xs text-blue-600 bg-blue-50 px-2 py-0.5 rounded-full font-medium">
                      <Paperclip size={11} /> Có tài liệu đính kèm
                    </span>
                  )}
                </div>
                <div className="flex items-center gap-3">
                  <span className="text-sm text-gray-600 max-w-[200px] truncate hidden sm:block">{r.diagnosis}</span>
                  {expandedId === r.id ? (
                    <ChevronUp size={18} className="text-gray-400 flex-shrink-0" />
                  ) : (
                    <ChevronDown size={18} className="text-gray-400 flex-shrink-0" />
                  )}
                </div>
              </div>

              {/* Record body — expanded */}
              {expandedId === r.id && (
                <div className="border-t border-gray-50 px-5 py-4 space-y-4">
                  {r.symptomDescription && (
                    <div>
                      <h4 className="text-xs font-semibold text-gray-400 uppercase tracking-wider mb-1.5 font-sans">Lý do khám</h4>
                      <p className="text-sm text-gray-700 leading-relaxed font-sans">{r.symptomDescription}</p>
                    </div>
                  )}
                  <div>
                    <h4 className="text-xs font-semibold text-gray-400 uppercase tracking-wider mb-1.5 font-sans">Chẩn đoán</h4>
                    <p className="text-sm font-semibold text-blue-800 leading-relaxed font-sans">{r.diagnosis}</p>
                  </div>
                  {r.medicines && r.medicines.length > 0 && (
                    <div>
                      <h4 className="text-xs font-semibold text-gray-400 uppercase tracking-wider mb-2 font-sans">Đơn thuốc điều trị</h4>
                      <div className="overflow-x-auto border border-gray-100 rounded-lg">
                        <table className="w-full text-sm">
                          <thead>
                            <tr className="bg-gray-50/70">
                              <th className="text-left px-4 py-2.5 text-xs font-semibold text-gray-500">Tên thuốc</th>
                              <th className="text-left px-4 py-2.5 text-xs font-semibold text-gray-500">Số lượng</th>
                              <th className="text-left px-4 py-2.5 text-xs font-semibold text-gray-500">Đơn vị</th>
                              <th className="text-left px-4 py-2.5 text-xs font-semibold text-gray-500">Cách dùng</th>
                            </tr>
                          </thead>
                          <tbody>
                            {r.medicines.map((m) => (
                              <tr key={m.id} className="border-t border-gray-50">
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
                  {r.fileUrl && (
                    <div>
                      <h4 className="text-xs font-semibold text-gray-400 uppercase tracking-wider mb-2 font-sans">Tài liệu đính kèm</h4>
                      <div className="flex flex-col gap-2">
                        <a
                          id="patient-download"
                          href={r.fileUrl}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="flex items-center gap-3 p-3 bg-gray-50 rounded-lg border border-gray-100 hover:bg-blue-50 hover:border-blue-100 transition-colors no-underline group"
                        >
                          <Paperclip size={15} className="text-blue-500 flex-shrink-0" />
                          <span className="text-sm text-gray-700 flex-1 truncate font-medium font-sans">Xem / Tải xuống tài liệu bệnh án</span>
                          <Download size={14} className="text-gray-400 group-hover:text-blue-600 transition-colors flex-shrink-0" />
                        </a>
                      </div>
                    </div>
                  )}
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export default MyRecordsPage;
