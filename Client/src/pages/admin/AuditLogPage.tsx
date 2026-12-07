import React, { useEffect, useState, useCallback } from 'react';
import { Search, Filter, RefreshCw } from 'lucide-react';
import { adminAuditApi } from '../../services/api';
import Pagination from '../../components/common/Pagination';
import type { AuditLog, PageResponse } from '../../types';

const ENTITY_TYPES = ['USER', 'APPOINTMENT', 'MEDICAL_RECORD', 'REVIEW'];

const AuditLogPage: React.FC = () => {
  const [logs, setLogs] = useState<AuditLog[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState({ username: '', entityType: '', action: '' });
  const [applied, setApplied] = useState({ username: '', entityType: '', action: '' });
  const PAGE_SIZE = 20;

  const load = useCallback(async (p: number, f: typeof filter) => {
    setLoading(true);
    try {
      let res;
      const params = { page: p, size: PAGE_SIZE };
      if (f.username) {
        res = await adminAuditApi.getByUser(f.username, params);
      } else if (f.entityType) {
        res = await adminAuditApi.getByEntity(f.entityType, params);
      } else if (f.action) {
        res = await adminAuditApi.getByAction(f.action, params);
      } else {
        res = await adminAuditApi.getAll(params);
      }
      const payload: PageResponse<AuditLog> = res.data?.data ?? res.data;
      setLogs(payload?.content ?? []);
      setTotal(payload?.totalElements ?? 0);
      setTotalPages(payload?.totalPages ?? 0);
    } catch {
      setLogs([]);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(page, applied); }, [page, applied, load]);

  const handleApply = () => { setPage(0); setApplied({ ...filter }); };
  const handleReset = () => {
    setFilter({ username: '', entityType: '', action: '' });
    setApplied({ username: '', entityType: '', action: '' });
    setPage(0);
  };

  const fmtDate = (s: string) => {
    try { return new Date(s).toLocaleString('vi-VN'); } catch { return s; }
  };

  const actionBadge = (action: string) => {
    const color = action.startsWith('DELETE') ? 'bg-red-100 text-red-700'
      : action.startsWith('CREATE') ? 'bg-green-100 text-green-700'
      : action.startsWith('UPDATE') || action.startsWith('RESET') ? 'bg-yellow-100 text-yellow-700'
      : 'bg-gray-100 text-gray-600';
    return <span className={`text-xs px-2 py-0.5 rounded-full font-medium ${color}`}>{action}</span>;
  };

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Audit Log</h1>
        <p className="text-sm text-gray-500 mt-1">Lịch sử hành động của toàn hệ thống</p>
      </div>

      {/* Filters */}
      <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-4 mb-5 flex flex-wrap gap-3 items-end">
        <div className="flex-1 min-w-[160px]">
          <label className="block text-xs font-medium text-gray-500 mb-1">Username</label>
          <div className="relative">
            <Search size={14} className="absolute left-2.5 top-1/2 -translate-y-1/2 text-gray-400" />
            <input
              className="w-full pl-8 pr-3 py-2 border border-gray-200 rounded-lg text-sm outline-none focus:border-blue-500"
              placeholder="Lọc theo user..."
              value={filter.username}
              onChange={e => setFilter(p => ({ ...p, username: e.target.value, entityType: '', action: '' }))}
            />
          </div>
        </div>
        <div className="flex-1 min-w-[160px]">
          <label className="block text-xs font-medium text-gray-500 mb-1">Entity Type</label>
          <select
            className="w-full px-3 py-2 border border-gray-200 rounded-lg text-sm outline-none focus:border-blue-500"
            value={filter.entityType}
            onChange={e => setFilter(p => ({ ...p, entityType: e.target.value, username: '', action: '' }))}
          >
            <option value="">-- Tất cả --</option>
            {ENTITY_TYPES.map(t => <option key={t} value={t}>{t}</option>)}
          </select>
        </div>
        <div className="flex-1 min-w-[160px]">
          <label className="block text-xs font-medium text-gray-500 mb-1">Action keyword</label>
          <div className="relative">
            <Filter size={14} className="absolute left-2.5 top-1/2 -translate-y-1/2 text-gray-400" />
            <input
              className="w-full pl-8 pr-3 py-2 border border-gray-200 rounded-lg text-sm outline-none focus:border-blue-500"
              placeholder="vd: DELETE, RESET..."
              value={filter.action}
              onChange={e => setFilter(p => ({ ...p, action: e.target.value, username: '', entityType: '' }))}
            />
          </div>
        </div>
        <button onClick={handleApply} className="px-4 py-2 bg-blue-600 text-white text-sm rounded-lg hover:bg-blue-700">
          Áp dụng
        </button>
        <button onClick={handleReset} className="px-4 py-2 bg-gray-100 text-gray-600 text-sm rounded-lg hover:bg-gray-200 flex items-center gap-1">
          <RefreshCw size={14} /> Reset
        </button>
      </div>

      {/* Table */}
      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        <div className="px-5 py-3 border-b border-gray-100 flex justify-between items-center">
          <span className="text-sm text-gray-500">Tổng: <strong>{total}</strong> bản ghi</span>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="bg-gray-50">
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase w-12">#</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Action</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Người thực hiện</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Entity</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">ID</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Chi tiết</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Thời gian</th>
              </tr>
            </thead>
            <tbody>
              {loading
                ? Array.from({ length: 8 }).map((_, i) => (
                    <tr key={i} className="border-t border-gray-50">
                      {Array.from({ length: 7 }).map((_, j) => (
                        <td key={j} className="px-4 py-3"><div className="h-4 bg-gray-100 rounded animate-pulse" /></td>
                      ))}
                    </tr>
                  ))
                : logs.length === 0
                  ? (
                    <tr>
                      <td colSpan={7} className="px-4 py-10 text-center text-gray-400">Không có dữ liệu</td>
                    </tr>
                  )
                  : logs.map((log, i) => (
                    <tr key={log.id} className="border-t border-gray-50 hover:bg-gray-50/60">
                      <td className="px-4 py-3 text-gray-400">{page * PAGE_SIZE + i + 1}</td>
                      <td className="px-4 py-3">{actionBadge(log.action)}</td>
                      <td className="px-4 py-3 font-medium text-gray-900">{log.performedBy}</td>
                      <td className="px-4 py-3 text-gray-500">{log.entityType || '—'}</td>
                      <td className="px-4 py-3 text-gray-500">{log.entityId || '—'}</td>
                      <td className="px-4 py-3 text-gray-600 max-w-[200px] truncate" title={log.detail}>{log.detail || '—'}</td>
                      <td className="px-4 py-3 text-gray-400 text-xs whitespace-nowrap">{fmtDate(log.createdAt)}</td>
                    </tr>
                  ))
              }
            </tbody>
          </table>
        </div>
        {totalPages > 1 && (
          <div className="px-4 py-3 border-t border-gray-100">
            <Pagination currentPage={page} totalPages={totalPages} onPageChange={setPage} />
          </div>
        )}
      </div>
    </div>
  );
};

export default AuditLogPage;
