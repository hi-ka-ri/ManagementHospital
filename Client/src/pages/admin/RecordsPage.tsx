import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { Search, Eye, Paperclip, Loader2 } from 'lucide-react';
import Pagination from '../../components/common/Pagination';
import { adminApi } from '../../services/api';
import type { MedicalRecord } from '../../types';

const inp = 'px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 transition-all bg-white';
const thCls = 'text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide bg-gray-50';
const tdCls = 'px-4 py-3 border-t border-gray-50 text-sm';

const RecordsAdminPage: React.FC = () => {
  const [records, setRecords] = useState<MedicalRecord[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [dateFrom, setDateFrom] = useState('');
  const [dateTo, setDateTo] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      const res = await adminApi.getRecords({ page, size:10, search: search||undefined, dateFrom: dateFrom||undefined, dateTo: dateTo||undefined });
      const payload = res.data?.data ?? res.data;
      const pageData = Array.isArray(payload) ? { content: payload, totalPages: 1, totalElements: payload.length } : payload;
      if (pageData?.content) {
        setRecords(pageData.content);
        setTotalPages(pageData.totalPages || 1);
        setTotalElements(pageData.totalElements || pageData.content.length);
      }
    } catch { /* ignore */ } finally { setLoading(false); }
  }, [page, search, dateFrom, dateTo]);

  useEffect(() => { fetchData(); }, [fetchData]);

  const filtered = records.filter(r =>
    (!search || r.patientName.toLowerCase().includes(search.toLowerCase()) || r.doctorName.toLowerCase().includes(search.toLowerCase()))
    && (!dateFrom || (r.createdAt && r.createdAt >= dateFrom))
    && (!dateTo || (r.createdAt && r.createdAt <= dateTo + 'T23:59:59'))
  );

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Quản lý hồ sơ bệnh án</h1>
        <p className="text-sm text-gray-500 mt-1">Toàn bộ hồ sơ bệnh án trong hệ thống</p>
      </div>

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        <div className="p-4 flex flex-wrap gap-3 border-b border-gray-100">
          <div className="relative flex items-center flex-1 min-w-[200px]">
            <input id="records-search" className={`${inp} w-full pr-10`} placeholder="Tìm bệnh nhân, bác sĩ..." value={search} onChange={e => { setSearch(e.target.value); setPage(0); }} />
            <Search size={16} className="absolute right-3 text-gray-400 pointer-events-none" />
          </div>
          <input id="records-date-from" type="date" className={inp} value={dateFrom} onChange={e => setDateFrom(e.target.value)} />
          <input id="records-date-to" type="date" className={inp} value={dateTo} onChange={e => setDateTo(e.target.value)} />
        </div>

        <div className="overflow-x-auto">
          {loading ? <div className="flex justify-center py-12 text-blue-600"><Loader2 size={28} className="spin" /></div> : (
            <table className="w-full text-sm" id="records-table">
              <thead><tr><th className={thCls}>#</th><th className={thCls}>Bệnh nhân</th><th className={thCls}>Bác sĩ phụ trách</th><th className={thCls}>Ngày khám</th><th className={thCls}>Chẩn đoán</th><th className={thCls}>File đính kèm</th><th className={thCls}>Hành động</th></tr></thead>
              <tbody>
                {filtered.map(r => (
                  <tr key={r.id} className="hover:bg-gray-50/60 transition-colors">
                    <td className={tdCls + ' text-gray-500'}>{r.id}</td>
                    <td className={tdCls + ' font-medium text-gray-900'}>{r.patientName}</td>
                    <td className={tdCls + ' text-gray-600'}>{r.doctorName}</td>
                    <td className={tdCls + ' text-gray-600 whitespace-nowrap'}>
                      {r.createdAt ? new Date(r.createdAt).toLocaleDateString('vi-VN') : '—'}
                    </td>
                    <td className={tdCls + ' text-gray-600 max-w-[200px] truncate'}>{r.diagnosis}</td>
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
                      <Link id={`view-record-${r.id}`} to={`/admin/records/${r.id}`}
                        className="inline-flex items-center gap-1.5 px-3 py-1 border border-blue-200 text-blue-600 text-xs font-semibold rounded-lg hover:bg-blue-50 transition-colors">
                        <Eye size={13} /> Chi tiết
                      </Link>
                    </td>
                  </tr>
                ))}
                {filtered.length===0 && <tr><td colSpan={7} className="text-center py-10 text-gray-400">Không có dữ liệu</td></tr>}
              </tbody>
            </table>
          )}
        </div>
        <Pagination currentPage={page} totalPages={Math.max(totalPages,1)} onPageChange={setPage} totalElements={totalElements} />
      </div>
    </div>
  );
};

export default RecordsAdminPage;
