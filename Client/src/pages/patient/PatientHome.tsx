import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarCheck, FileText, Clock, Star, Search } from 'lucide-react';
import Badge from '../../components/common/Badge';
import { patientApi } from '../../services/api';
import type { Appointment } from '../../types';
import { useAuth } from '../../context/AuthContext';

const PatientHome: React.FC = () => {
  const { user } = useAuth();
  const [upcoming, setUpcoming] = useState<Appointment[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    // Dùng /patient/appointments/upcoming thay vì filter thủ công
    patientApi
      .getUpcomingAppointments({ page: 0, size: 3 })
      .then((res) => {
        const payload = res.data?.data ?? res.data;
        const list = Array.isArray(payload) ? payload : (payload?.content ?? []);
        setUpcoming(list.slice(0, 3));
      })
      .catch(() => {
        // fallback to all appointments if upcoming not found
        patientApi.getAppointments({ page: 0, size: 3 }).then(r => {
          const payload = r.data?.data ?? r.data;
          const list = Array.isArray(payload) ? payload : (payload?.content ?? []);
          setUpcoming(list.filter((a: Appointment) => a.status === 'PENDING' || a.status === 'APPROVED').slice(0, 3));
        }).catch(() => {});
      })
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="p-7 max-w-[1280px]">
      {/* Welcome Banner */}
      <div className="relative bg-gradient-to-r from-blue-600 to-blue-800 rounded-2xl p-8 mb-6 overflow-hidden">
        <div className="relative z-10">
          <h1 className="text-3xl font-bold text-white mb-2">
            Xin chào, {user?.fullName || 'bạn'}! 👋
          </h1>
          <p className="text-blue-100 text-base">
            Chăm sóc sức khỏe của bạn là ưu tiên hàng đầu của chúng tôi.
          </p>
        </div>
        <div className="absolute -top-8 -right-8 w-40 h-40 bg-white/10 rounded-full" />
        <div className="absolute -bottom-10 -left-6 w-28 h-28 bg-white/10 rounded-full" />
        <Clock size={80} className="absolute right-8 bottom-4 text-white/20" />
      </div>

      {/* Shortcut Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-6">
        <Link
          to="/patient/appointments/new"
          id="shortcut-book"
          className="group bg-gradient-to-br from-blue-600 to-blue-700 rounded-2xl p-5 flex flex-col gap-3 overflow-hidden no-underline hover:shadow-xl hover:shadow-blue-200 hover:-translate-y-1 transition-all duration-200"
        >
          <div className="w-12 h-12 bg-white/20 rounded-xl flex items-center justify-center text-white">
            <CalendarCheck size={26} />
          </div>
          <h3 className="text-base font-bold text-white">Đặt lịch khám</h3>
          <p className="text-blue-100 text-xs">Chọn bác sĩ và đặt lịch</p>
        </Link>

        <Link
          to="/patient/records"
          id="shortcut-records"
          className="group bg-gradient-to-br from-teal-500 to-teal-600 rounded-2xl p-5 flex flex-col gap-3 overflow-hidden no-underline hover:shadow-xl hover:shadow-teal-200 hover:-translate-y-1 transition-all duration-200"
        >
          <div className="w-12 h-12 bg-white/20 rounded-xl flex items-center justify-center text-white">
            <FileText size={26} />
          </div>
          <h3 className="text-base font-bold text-white">Hồ sơ bệnh án</h3>
          <p className="text-teal-50 text-xs">Xem kết quả & tài liệu</p>
        </Link>

        <Link
          to="/patient/reviews"
          id="shortcut-reviews"
          className="group bg-gradient-to-br from-yellow-500 to-orange-500 rounded-2xl p-5 flex flex-col gap-3 overflow-hidden no-underline hover:shadow-xl hover:shadow-yellow-200 hover:-translate-y-1 transition-all duration-200"
        >
          <div className="w-12 h-12 bg-white/20 rounded-xl flex items-center justify-center text-white">
            <Star size={26} />
          </div>
          <h3 className="text-base font-bold text-white">Đánh giá của tôi</h3>
          <p className="text-yellow-100 text-xs">Xem phản hồi đã gửi</p>
        </Link>

        <Link
          to="/patient/doctors"
          id="shortcut-doctors"
          className="group bg-gradient-to-br from-indigo-500 to-indigo-600 rounded-2xl p-5 flex flex-col gap-3 overflow-hidden no-underline hover:shadow-xl hover:shadow-indigo-200 hover:-translate-y-1 transition-all duration-200"
        >
          <div className="w-12 h-12 bg-white/20 rounded-xl flex items-center justify-center text-white">
            <Search size={26} />
          </div>
          <h3 className="text-base font-bold text-white">Tìm bác sĩ</h3>
          <p className="text-indigo-100 text-xs">Xem & tìm bác sĩ theo tên</p>
        </Link>
      </div>

      {/* Upcoming Appointments */}
      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        <div className="flex justify-between items-center px-5 py-4 border-b border-gray-100">
          <h2 className="text-base font-semibold text-gray-900">Lịch hẹn sắp tới</h2>
          <Link to="/patient/appointments" id="view-all-patient-apts" className="text-sm text-blue-600 hover:text-blue-800 font-medium">
            Xem tất cả →
          </Link>
        </div>

        {loading ? (
          <div className="p-5 space-y-3">
            {Array.from({ length: 2 }).map((_, i) => <div key={i} className="h-14 bg-gray-100 rounded-xl animate-pulse" />)}
          </div>
        ) : upcoming.length === 0 ? (
          <div className="flex flex-col items-center gap-3 py-12 text-gray-400">
            <CalendarCheck size={40} className="opacity-30" />
            <p className="text-sm">
              Bạn chưa có lịch hẹn nào.{' '}
              <Link to="/patient/appointments/new" className="text-blue-600 hover:text-blue-800 font-medium">
                Đặt lịch ngay!
              </Link>
            </p>
          </div>
        ) : (
          <div className="divide-y divide-gray-50">
            {upcoming.map(apt => (
              <div key={apt.id} className="flex items-center gap-4 px-5 py-3.5 hover:bg-gray-50/60 transition-colors">
                <div className="flex flex-col items-center min-w-[60px] text-center">
                  <span className="text-sm font-bold text-blue-600">
                    {apt.appointmentTime ? new Date(apt.appointmentTime).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' }) : '—'}
                  </span>
                  <span className="text-xs text-gray-400 mt-0.5">
                    {apt.appointmentTime ? new Date(apt.appointmentTime).toLocaleDateString('vi-VN') : ''}
                  </span>
                </div>
                <div className="w-px h-8 bg-gray-100" />
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-semibold text-gray-900">{apt.doctorName}</p>
                  <p className="text-xs text-gray-500 mt-0.5 truncate">{apt.symptomDescription || '—'}</p>
                </div>
                <Badge status={apt.status} />
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

export default PatientHome;
