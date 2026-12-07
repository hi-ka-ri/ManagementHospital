import React, { useEffect, useState, useCallback } from 'react';
import { Star, PlusCircle } from 'lucide-react';
import { patientApi } from '../../services/api';
import Pagination from '../../components/common/Pagination';
import type { Review, PageResponse } from '../../types';

const PatientReviewsPage: React.FC = () => {
  const [reviews, setReviews] = useState<Review[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const PAGE_SIZE = 10;

  const load = useCallback(async (p: number) => {
    setLoading(true);
    try {
      const res = await patientApi.getMyReviews({ page: p, size: PAGE_SIZE });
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
      <div className="mb-6 flex justify-between items-start">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Đánh giá của tôi</h1>
          <p className="text-sm text-gray-500 mt-1">Các đánh giá bạn đã gửi cho bác sĩ</p>
        </div>
      </div>

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        <div className="px-5 py-3 border-b border-gray-100">
          <span className="text-sm text-gray-500">Tổng: <strong>{total}</strong> đánh giá</span>
        </div>

        {loading ? (
          <div className="p-6 space-y-4">
            {Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="h-20 bg-gray-100 rounded-xl animate-pulse" />
            ))}
          </div>
        ) : reviews.length === 0 ? (
          <div className="py-16 text-center text-gray-400">
            <Star size={40} className="mx-auto mb-3 text-gray-200" />
            <p className="font-medium mb-1">Bạn chưa có đánh giá nào</p>
            <p className="text-sm">Sau mỗi lịch khám hoàn thành, bạn có thể đánh giá bác sĩ</p>
            <a
              href="/patient/appointments"
              className="inline-flex items-center gap-1.5 mt-4 px-4 py-2 bg-blue-600 text-white text-sm rounded-lg hover:bg-blue-700"
            >
              <PlusCircle size={15} /> Xem lịch khám
            </a>
          </div>
        ) : (
          <div className="divide-y divide-gray-50">
            {reviews.map(r => (
              <div key={r.id} className="px-5 py-4 hover:bg-gray-50/50">
                <div className="flex justify-between items-start">
                  <div>
                    <p className="font-semibold text-gray-900">BS. {r.doctorName}</p>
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

export default PatientReviewsPage;
