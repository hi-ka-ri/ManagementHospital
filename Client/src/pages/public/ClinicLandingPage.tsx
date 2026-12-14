import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  MapPin, Phone, Clock, Mail, Bot, CalendarPlus,
  Stethoscope, DoorOpen, Star, Loader2, ShieldCheck, ArrowRight
} from 'lucide-react';
import PublicHeader from '../../components/Layout/PublicHeader';
import { publicApi } from '../../services/api';
import type { ClinicInfo } from '../../types';

const fmtVnd = (n?: number) =>
  typeof n === 'number' ? new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n) : '—';

const ClinicLandingPage: React.FC = () => {
  const navigate = useNavigate();
  const [info, setInfo] = useState<ClinicInfo | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let mounted = true;
    publicApi
      .getClinicInfo()
      .then((res) => {
        if (!mounted) return;
        const data = res.data?.data ?? res.data;
        setInfo(data);
      })
      .catch(() => {
        if (mounted) setError('Không thể tải thông tin phòng khám lúc này. Vui lòng thử lại sau.');
      })
      .finally(() => {
        if (mounted) setLoading(false);
      });
    return () => {
      mounted = false;
    };
  }, []);

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      <PublicHeader />

      {/* Hero Section */}
      <section className="bg-gradient-to-br from-blue-700 via-blue-800 to-indigo-900 text-white">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 py-14 lg:py-20 grid lg:grid-cols-12 gap-10 items-center">
          <div className="lg:col-span-7 space-y-5">
            <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/15 text-blue-100 text-xs font-semibold">
              <ShieldCheck size={14} /> Không cần tạo tài khoản trước • Cấp hồ sơ bệnh nhân ngay sau thanh toán
            </div>
            <h1 className="text-3xl sm:text-5xl font-extrabold tracking-tight leading-tight">
              {info?.clinicName || 'Phòng khám Đa khoa MedCare+'}
            </h1>
            <p className="text-base sm:text-lg text-blue-100 max-w-2xl leading-relaxed">
              {info?.tagline || 'Chăm sóc sức khỏe chuẩn y khoa — Đặt lịch minh bạch theo khung giờ 30 phút, theo dõi sinh hiệu, đơn thuốc và nhận xét bác sĩ trực tuyến.'}
            </p>
            <div className="flex flex-wrap gap-3 pt-2">
              <Link
                id="hero-ai-triage-btn"
                to="/triage"
                className="inline-flex items-center gap-2 px-5 py-3 bg-white text-blue-800 hover:bg-blue-50 font-semibold text-sm rounded-xl shadow-lg transition-all no-underline"
              >
                <Bot size={18} /> Tư vấn triệu chứng với AI
              </Link>
              <Link
                id="hero-book-btn"
                to="/booking"
                className="inline-flex items-center gap-2 px-5 py-3 bg-emerald-500 hover:bg-emerald-600 text-white font-semibold text-sm rounded-xl shadow-lg transition-all no-underline"
              >
                <CalendarPlus size={18} /> Đặt lịch khám ngay
              </Link>
            </div>
          </div>

          <div className="lg:col-span-5">
            <div className="bg-white/10 backdrop-blur-md border border-white/20 rounded-2xl p-6 space-y-3.5 text-sm">
              <h2 className="text-base font-bold text-white mb-2">Thông tin liên hệ & Giờ làm việc</h2>
              <div className="flex items-start gap-2.5 text-blue-50">
                <MapPin size={17} className="mt-0.5 flex-shrink-0 text-emerald-300" />
                <span>{info?.address || 'Số 128 Nguyễn Văn Cừ, Quận 5, TP. Hồ Chí Minh'}</span>
              </div>
              <div className="flex items-start gap-2.5 text-blue-50">
                <Clock size={17} className="mt-0.5 flex-shrink-0 text-emerald-300" />
                <span>{info?.workingHours || 'Thứ 2 – Chủ nhật: Sáng 08:00 – 11:30 | Chiều 13:30 – 17:00'}</span>
              </div>
              <div className="flex items-start gap-2.5 text-blue-50">
                <Phone size={17} className="mt-0.5 flex-shrink-0 text-emerald-300" />
                <span>{info?.hotline || '1900 6868'}</span>
              </div>
              <div className="flex items-start gap-2.5 text-blue-50">
                <Mail size={17} className="mt-0.5 flex-shrink-0 text-emerald-300" />
                <span>{info?.email || 'cskh@medcareplus.vn'}</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 4-Step Workflow */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 -mt-7 relative z-10 w-full">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {(info?.workflowSteps || [
            'Bước 1: Tham khảo chuyên khoa hoặc dùng AI phân luồng chọn khoa & phòng khám.',
            'Bước 2: Chọn bác sĩ, khung giờ trống 30 phút và nhập thông tin bệnh nhân.',
            'Bước 3: Thanh toán QR Online (giữ chỗ 15 phút) hoặc Tiền mặt tại quầy lễ tân.',
            'Bước 4: Nhận tài khoản bệnh nhân ngay khi hóa đơn PAID để xem kết quả & nhận xét bác sĩ.',
          ]).map((step, idx) => (
            <div key={idx} className="bg-white rounded-xl border border-gray-100 shadow-sm p-4 flex items-start gap-3">
              <div className="w-8 h-8 rounded-lg bg-blue-600 text-white font-bold text-sm flex items-center justify-center flex-shrink-0">
                {idx + 1}
              </div>
              <p className="text-xs sm:text-[13px] text-gray-700 leading-relaxed">{step}</p>
            </div>
          ))}
        </div>
      </section>

      {/* Specialties & Doctors Catalog */}
      <main className="max-w-7xl mx-auto px-4 sm:px-6 py-12 flex-1 w-full">
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-7">
          <div>
            <h2 className="text-2xl font-bold text-gray-900">Danh mục Chuyên khoa & Bảng giá khám</h2>
            <p className="text-sm text-gray-500 mt-1">
              Chọn đúng chuyên khoa, xem số phòng khám và đội ngũ bác sĩ phụ trách — hoặc nhờ AI gợi ý miễn phí.
            </p>
          </div>
          <Link
            to="/triage"
            className="inline-flex items-center gap-1.5 text-sm font-semibold text-blue-600 hover:text-blue-800 no-underline"
          >
            Chưa biết nên khám khoa nào? Hỏi AI ngay <ArrowRight size={15} />
          </Link>
        </div>

        {loading ? (
          <div className="flex justify-center py-16 text-blue-600">
            <Loader2 size={32} className="animate-spin" />
          </div>
        ) : error ? (
          <div className="bg-red-50 border border-red-200 text-red-700 rounded-xl p-5 text-sm">{error}</div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {info?.specialties.map((spec) => (
              <div
                key={spec.id}
                className="bg-white rounded-2xl border border-gray-100 shadow-sm hover:shadow-md transition-shadow p-6 flex flex-col justify-between gap-5"
              >
                <div className="space-y-3">
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-2.5">
                      <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center flex-shrink-0">
                        <Stethoscope size={20} />
                      </div>
                      <div>
                        <h3 className="text-base font-bold text-gray-900">{spec.name}</h3>
                        <div className="inline-flex items-center gap-1 text-xs font-medium text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded-md mt-0.5">
                          <DoorOpen size={12} /> {spec.roomNumber}
                        </div>
                      </div>
                    </div>
                    <span className="text-sm font-bold text-blue-700 whitespace-nowrap">
                      {fmtVnd(spec.consultationFee)}
                    </span>
                  </div>

                  {spec.description && (
                    <p className="text-sm text-gray-600 leading-relaxed">{spec.description}</p>
                  )}

                  {spec.commonSymptoms && (
                    <div className="bg-slate-50 rounded-lg p-3">
                      <div className="text-[11px] font-semibold uppercase tracking-wide text-gray-500 mb-1">
                        Triệu chứng thường gặp
                      </div>
                      <p className="text-xs text-gray-700 leading-relaxed">{spec.commonSymptoms}</p>
                    </div>
                  )}

                  {/* Assigned Doctors */}
                  {spec.doctors && spec.doctors.length > 0 && (
                    <div className="pt-1 space-y-2">
                      <div className="text-[11px] font-semibold uppercase tracking-wide text-gray-500">
                        Bác sĩ phụ trách
                      </div>
                      {spec.doctors.map((doc) => (
                        <div key={doc.id} className="flex items-center justify-between gap-2 text-xs bg-blue-50/40 border border-blue-100/70 rounded-lg px-3 py-2">
                          <div>
                            <div className="font-semibold text-gray-900">
                              {doc.degree ? `${doc.degree} ` : ''}{doc.fullName}
                            </div>
                            <div className="text-gray-500">{doc.experienceYears} năm kinh nghiệm</div>
                          </div>
                          {doc.averageRating != null && (
                            <span className="inline-flex items-center gap-1 font-semibold text-amber-600">
                              <Star size={12} className="fill-amber-400 text-amber-400" /> {doc.averageRating}
                            </span>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                <div className="grid grid-cols-2 gap-2.5 pt-3 border-t border-gray-100">
                  <button
                    type="button"
                    onClick={() => navigate('/triage')}
                    className="inline-flex items-center justify-center gap-1.5 px-3 py-2 border border-blue-200 text-blue-700 hover:bg-blue-50 text-xs font-semibold rounded-lg transition-colors"
                  >
                    <Bot size={14} /> Hỏi AI
                  </button>
                  <button
                    type="button"
                    onClick={() => navigate(`/booking?specialtyId=${spec.id}`)}
                    className="inline-flex items-center justify-center gap-1.5 px-3 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold rounded-lg transition-colors"
                  >
                    <CalendarPlus size={14} /> Đặt lịch khoa này
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </main>

      <footer className="bg-white border-t border-gray-100 py-5 text-center text-xs text-gray-500">
        © {new Date().getFullYear()} Phòng khám Đa khoa MedCare+ • Đặt lịch minh bạch — Hồ sơ bệnh án bảo mật
      </footer>
    </div>
  );
};

export default ClinicLandingPage;
