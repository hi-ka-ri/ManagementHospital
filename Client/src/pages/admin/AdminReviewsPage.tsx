import React, { useEffect, useState, useCallback } from 'react';
import { Trash2, Star } from 'lucide-react';
import { adminReviewApi } from '../../services/api';
import Pagination from '../../components/common/Pagination';
import type { Review, PageResponse } from '../../types';

const AdminReviewsPage: React.FC = () => {
  const [reviews, setReviews] = useState<Review[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const PAGE_SIZE = 10;

  const load = useCallback(async (p: number) => {
    setLoading(true);
    try {
      const res = await adminReviewApi.getAll({ page: p, size: PAGE_SIZE });
      const payload: PageResponse<Review> = res.data?.data ?? res.data;
      setReviews(payload?.content ?? []);
      setTotal(payload?.totalElements ?? 0);
      setTotalPages(payload?.totalPages ?? 0);
    } catch {
      setReviews([]);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(page); }, [page, load]);

  const handleDelete = async (id: number) => {
    if (!window.confirm('Xóa đánh giá này?')) return;
    setDeletingId(id);
    try {
      await adminReviewApi.delete(id);
      setReviews(prev => prev.filter(r => r.id !== id));
      setTotal(t => t - 1);
    } catch {
      alert('Không thể xóa đánh giá');
    } finally {
      setDeletingId(null);
    }
  };

  const Stars = ({ rating }: { rating: number }) => (
    <div className="flex gap-0.5">
      {Array.from({ length: 5 }).map((_, i) => (
        <Star key={i} size={14} className={i < rating ? 'fill-yellow-400 text-yellow-400' : 'text-gray-200'} />
      ))}
    </div>
  );

  const fmtDate = (s: string) => { try { return new Date(s).toLocaleDateString('vi-VN'); } catch { return s; } };

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Quản lý đánh giá</h1>
        <p className="text-sm text-gray-500 mt-1">Xem và xóa đánh giá vi phạm</p>
      </div>

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        <div className="px-5 py-3 border-b border-gray-100">
          <span className="text-sm text-gray-500">Tổng: <strong>{total}</strong> đánh giá</span>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="bg-gray-50">
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Bệnh nhân</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Bác sĩ</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Đánh giá</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Nội dung</th>
                <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Ngày</th>
                <th className="text-right px-4 py-3 text-xs font-semibold text-gray-500 uppercase">Hành động</th>
              </tr>
            </thead>
            <tbody>
              {loading
                ? Array.from({ length: 6 }).map((_, i) => (
                    <tr key={i} className="border-t border-gray-50">
                      {Array.from({ length: 6 }).map((_, j) => (
                        <td key={j} className="px-4 py-3"><div className="h-4 bg-gray-100 rounded animate-pulse" /></td>
                      ))}
                    </tr>
                  ))
                : reviews.length === 0
                  ? <tr><td colSpan={6} className="px-4 py-10 text-center text-gray-400">Không có đánh giá nào</td></tr>
                  : reviews.map(r => (
                    <tr key={r.id} className="border-t border-gray-50 hover:bg-gray-50/60">
                      <td className="px-4 py-3 font-medium text-gray-900">{r.patientName}</td>
                      <td className="px-4 py-3 text-gray-600">{r.doctorName}</td>
                      <td className="px-4 py-3"><Stars rating={r.rating} /></td>
                      <td className="px-4 py-3 text-gray-600 max-w-[200px] truncate" title={r.comment}>{r.comment || '—'}</td>
                      <td className="px-4 py-3 text-gray-400 text-xs">{fmtDate(r.createdAt)}</td>
                      <td className="px-4 py-3 text-right">
                        <button
                          onClick={() => handleDelete(r.id)}
                          disabled={deletingId === r.id}
                          className="p-1.5 text-gray-400 hover:text-red-600 hover:bg-red-50 rounded-lg transition-colors disabled:opacity-50"
                          title="Xóa đánh giá"
                        >
                          <Trash2 size={15} />
                        </button>
                      </td>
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

export default AdminReviewsPage;
