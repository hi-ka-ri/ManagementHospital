import React, { useEffect, useState, useCallback } from 'react';
import { Star } from 'lucide-react';
import { doctorApi } from '../../services/api';
import Pagination from '../../components/common/Pagination';
import type { Review, PageResponse } from '../../types';

const DoctorReviewsPage: React.FC = () => {
  const [reviews, setReviews] = useState<Review[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [avgRating, setAvgRating] = useState<number | null>(null);
  const PAGE_SIZE = 10;

  const load = useCallback(async (p: number) => {
    setLoading(true);
    try {
      const res = await doctorApi.getReviews({ page: p, size: PAGE_SIZE });
      const payload: PageResponse<Review> = res.data?.data ?? res.data;
      const list: Review[] = payload?.content ?? [];
      setReviews(list);
      setTotal(payload?.totalElements ?? 0);
      setTotalPages(payload?.totalPages ?? 0);
      if (list.length > 0) {
        const sum = list.reduce((acc, r) => acc + r.rating, 0);
        setAvgRating(Math.round((sum / list.length) * 10) / 10);
      }
    } catch {
      setReviews([]);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(page); }, [page, load]);

  const Stars = ({ rating, size = 15 }: { rating: number; size?: number }) => (
    <div className="flex gap-0.5">
      {Array.from({ length: 5 }).map((_, i) => (
        <Star key={i} size={size} className={i < rating ? 'fill-yellow-400 text-yellow-400' : 'text-gray-200'} />
      ))}
    </div>
  );

  const fmtDate = (s: string) => { try { return new Date(s).toLocaleDateString('vi-VN'); } catch { return s; } };

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Đánh giá của bệnh nhân</h1>
        <p className="text-sm text-gray-500 mt-1">Xem phản hồi mà bệnh nhân gửi cho bạn</p>
      </div>

      {/* Summary card */}
      {!loading && total > 0 && (
        <div className="bg-gradient-to-r from-yellow-50 to-orange-50 border border-yellow-100 rounded-xl p-5 mb-5 flex items-center gap-5">
          <div className="text-center">
            <p className="text-4xl font-bold text-yellow-500">{avgRating ?? '—'}</p>
            <Stars rating={Math.round(avgRating ?? 0)} size={18} />
            <p className="text-xs text-gray-500 mt-1">{total} đánh giá</p>
          </div>
          <div className="w-px h-12 bg-yellow-200" />
          <p className="text-sm text-gray-600">
            Cảm ơn bệnh nhân đã tin tưởng! Hãy tiếp tục nỗ lực để cải thiện chất lượng dịch vụ.
          </p>
        </div>
      )}

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        <div className="px-5 py-3 border-b border-gray-100">
          <span className="text-sm text-gray-500">Tổng: <strong>{total}</strong> đánh giá</span>
        </div>

        {loading ? (
          <div className="p-6 space-y-4">
            {Array.from({ length: 4 }).map((_, i) => (
              <div key={i} className="h-20 bg-gray-100 rounded-xl animate-pulse" />
            ))}
          </div>
        ) : reviews.length === 0 ? (
          <div className="py-16 text-center text-gray-400">
            <Star size={40} className="mx-auto mb-3 text-gray-200" />
            <p>Chưa có đánh giá nào</p>
          </div>
        ) : (
          <div className="divide-y divide-gray-50">
            {reviews.map(r => (
              <div key={r.id} className="px-5 py-4 hover:bg-gray-50/50">
                <div className="flex justify-between items-start">
                  <div>
                    <p className="font-semibold text-gray-900">{r.patientName}</p>
                    <Stars rating={r.rating} />
                  </div>
                  <span className="text-xs text-gray-400">{fmtDate(r.createdAt)}</span>
                </div>
                {r.comment && (
                  <p className="mt-2 text-sm text-gray-600 italic">"{r.comment}"</p>
                )}
              </div>
            ))}
          </div>
        )}

        {totalPages > 1 && (
          <div className="px-4 py-3 border-t border-gray-100">
            <Pagination currentPage={page} totalPages={totalPages} onPageChange={setPage} />
          </div>
        )}
      </div>
    </div>
  );
};

export default DoctorReviewsPage;
