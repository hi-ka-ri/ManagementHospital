import React, { useEffect, useState, useCallback } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  CheckCircle2, Clock, Copy, Check, QrCode, Banknote,
  Loader2, Search, KeyRound, LogIn, AlertTriangle, FileDown, ShieldCheck
} from 'lucide-react';
import PublicHeader from '../../components/Layout/PublicHeader';
import Badge from '../../components/common/Badge';
import { publicApi } from '../../services/api';
import type { GatewayCheckoutResponse, PublicBookingResponse } from '../../types';
import { triggerBlobDownload } from '../../utils/pdfDownload';

const fmtVnd = (n?: number) =>
  typeof n === 'number' ? new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n) : '—';

const PublicInvoicePage: React.FC = () => {
  const { code } = useParams<{ code: string }>();
  const location = useLocation();
  const navigate = useNavigate();

  const initialBooking = (location.state as { booking?: PublicBookingResponse } | null)?.booking || null;

  const [lookupInput, setLookupInput] = useState(code && code !== 'lookup' ? code : '');
  const [lookupError, setLookupError] = useState('');
  const [booking, setBooking] = useState<PublicBookingResponse | null>(initialBooking);
  const [loading, setLoading] = useState(!initialBooking && !!code && code !== 'lookup');
  const [confirming, setConfirming] = useState(false);
  const [gatewayLoading, setGatewayLoading] = useState<'VNPAY' | 'MOMO' | null>(null);
  const [downloadingPdf, setDownloadingPdf] = useState(false);
  const [apiError, setApiError] = useState('');
  const [copiedKey, setCopiedKey] = useState('');
  const [secondsLeft, setSecondsLeft] = useState<number | null>(null);

  const fetchBooking = useCallback(async (targetCode: string) => {
    setLoading(true);
    setApiError('');
    try {
      const res = await publicApi.getBooking(targetCode);
      setBooking(res.data?.data ?? res.data);
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setBooking(null);
      setApiError(apiErr.response?.data?.message || 'Không tìm thấy phiếu đặt lịch hoặc hóa đơn này.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (code && code !== 'lookup' && (!booking || booking.bookingCode !== code)) {
      fetchBooking(code);
    }
  }, [code, booking, fetchBooking]);

  // 15-minute live countdown for PENDING_PAYMENT ONLINE QR bookings
  useEffect(() => {
    if (!booking?.paymentExpiresAt || booking.invoiceStatus !== 'UNPAID' || booking.bookingType !== 'ONLINE') {
      setSecondsLeft(null);
      return;
    }
    const expiresMs = new Date(booking.paymentExpiresAt).getTime();
    const tick = () => {
      const diff = Math.max(0, Math.floor((expiresMs - Date.now()) / 1000));
      setSecondsLeft(diff);
    };
    tick();
    const timer = setInterval(tick, 1000);
    return () => clearInterval(timer);
  }, [booking]);

  const handleLookupSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!lookupInput.trim()) {
      setLookupError('Vui lòng nhập Mã đặt lịch (BK-...) hoặc Mã hóa đơn (INV-...)');
      return;
    }
    setLookupError('');
    navigate(`/booking/${encodeURIComponent(lookupInput.trim())}`);
    fetchBooking(lookupInput.trim());
  };

  const handleConfirmDemoQr = async () => {
    if (!booking) return;
    setConfirming(true);
    setApiError('');
    try {
      const res = await publicApi.confirmDemoQrPayment(booking.invoiceCode);
      setBooking(res.data?.data ?? res.data);
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setApiError(apiErr.response?.data?.message || 'Xác nhận thanh toán thất bại.');
    } finally {
      setConfirming(false);
    }
  };

  const handleSandboxGatewayPay = async (gateway: 'VNPAY' | 'MOMO') => {
    if (!booking) return;
    setGatewayLoading(gateway);
    setApiError('');
    try {
      const checkoutRes =
        gateway === 'VNPAY'
          ? await publicApi.createVnPayCheckout(booking.invoiceCode)
          : await publicApi.createMoMoCheckout(booking.invoiceCode);
      const checkout: GatewayCheckoutResponse = checkoutRes.data?.data ?? checkoutRes.data;
      const ipnRes =
        gateway === 'VNPAY'
          ? await publicApi.confirmVnPayIpn(checkout.sandboxIpnPayload)
          : await publicApi.confirmMoMoIpn(checkout.sandboxIpnPayload);
      setBooking(ipnRes.data?.data ?? ipnRes.data);
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setApiError(apiErr.response?.data?.message || `Thanh toán ${gateway} Sandbox thất bại.`);
    } finally {
      setGatewayLoading(null);
    }
  };

  const handleDownloadPdf = async () => {
    if (!booking) return;
    setDownloadingPdf(true);
    try {
      const res = await publicApi.downloadInvoicePdf(booking.invoiceCode);
      triggerBlobDownload(res, `HoaDon-${booking.invoiceCode}.pdf`);
    } catch {
      setApiError('Không thể tải file PDF hóa đơn lúc này.');
    } finally {
      setDownloadingPdf(false);
    }
  };

  const copyText = async (key: string, text: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedKey(key);
      setTimeout(() => setCopiedKey(''), 2000);
    } catch {
      // ignore clipboard errors
    }
  };

  const formatCountdown = (sec: number) => {
    const m = Math.floor(sec / 60);
    const s = sec % 60;
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  };

  const checkInQrImage = booking
    ? `https://api.qrserver.com/v1/create-qr-code/?size=220x220&data=${encodeURIComponent(booking.qrPayload || booking.bookingCode)}`
    : '';

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      <PublicHeader />

      <main className="max-w-4xl mx-auto px-4 sm:px-6 py-9 flex-1 w-full space-y-6">
        {/* Lookup bar */}
        <form
          onSubmit={handleLookupSubmit}
          className="bg-white rounded-2xl border border-gray-100 shadow-sm p-4 flex flex-col sm:flex-row gap-3 items-start"
          noValidate
        >
          <div className="flex-1 w-full">
            <input
              id="lookup-booking-code"
              className={`w-full px-3.5 py-2.5 border rounded-xl text-sm outline-none focus:ring-2 transition-all ${
                lookupError
                  ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
                  : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
              }`}
              placeholder="Nhập Mã đặt lịch (BK-...) hoặc Mã hóa đơn (INV-...) để tra cứu"
              value={lookupInput}
              onChange={(e) => {
                setLookupInput(e.target.value);
                if (lookupError) setLookupError('');
              }}
            />
            {lookupError && <p className="text-xs text-red-500 mt-1">{lookupError}</p>}
          </div>
          <button
            type="submit"
            className="inline-flex items-center gap-1.5 px-5 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-xl transition-colors flex-shrink-0"
          >
            <Search size={16} /> Tra cứu
          </button>
        </form>

        {apiError && (
          <div className="px-4 py-3 rounded-xl bg-red-50 border border-red-200 text-red-700 text-sm font-medium">
            {apiError}
          </div>
        )}

        {loading ? (
          <div className="flex justify-center py-16 text-blue-600">
            <Loader2 size={32} className="animate-spin" />
          </div>
        ) : booking ? (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            {/* Left: Booking & Invoice Details */}
            <div className="lg:col-span-7 bg-white rounded-2xl border border-gray-100 shadow-sm p-6 space-y-4">
              <div className="flex items-start justify-between gap-3 border-b border-gray-100 pb-4">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-xs text-gray-500">Mã đặt lịch</span>
                    {booking.invoiceType === 'MEDICINE' && (
                      <span className="px-2 py-0.5 rounded-full text-[11px] font-bold bg-indigo-100 text-indigo-700">
                        Hóa đơn tiền thuốc
                      </span>
                    )}
                  </div>
                  <div className="text-xl font-extrabold text-blue-700 font-mono">{booking.bookingCode}</div>
                  <div className="text-xs text-gray-500 mt-0.5">Hóa đơn: <code className="font-semibold text-gray-800">{booking.invoiceCode}</code></div>
                </div>
                <div className="flex flex-col items-end gap-1.5">
                  <Badge status={booking.appointmentStatus} />
                  <Badge status={booking.invoiceStatus} />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3 text-sm">
                <div>
                  <div className="text-xs text-gray-500">Bệnh nhân</div>
                  <div className="font-semibold text-gray-900">{booking.guestFullName}</div>
                </div>
                <div>
                  <div className="text-xs text-gray-500">Số điện thoại</div>
                  <div className="font-semibold text-gray-900">{booking.guestPhone}</div>
                </div>
                <div>
                  <div className="text-xs text-gray-500">Chuyên khoa</div>
                  <div className="font-semibold text-gray-900">{booking.specialtyName}</div>
                </div>
                <div>
                  <div className="text-xs text-gray-500">Phòng khám</div>
                  <div className="font-semibold text-emerald-700">{booking.roomNumber || '—'}</div>
                </div>
                <div>
                  <div className="text-xs text-gray-500">Bác sĩ phụ trách</div>
                  <div className="font-semibold text-gray-900">{booking.doctorName}</div>
                </div>
                <div>
                  <div className="text-xs text-gray-500">Thời gian khám</div>
                  <div className="font-semibold text-gray-900">
                    {booking.appointmentTime ? new Date(booking.appointmentTime).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' }) : '—'}
                  </div>
                </div>
              </div>

              <div className="pt-3 border-t border-gray-100 flex items-center justify-between">
                <span className="text-sm text-gray-600">Số tiền thanh toán</span>
                <span className="text-xl font-extrabold text-blue-700">{fmtVnd(booking.amount)}</span>
              </div>

              <div className="flex justify-end">
                <button
                  type="button"
                  id="download-invoice-pdf-btn"
                  disabled={downloadingPdf}
                  onClick={handleDownloadPdf}
                  className="inline-flex items-center gap-1.5 px-3.5 py-2 border border-blue-200 bg-blue-50 hover:bg-blue-100 text-blue-700 text-xs font-semibold rounded-xl transition-colors disabled:opacity-60"
                >
                  {downloadingPdf ? <Loader2 size={14} className="animate-spin" /> : <FileDown size={14} />}
                  Tải hóa đơn PDF (Tiếng Việt)
                </button>
              </div>

              {booking.notice && (
                <div className="text-xs bg-slate-50 border border-gray-200 rounded-xl p-3.5 text-gray-700 leading-relaxed">
                  {booking.notice}
                </div>
              )}
            </div>

            {/* Right: Payment Action / QR / Provisioned Account */}
            <div className="lg:col-span-5 space-y-4">
              {/* CASE 1: PAID -> Show success & provisioned patient account */}
              {booking.invoiceStatus === 'PAID' && (
                <div className="bg-emerald-50 border border-emerald-200 rounded-2xl p-6 space-y-4">
                  <div className="flex items-center gap-2.5 text-emerald-800">
                    <CheckCircle2 size={24} className="text-emerald-600" />
                    <div>
                      <h2 className="text-base font-bold">Thanh toán thành công!</h2>
                      <p className="text-xs text-emerald-700">Lịch khám đã được xác nhận (CONFIRMED).</p>
                    </div>
                  </div>

                  {booking.provisionedAccount && (
                    <div className="bg-white rounded-xl border border-emerald-200 p-4 space-y-2.5 text-sm">
                      <div className="flex items-center gap-1.5 font-bold text-gray-900 text-xs uppercase tracking-wide">
                        <KeyRound size={14} className="text-emerald-600" /> Tài khoản Cổng Bệnh nhân
                      </div>
                      <p className="text-xs text-gray-600">{booking.provisionedAccount.message}</p>
                      <div className="space-y-1.5 text-xs bg-slate-50 rounded-lg p-3">
                        <div className="flex justify-between">
                          <span className="text-gray-500">Mã bệnh nhân:</span>
                          <strong className="font-mono text-gray-900">{booking.provisionedAccount.patientCode}</strong>
                        </div>
                        <div className="flex justify-between">
                          <span className="text-gray-500">Tên đăng nhập (SĐT):</span>
                          <strong className="font-mono text-blue-700">{booking.provisionedAccount.username}</strong>
                        </div>
                        {booking.provisionedAccount.temporaryPassword && (
                          <div className="flex items-center justify-between pt-1 border-t border-gray-200">
                            <span className="text-gray-500">Mật khẩu:</span>
                            <div className="flex items-center gap-1.5">
                              <code id="provisioned-password" className="font-bold text-red-600 text-sm">
                                {booking.provisionedAccount.temporaryPassword}
                              </code>
                              <button
                                type="button"
                                onClick={() => copyText('pwd', booking.provisionedAccount!.temporaryPassword!)}
                                className="p-1 rounded bg-blue-50 text-blue-600 hover:bg-blue-100"
                                title="Sao chép mật khẩu"
                              >
                                {copiedKey === 'pwd' ? <Check size={13} /> : <Copy size={13} />}
                              </button>
                            </div>
                          </div>
                        )}
                      </div>
                    </div>
                  )}

                  <Link
                    to="/login"
                    className="w-full inline-flex items-center justify-center gap-2 py-2.5 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-xl transition-colors no-underline"
                  >
                    <LogIn size={16} /> Đăng nhập Cổng Bệnh nhân ngay
                  </Link>
                </div>
              )}

              {/* CASE 2: ONLINE QR / MEDICINE UNPAID */}
              {booking.invoiceStatus === 'UNPAID' && (booking.bookingType === 'ONLINE' || booking.invoiceType === 'MEDICINE') && (
                <div className="bg-white border border-blue-200 rounded-2xl shadow-sm p-6 space-y-4 text-center">
                  <div className="flex items-center justify-center gap-2 text-blue-700 font-bold text-sm">
                    <QrCode size={18} /> Quét mã VietQR hoặc Cổng thanh toán Sandbox
                  </div>

                  {secondsLeft !== null && (
                    <div className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold ${
                      secondsLeft <= 120 ? 'bg-red-100 text-red-700' : 'bg-amber-100 text-amber-800'
                    }`}>
                      <Clock size={14} /> Thời gian giữ chỗ còn lại: {formatCountdown(secondsLeft)}
                    </div>
                  )}

                  {booking.qrPayload && (
                    <div className="flex justify-center">
                      <img
                        src={booking.qrPayload}
                        alt="VietQR thanh toán"
                        className="w-56 h-56 object-contain rounded-xl border border-gray-200 p-1 bg-white"
                      />
                    </div>
                  )}

                  {booking.transferContent && (
                    <div className="bg-slate-50 rounded-xl p-3 text-xs space-y-1 text-left">
                      <div className="text-gray-500">Nội dung chuyển khoản chính xác:</div>
                      <div className="flex items-center justify-between gap-2">
                        <code className="font-bold text-blue-700">{booking.transferContent}</code>
                        <button
                          type="button"
                          onClick={() => copyText('content', booking.transferContent!)}
                          className="inline-flex items-center gap-1 px-2 py-1 bg-blue-50 text-blue-700 rounded-md hover:bg-blue-100 font-semibold"
                        >
                          {copiedKey === 'content' ? <><Check size={12} /> Đã chép</> : <><Copy size={12} /> Chép</>}
                        </button>
                      </div>
                    </div>
                  )}

                  <div className="grid grid-cols-2 gap-2 pt-1">
                    <button
                      type="button"
                      disabled={!!gatewayLoading || confirming || secondsLeft === 0}
                      onClick={() => handleSandboxGatewayPay('VNPAY')}
                      className="inline-flex items-center justify-center gap-1.5 py-2 px-3 bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold rounded-xl disabled:opacity-60"
                    >
                      {gatewayLoading === 'VNPAY' ? <Loader2 size={14} className="animate-spin" /> : <ShieldCheck size={14} />}
                      VNPay Sandbox (HMAC)
                    </button>
                    <button
                      type="button"
                      disabled={!!gatewayLoading || confirming || secondsLeft === 0}
                      onClick={() => handleSandboxGatewayPay('MOMO')}
                      className="inline-flex items-center justify-center gap-1.5 py-2 px-3 bg-pink-600 hover:bg-pink-700 text-white text-xs font-semibold rounded-xl disabled:opacity-60"
                    >
                      {gatewayLoading === 'MOMO' ? <Loader2 size={14} className="animate-spin" /> : <ShieldCheck size={14} />}
                      MoMo Sandbox (HMAC)
                    </button>
                  </div>

                  <button
                    type="button"
                    id="demo-confirm-qr-btn"
                    disabled={confirming || !!gatewayLoading || secondsLeft === 0}
                    onClick={handleConfirmDemoQr}
                    className="w-full inline-flex items-center justify-center gap-2 py-2.5 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-xl transition-colors disabled:opacity-60"
                  >
                    {confirming ? <><Loader2 size={16} className="animate-spin" /> Đang xác nhận...</> : 'Giả lập thanh toán QR thành công (Demo)'}
                  </button>
                </div>
              )}

              {/* CASE 3: COUNTER CASH UNPAID */}
              {booking.invoiceStatus === 'UNPAID' && booking.bookingType === 'AT_COUNTER' && booking.invoiceType !== 'MEDICINE' && (
                <div className="bg-white border border-orange-200 rounded-2xl shadow-sm p-6 space-y-4 text-center">
                  <div className="flex items-center justify-center gap-2 text-orange-700 font-bold text-sm">
                    <Banknote size={18} /> Phiếu hẹn Thanh toán Tiền mặt Tại quầy
                  </div>
                  <div className="flex justify-center">
                    <img
                      src={checkInQrImage}
                      alt="QR Check-in tại quầy"
                      className="w-44 h-44 rounded-xl border border-gray-200 p-2 bg-white"
                    />
                  </div>
                  <div className="bg-orange-50 border border-orange-200 rounded-xl p-3.5 text-xs text-orange-900 leading-relaxed text-left">
                    Vui lòng đến <strong>Quầy Lễ tân trước giờ hẹn 15 phút</strong>, xuất trình mã{' '}
                    <strong className="font-mono">{booking.bookingCode}</strong> để thanh toán tiền mặt. Tài khoản theo dõi hồ sơ bệnh án sẽ được cấp ngay sau khi lễ tân xác nhận thu tiền.
                  </div>
                </div>
              )}

              {/* CASE 4: CANCELLED / EXPIRED */}
              {booking.invoiceStatus === 'CANCELLED' && (
                <div className="bg-gray-100 border border-gray-300 rounded-2xl p-6 space-y-3 text-center">
                  <AlertTriangle size={28} className="mx-auto text-gray-500" />
                  <h2 className="text-base font-bold text-gray-800">Phiếu hẹn đã hết hạn / bị hủy</h2>
                  <p className="text-xs text-gray-600">
                    Khung giờ khám đã được giải phóng và tài khoản bệnh nhân chưa được tạo.
                  </p>
                  <Link
                    to="/booking"
                    className="inline-flex items-center justify-center px-5 py-2 bg-blue-600 text-white text-sm font-semibold rounded-xl no-underline"
                  >
                    Đặt lịch mới
                  </Link>
                </div>
              )}
            </div>
          </div>
        ) : (
          <div className="bg-white rounded-2xl border border-gray-100 p-10 text-center text-sm text-gray-500">
            Nhập Mã đặt lịch (<code>BK-...</code>) hoặc Mã hóa đơn (<code>INV-...</code>) ở ô phía trên để xem trạng thái phiếu khám và thanh toán.
          </div>
        )}
      </main>
    </div>
  );
};

export default PublicInvoicePage;
