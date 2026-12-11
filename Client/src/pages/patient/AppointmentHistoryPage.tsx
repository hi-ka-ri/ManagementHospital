import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { CalendarCheck, X, Loader2, Star } from 'lucide-react';
import Badge from '../../components/common/Badge';
import Modal from '../../components/common/Modal';
import Pagination from '../../components/common/Pagination';
import { patientApi } from '../../services/api';
import type { Appointment, AppointmentStatus } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';

const TABS = [
  { label: 'Tất cả', value: '' },
  { label: 'Chờ duyệt', value: 'PENDING' },
  { label: 'Đã duyệt', value: 'APPROVED' },
  { label: 'Hoàn thành', value: 'COMPLETED' },
  { label: 'Đã hủy', value: 'CANCELLED' },
];

const AppointmentHistoryPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [appointments, setAppointments] = useState<Appointment[]>([]);
  const [activeTab, setActiveTab] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(false);
  const [cancelTarget, setCancelTarget] = useState<Appointment | null>(null);
  const [cancelling, setCancelling] = useState(false);
  const [reviewTarget, setReviewTarget] = useState<Appointment | null>(null);
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [reviewError, setReviewError] = useState('');
  const [submittingReview, setSubmittingReview] = useState(false);

  const handleSubmitReview = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reviewTarget) return;
    if (!comment.trim()) {
      setReviewError('Vui lòng nhập nhận xét của bạn');
      return;
    }
    setReviewError('');
    setSubmittingReview(true);
    try {
      await patientApi.submitReview({
        appointmentId: reviewTarget.id,
        rating,
        comment: comment.trim(),
      });
      addToast('Đánh giá bác sĩ thành công!', 'success');
      setReviewTarget(null);
      setComment('');
      setReviewError('');
      setRating(5);
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Đánh giá thất bại. Bạn chỉ có thể đánh giá lịch hẹn này một lần.', 'error');
    } finally {
      setSubmittingReview(false);
    }
  };

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      const res = await patientApi.getAppointments({ page, size: 9, status: activeTab || undefined });
      const payload = res.data?.data ?? res.data;
      const pageData = Array.isArray(payload) ? { content: payload, totalPages: 1 } : payload;
      if (pageData?.content) {
        setAppointments(pageData.content);
        setTotalPages(pageData.totalPages || 1);
      }
    } catch { /* ignore */ } finally { setLoading(false); }
  }, [page, activeTab]);

  useEffect(() => { fetchData(); }, [fetchData]);

  const handleCancel = async () => {
    if (!cancelTarget) return;
    setCancelling(true);
    try {
      await patientApi.cancelAppointment(cancelTarget.id);
      setAppointments((prev) =>
        prev.map((a) => a.id === cancelTarget.id ? { ...a, status: 'CANCELLED' as AppointmentStatus } : a)
      );
      addToast('Hủy lịch hẹn thành công!', 'success');
      setCancelTarget(null);
    } catch {
      addToast('Hủy lịch thất bại', 'error');
    } finally {
      setCancelling(false);
    }
  };

  const filtered = activeTab ? appointments.filter((a) => a.status === activeTab) : appointments;

  return (
    <div className="p-7 max-w-[1280px]">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      {/* Header */}
      <div className="flex justify-between items-start mb-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Lịch sử khám bệnh</h1>
          <p className="text-sm text-gray-500 mt-1">Tất cả lịch hẹn bạn đã đặt</p>
        </div>
        <Link
          to="/patient/appointments/new"
          id="new-booking-btn"
          className="flex items-center gap-1.5 px-4 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors no-underline"
        >
          + Đặt lịch mới
        </Link>
      </div>

      {/* Tab bar */}
      <div className="flex gap-1 p-1.5 bg-gray-100 rounded-xl mb-5 overflow-x-auto">
        {TABS.map((tab) => (
          <button
            key={tab.value}
            id={`history-tab-${tab.value || 'all'}`}
            onClick={() => { setActiveTab(tab.value); setPage(0); }}
            className={`flex-shrink-0 px-4 py-2 rounded-lg text-sm font-medium transition-all ${
              activeTab === tab.value
                ? 'bg-white text-blue-700 shadow-sm font-semibold'
                : 'text-gray-500 hover:text-blue-600 hover:bg-white/50'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {loading ? (
        <div className="flex justify-center py-16 text-blue-600">
          <Loader2 size={32} className="animate-spin" />
        </div>
      ) : (
        <>
          {/* Cards grid */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 mb-6">
            {filtered.map((apt) => (
              <div
                key={apt.id}
                id={`apt-card-${apt.id}`}
                className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden hover:shadow-md transition-shadow"
              >
                {/* Card header */}
                <div className="flex items-center justify-between px-4 py-3 border-b border-gray-50">
                  <Badge status={apt.status} />
                  <span className="text-xs text-gray-400 font-medium">
                    {apt.appointmentTime ? new Date(apt.appointmentTime).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' }) : '—'}
                  </span>
                </div>
                {/* Card body */}
                <div className="px-4 py-3">
                  <h3 className="text-sm font-semibold text-gray-900 mb-1">{apt.doctorName}</h3>
                  <p className="text-xs text-gray-500 line-clamp-2">{apt.symptomDescription}</p>
                </div>
                {/* Cancel button */}
                {(apt.status === 'PENDING' || apt.status === 'APPROVED') && (
                  <div className="px-4 pb-3">
                    <button
                      id={`cancel-apt-${apt.id}`}
                      onClick={() => setCancelTarget(apt)}
                      className="flex items-center gap-1.5 w-full justify-center py-1.5 border border-red-200 text-red-600 text-xs font-semibold rounded-lg hover:bg-red-50 transition-colors"
                    >
                      <X size={13} /> Hủy lịch
                    </button>
                  </div>
                )}
                {apt.status === 'COMPLETED' && (
                  <div className="px-4 pb-3">
                    <button
                      id={`review-apt-${apt.id}`}
                      onClick={() => { setReviewTarget(apt); setReviewError(''); }}
                      className="flex items-center gap-1.5 w-full justify-center py-1.5 border border-yellow-250 text-yellow-600 text-xs font-semibold rounded-lg hover:bg-yellow-50 transition-colors"
                    >
                      <Star size={13} className="fill-yellow-600" /> Đánh giá bác sĩ
                    </button>
                  </div>
                )}
              </div>
            ))}

            {filtered.length === 0 && (
              <div className="col-span-full flex flex-col items-center gap-3 py-14 text-gray-400">
                <CalendarCheck size={40} className="opacity-30" />
                <p className="text-sm">Không có lịch hẹn nào.</p>
                <Link
                  to="/patient/appointments/new"
                  className="text-sm text-blue-600 hover:text-blue-800 font-medium"
                >
                  Đặt lịch ngay →
                </Link>
              </div>
            )}
          </div>

          <Pagination currentPage={page} totalPages={Math.max(totalPages, 1)} onPageChange={setPage} />
        </>
      )}

      {/* Cancel Confirm Modal */}
      <Modal isOpen={!!cancelTarget} onClose={() => setCancelTarget(null)} title="Xác nhận hủy lịch" size="sm">
        <p className="text-gray-700 text-sm">
          Bạn có chắc muốn hủy lịch hẹn với <strong className="text-gray-900">{cancelTarget?.doctorName}</strong>{' '}
          ngày <strong className="text-gray-900">{cancelTarget?.appointmentTime ? new Date(cancelTarget.appointmentTime).toLocaleDateString('vi-VN') : '—'}</strong>?
        </p>
        <div className="flex justify-end gap-3 pt-4 mt-4 border-t border-gray-100">
          <button
            id="cancel-no-btn"
            onClick={() => setCancelTarget(null)}
            className="px-4 py-2 border border-gray-200 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50 transition-colors"
          >
            Giữ lại
          </button>
          <button
            id="cancel-yes-btn"
            onClick={handleCancel}
            disabled={cancelling}
            className="flex items-center gap-1.5 px-4 py-2 bg-red-500 hover:bg-red-600 text-white text-sm font-semibold rounded-lg disabled:opacity-60 transition-colors"
          >
            {cancelling ? <><Loader2 size={15} className="animate-spin" /> Đang hủy...</> : 'Xác nhận hủy'}
          </button>
        </div>
      </Modal>

      {/* Review Modal */}
      <Modal isOpen={!!reviewTarget} onClose={() => { setReviewTarget(null); setReviewError(''); }} title="Đánh giá bác sĩ" size="sm">
        <form onSubmit={handleSubmitReview} className="space-y-4" noValidate>
          <p className="text-gray-700 text-sm">
            Bạn đang đánh giá bác sĩ <strong className="text-gray-900">{reviewTarget?.doctorName}</strong> cho lịch khám ngày{' '}
            <strong className="text-gray-900">{reviewTarget?.appointmentTime ? new Date(reviewTarget.appointmentTime).toLocaleDateString('vi-VN') : '—'}</strong>.
          </p>

          {/* Star selector */}
          <div className="flex flex-col items-center justify-center py-3 bg-gray-50 rounded-xl gap-2">
            <span className="text-xs text-gray-500 font-medium font-sans">Chọn số sao</span>
            <div className="flex gap-1.5">
              {[1, 2, 3, 4, 5].map((star) => (
                <button
                  type="button"
                  key={star}
                  onClick={() => setRating(star)}
                  className="p-1 text-yellow-400 hover:scale-110 transition-transform"
                >
                  <Star
                    size={28}
                    className={star <= rating ? 'fill-yellow-400 text-yellow-400' : 'text-gray-300'}
                  />
                </button>
              ))}
            </div>
            <span className="text-xs font-semibold text-gray-700 mt-1 font-sans">
              {rating === 5 ? 'Rất tốt' : rating === 4 ? 'Tốt' : rating === 3 ? 'Bình thường' : rating === 2 ? 'Tệ' : 'Rất tệ'}
            </span>
          </div>

          {/* Comment */}
          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5" htmlFor="review-comment">
              Nhận xét / Ý kiến đóng góp
            </label>
            <textarea
              id="review-comment"
              className={`w-full px-3 py-2 border rounded-lg text-sm text-gray-900 outline-none focus:ring-2 transition-all bg-white ${
                reviewError
                  ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
                  : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
              }`}
              rows={3}
              placeholder="Nhập cảm nhận của bạn về bác sĩ hoặc chất lượng dịch vụ..."
              value={comment}
              onChange={(e) => {
                setComment(e.target.value);
                if (reviewError) setReviewError('');
              }}
            />
            {reviewError && <p className="text-xs text-red-500 mt-1">{reviewError}</p>}
          </div>

          <div className="flex justify-end gap-3 pt-4 border-t border-gray-100">
            <button
              type="button"
              onClick={() => { setReviewTarget(null); setReviewError(''); }}
              className="px-4 py-2 border border-gray-250 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50 transition-colors"
            >
              Hủy
            </button>
            <button
              type="submit"
              disabled={submittingReview}
              className="flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg disabled:opacity-60 transition-colors"
            >
              {submittingReview ? <><Loader2 size={15} className="animate-spin" /> Đang gửi...</> : 'Gửi đánh giá'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export default AppointmentHistoryPage;
