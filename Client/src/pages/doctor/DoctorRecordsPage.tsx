import React, { useState, useEffect, useCallback } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Search, Eye, Paperclip, Loader2, FileText, ArrowLeft } from 'lucide-react';
import Pagination from '../../components/common/Pagination';
import { doctorApi } from '../../services/api';
import type { MedicalRecord } from '../../types';

const thCls = 'text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide bg-gray-50';
const tdCls = 'px-4 py-3 border-t border-gray-50 text-sm';

const DoctorRecordsPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const patientId = searchParams.get('patientId') || '';
  const [records, setRecords] = useState<MedicalRecord[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      let res;
      if (patientId) {
        res = await doctorApi.getRecordsByPatient(Number(patientId));
      } else {
        res = await doctorApi.getRecords({ page, size: 10, search: search || undefined });
      }
      const payload = res.data?.data ?? res.data;
      const pageData = Array.isArray(payload)
        ? { content: payload, totalPages: 1, totalElements: payload.length }
        : payload;
      if (pageData?.content) {
        setRecords(pageData.content);
        setTotalPages(pageData.totalPages || 1);
        setTotalElements(pageData.totalElements || pageData.content.length);
      }
    } catch { /* ignore */ } finally { setLoading(false); }
  }, [page, search, patientId]);

  useEffect(() => { fetchData(); }, [fetchData]);

  const filtered = records.filter(
    (r) => !search || r.patientName.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      {/* Header */}
      <div className="mb-6">
        {patientId && (
          <button
            onClick={() => navigate('/doctor/patients')}
            className="flex items-center gap-1.5 text-sm text-blue-600 hover:text-blue-800 font-medium mb-3"
          >
            <ArrowLeft size={16} /> Quay lại danh sách bệnh nhân
          </button>
        )}
        <h1 className="text-2xl font-bold text-gray-900">
          {patientId ? 'Hồ sơ bệnh án của bệnh nhân' : 'Hồ sơ bệnh án đã tạo'}
        </h1>
        <p className="text-sm text-gray-500 mt-1">
          {patientId ? 'Chi tiết hồ sơ bệnh án của bệnh nhân đã chọn' : 'Các hồ sơ bệnh án bạn đã lập cho bệnh nhân'}
        </p>
      </div>

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        {/* Toolbar */}
        {!patientId && (
          <div className="p-4 border-b border-gray-100 flex flex-wrap gap-3">
            <div className="relative flex items-center flex-1 min-w-[200px]">
              <input
                id="doctor-records-search"
                className="w-full pr-10 px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 transition-all bg-white"
                placeholder="Tìm theo tên bệnh nhân..."
                value={search}
                onChange={(e) => { setSearch(e.target.value); setPage(0); }}
              />
              <Search size={16} className="absolute right-3 text-gray-400 pointer-events-none" />
            </div>
          </div>
        )}

        {/* Table */}
        <div className="overflow-x-auto">
          {loading ? (
            <div className="flex justify-center py-12 text-blue-600">
              <Loader2 size={28} className="animate-spin" />
            </div>
          ) : (
            <table className="w-full text-sm" id="doctor-records-table">
              <thead>
                <tr>
                  <th className={thCls}>Bệnh nhân</th>
                  <th className={thCls}>Ngày tạo</th>
                  <th className={thCls}>Chẩn đoán</th>
                  <th className={thCls}>File đính kèm</th>
                  <th className={thCls}>Hành động</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((r) => (
                  <tr key={r.id} className="hover:bg-gray-50/60 transition-colors">
                    <td className={`${tdCls} font-medium text-gray-900`}>{r.patientName}</td>
                    <td className={`${tdCls} text-gray-500 whitespace-nowrap`}>
                      {r.createdAt ? new Date(r.createdAt).toLocaleDateString('vi-VN') : '—'}
                    </td>
                    <td className={`${tdCls} text-gray-600 max-w-[200px] truncate`}>{r.diagnosis}</td>
                    <td className={tdCls}>
                      {r.fileUrl ? (
                        <a
                          href={r.fileUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center gap-1 px-2 py-0.5 bg-blue-50 text-blue-700 rounded-full text-xs font-medium"
                        >
                          <Paperclip size={11} /> Xem tài liệu
                        </a>
                      ) : (
                        <span className="text-gray-300">—</span>
                      )}
                    </td>
                    <td className={tdCls}>
                      <button
                        id={`view-doctor-record-${r.id}`}
                        onClick={() => navigate(`/doctor/records/${r.id}`)}
                        className="inline-flex items-center gap-1.5 px-3 py-1 border border-blue-200 text-blue-600 text-xs font-semibold rounded-lg hover:bg-blue-50 transition-colors"
                      >
                        <Eye size={13} /> Xem chi tiết
                      </button>
                    </td>
                  </tr>
                ))}
                {filtered.length === 0 && (
                  <tr>
                    <td colSpan={5} className="text-center py-12 text-gray-400">
                      <div className="flex flex-col items-center gap-2">
                        <FileText size={32} className="opacity-30" />
                        <span className="text-sm">Chưa có hồ sơ bệnh án nào</span>
                      </div>
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          )}
        </div>

        <Pagination
          currentPage={page}
          totalPages={Math.max(totalPages, 1)}
          onPageChange={setPage}
          totalElements={totalElements}
        />
      </div>
    </div>
  );
};

export default DoctorRecordsPage;
