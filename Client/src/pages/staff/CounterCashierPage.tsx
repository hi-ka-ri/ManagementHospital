import React, { useEffect, useState, useCallback } from 'react';
import {
  Search, Banknote, CheckCircle2, Loader2, Copy, Check, KeyRound, RefreshCw, FileDown
} from 'lucide-react';
import Badge from '../../components/common/Badge';
import Modal from '../../components/common/Modal';
import { staffCounterApi } from '../../services/api';
import type { PublicBookingResponse } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';
import { triggerBlobDownload } from '../../utils/pdfDownload';

const fmtVnd = (n?: number) =>
  typeof n === 'number' ? new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n) : '—';

const CounterCashierPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<'UNPAID' | 'PAID' | ''>('UNPAID');
  const [bookings, setBookings] = useState<PublicBookingResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [confirmingCode, setConfirmingCode] = useState<string | null>(null);
  const [confirmedReceipt, setConfirmedReceipt] = useState<PublicBookingResponse | null>(null);
  const [copiedPwd, setCopiedPwd] = useState(false);

  const loadBookings = useCallback(async () => {
    setLoading(true);
    try {
      const res = await staffCounterApi.searchBookings({
        query: query.trim() || undefined,
        status: statusFilter || undefined,
      });
      setBookings(res.data?.data ?? res.data ?? []);
    } catch {
      addToast('Không thể tải danh sách tiếp đón tại quầy', 'error');
    } finally {
      setLoading(false);
    }
  }, [query, statusFilter, addToast]);

  useEffect(() => {
    loadBookings();
  }, [loadBookings]);

  const handleConfirmCash = async (b: PublicBookingResponse) => {
    const label = b.invoiceType === 'MEDICINE' ? `hóa đơn tiền thuốc ${b.invoiceCode}` : `phiếu ${b.bookingCode}`;
    if (!window.confirm(`Xác nhận đã thu ${fmtVnd(b.amount)} tiền mặt cho ${label} (${b.guestFullName})?`)) {
      return;
    }
    setConfirmingCode(b.invoiceCode);
    try {
      const res = await staffCounterApi.confirmCashPayment(b.invoiceCode);
      const confirmed: PublicBookingResponse = res.data?.data ?? res.data;
      setConfirmedReceipt(confirmed);
      setCopiedPwd(false);
      addToast('Xác nhận thu tiền mặt thành công!', 'success');
      loadBookings();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Xác nhận thu tiền thất bại', 'error');
    } finally {
      setConfirmingCode(null);
    }
  };

  const handleDownloadPdf = async (invoiceCode: string) => {
    try {
      const res = await staffCounterApi.downloadInvoicePdf(invoiceCode);
      triggerBlobDownload(res, `HoaDon-${invoiceCode}.pdf`);
    } catch {
      addToast('Không thể tải hóa đơn PDF', 'error');
    }
  };

  const handleCopyPassword = async (pwd: string) => {
    try {
      await navigator.clipboard.writeText(pwd);
      setCopiedPwd(true);
      addToast('Đã sao chép mật khẩu bệnh nhân!', 'success');
    } catch {
      addToast('Không thể sao chép tự động', 'error');
    }
  };

  return (
    <div className="p-6 sm:p-7 max-w-[1280px] space-y-6 fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Tiếp đón & Thu tiền tại quầy</h1>
          <p className="text-sm text-gray-500 mt-1">
            Tra cứu theo Mã đặt lịch (BK-...), Mã hóa đơn (INV-...) hoặc SĐT bệnh nhân để xác nhận thu tiền mặt và cấp tài khoản ngay lập tức.
          </p>
        </div>
        <button
          type="button"
          onClick={loadBookings}
          className="inline-flex items-center gap-1.5 px-4 py-2 border border-gray-200 bg-white hover:bg-gray-50 text-sm font-semibold text-gray-700 rounded-lg"
        >
          <RefreshCw size={15} className={loading ? 'animate-spin' : ''} /> Làm mới
        </button>
      </div>

      {/* Filter Toolbar */}
      <div className="bg-white rounded-2xl border border-gray-100 shadow-sm p-4 flex flex-wrap gap-3 items-center">
        <div className="relative flex-1 min-w-[240px]">
          <input
            id="counter-search-input"
            className="w-full pl-3.5 pr-10 py-2.5 border border-gray-200 rounded-xl text-sm outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100"
            placeholder="Tìm theo Mã đặt lịch, Mã hóa đơn, SĐT hoặc Họ tên..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          <Search size={16} className="absolute right-3 top-1/2 -translate-y-1/2 text-gray-400" />
        </div>
        <select
          id="counter-status-filter"
          className="px-3.5 py-2.5 border border-gray-200 rounded-xl text-sm outline-none focus:border-blue-600 bg-white"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as 'UNPAID' | 'PAID' | '')}
        >
          <option value="UNPAID">Chờ thu tiền (UNPAID)</option>
          <option value="PAID">Đã thanh toán (PAID)</option>
          <option value="">Tất cả hóa đơn</option>
        </select>
      </div>

      {/* Bookings Table */}
      <div className="bg-white rounded-2xl border border-gray-100 shadow-sm overflow-hidden">
        {loading ? (
          <div className="flex justify-center py-16 text-blue-600">
            <Loader2 size={30} className="animate-spin" />
          </div>
        ) : bookings.length === 0 ? (
          <div className="py-16 text-center text-sm text-gray-400">
            Không tìm thấy phiếu hẹn nào phù hợp.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-gray-50 text-xs font-semibold text-gray-500 uppercase">
                <tr>
                  <th className="text-left px-4 py-3">Mã đặt lịch / Hóa đơn</th>
                  <th className="text-left px-4 py-3">Bệnh nhân / SĐT</th>
                  <th className="text-left px-4 py-3">Khoa / Phòng / Bác sĩ</th>
                  <th className="text-left px-4 py-3">Giờ khám</th>
                  <th className="text-left px-4 py-3">Số tiền</th>
                  <th className="text-left px-4 py-3">Trạng thái</th>
                  <th className="text-right px-4 py-3">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {bookings.map((b) => (
                  <tr key={b.invoiceCode} className="border-t border-gray-100 hover:bg-gray-50/50">
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-1.5">
                        <span className="font-mono font-bold text-blue-700 text-xs">{b.bookingCode}</span>
                        <span className={`px-1.5 py-0.5 rounded text-[10px] font-bold ${
                          b.invoiceType === 'MEDICINE' ? 'bg-indigo-100 text-indigo-700' : 'bg-blue-50 text-blue-700'
                        }`}>
                          {b.invoiceType === 'MEDICINE' ? 'Tiền thuốc' : 'Phí khám'}
                        </span>
                      </div>
                      <div className="font-mono text-[11px] text-gray-500">{b.invoiceCode}</div>
                    </td>
                    <td className="px-4 py-3">
                      <div className="font-semibold text-gray-900">{b.guestFullName}</div>
                      <div className="text-xs text-gray-500">{b.guestPhone}</div>
                    </td>
                    <td className="px-4 py-3">
                      <div className="font-medium text-gray-900">{b.specialtyName}</div>
                      <div className="text-xs text-gray-500">{b.roomNumber} • {b.doctorName}</div>
                    </td>
                    <td className="px-4 py-3 text-xs text-gray-700 whitespace-nowrap">
                      {new Date(b.appointmentTime).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' })}
                    </td>
                    <td className="px-4 py-3 font-bold text-gray-900 whitespace-nowrap">
                      {fmtVnd(b.amount)}
                      <div className="text-[11px] font-normal text-gray-500">
                        {b.paymentMethod === 'CASH' ? 'Tiền mặt tại quầy' : 'Chuyển khoản QR'}
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-col gap-1 items-start">
                        <Badge status={b.invoiceStatus} />
                        <Badge status={b.appointmentStatus} />
                      </div>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex items-center gap-2">
                        {b.invoiceStatus === 'UNPAID' ? (
                          <button
                            type="button"
                            id={`confirm-cash-${b.invoiceCode}`}
                            disabled={confirmingCode === b.invoiceCode}
                            onClick={() => handleConfirmCash(b)}
                            className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-semibold rounded-lg transition-colors disabled:opacity-60"
                          >
                            {confirmingCode === b.invoiceCode ? (
                              <><Loader2 size={14} className="animate-spin" /> Đang xử lý...</>
                            ) : (
                              <><Banknote size={14} /> Thu tiền mặt</>
                            )}
                          </button>
                        ) : b.invoiceStatus === 'PAID' ? (
                          <span className="inline-flex items-center gap-1 text-xs font-semibold text-emerald-700">
                            <CheckCircle2 size={14} /> Đã thu {b.confirmedByName ? `(${b.confirmedByName})` : ''}
                          </span>
                        ) : (
                          <span className="text-xs text-gray-400">Đã hủy</span>
                        )}
                        <button
                          type="button"
                          onClick={() => handleDownloadPdf(b.invoiceCode)}
                          className="inline-flex items-center gap-1 px-2.5 py-1.5 border border-gray-200 hover:bg-gray-50 text-gray-700 text-xs font-semibold rounded-lg"
                          title="Tải hóa đơn PDF"
                        >
                          <FileDown size={13} /> PDF
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Provisioned Account Receipt Modal for Receptionist to hand to patient */}
      <Modal
        isOpen={!!confirmedReceipt}
        onClose={() => setConfirmedReceipt(null)}
        title="Biên lai Thu tiền & Tài khoản Bệnh nhân"
        size="sm"
      >
        {confirmedReceipt && (
          <div className="space-y-4">
            <div className="flex items-center gap-2 text-emerald-700 font-bold text-sm bg-emerald-50 border border-emerald-200 rounded-xl p-3">
              <CheckCircle2 size={18} /> Đã xác nhận thu {fmtVnd(confirmedReceipt.amount)} — Lịch hẹn CONFIRMED
            </div>

            <div className="text-xs space-y-1.5 bg-slate-50 rounded-xl p-3.5">
              <div className="flex justify-between"><span className="text-gray-500">Bệnh nhân:</span><strong>{confirmedReceipt.guestFullName}</strong></div>
              <div className="flex justify-between"><span className="text-gray-500">Mã đặt lịch:</span><strong className="font-mono">{confirmedReceipt.bookingCode}</strong></div>
              <div className="flex justify-between"><span className="text-gray-500">Phòng khám:</span><strong>{confirmedReceipt.roomNumber}</strong></div>
            </div>

            {confirmedReceipt.provisionedAccount && (
              <div className="border border-blue-200 bg-blue-50/50 rounded-xl p-4 space-y-2.5 text-xs">
                <div className="font-bold text-blue-800 flex items-center gap-1.5 uppercase">
                  <KeyRound size={14} /> Thông tin giao cho bệnh nhân
                </div>
                <p className="text-gray-600">{confirmedReceipt.provisionedAccount.message}</p>
                <div className="bg-white rounded-lg p-3 space-y-1.5 border border-blue-100">
                  <div className="flex justify-between">
                    <span className="text-gray-500">Mã bệnh nhân:</span>
                    <strong className="font-mono text-gray-900">{confirmedReceipt.provisionedAccount.patientCode}</strong>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-gray-500">Tên đăng nhập (SĐT):</span>
                    <strong className="font-mono text-blue-700">{confirmedReceipt.provisionedAccount.username}</strong>
                  </div>
                  {confirmedReceipt.provisionedAccount.temporaryPassword && (
                    <div className="flex items-center justify-between pt-1.5 border-t border-gray-100">
                      <span className="text-gray-500">Mật khẩu:</span>
                      <div className="flex items-center gap-1.5">
                        <code className="font-bold text-red-600 text-sm">
                          {confirmedReceipt.provisionedAccount.temporaryPassword}
                        </code>
                        <button
                          type="button"
                          onClick={() => handleCopyPassword(confirmedReceipt.provisionedAccount!.temporaryPassword!)}
                          className="inline-flex items-center gap-1 px-2 py-1 bg-blue-600 text-white rounded text-[11px] font-semibold"
                        >
                          {copiedPwd ? <><Check size={12} /> Đã chép</> : <><Copy size={12} /> Chép</>}
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            )}

            <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
              <button
                type="button"
                onClick={() => handleDownloadPdf(confirmedReceipt.invoiceCode)}
                className="inline-flex items-center gap-1.5 px-4 py-2 border border-blue-200 bg-blue-50 text-blue-700 text-sm font-semibold rounded-lg hover:bg-blue-100"
              >
                <FileDown size={15} /> Tải hóa đơn PDF
              </button>
              <button
                type="button"
                onClick={() => window.print()}
                className="px-4 py-2 border border-gray-200 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50"
              >
                In phiếu
              </button>
              <button
                type="button"
                onClick={() => setConfirmedReceipt(null)}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg"
              >
                Đóng
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};

export default CounterCashierPage;
