import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarCheck, Clock, CheckCircle, ChevronRight, FileText, Star } from 'lucide-react';
import StatCard from '../../components/common/StatCard';
import Badge from '../../components/common/Badge';
import { doctorApi } from '../../services/api';
import type { Appointment, DoctorDashboardStats } from '../../types';
import { useAuth } from '../../context/AuthContext';

const DoctorDashboard: React.FC = () => {
  const { user } = useAuth();
  const [stats, setStats] = useState<DoctorDashboardStats>({
    totalAppointments: 0,
    todayAppointments: 0,
    pendingAppointments: 0,
    completedAppointments: 0,
    totalRecords: 0,
  });
  const [todayList, setTodayList] = useState<Appointment[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const load = async () => {
      try {
        const [dashRes, todayRes] = await Promise.all([
          doctorApi.getDashboard(),
          doctorApi.getAppointmentsToday({ page: 0, size: 5 }),
        ]);

        const s = dashRes.data?.data ?? dashRes.data;
        if (s) setStats(s);

        const payload = todayRes.data?.data ?? todayRes.data;
        const list = Array.isArray(payload) ? payload : (payload?.content ?? []);
        setTodayList(list.slice(0, 5));
      } catch {
        // fallback: load today appointments directly
        try {
          const todayRes = await doctorApi.getAppointmentsToday({ page: 0, size: 5 });
          const payload = todayRes.data?.data ?? todayRes.data;
          const list = Array.isArray(payload) ? payload : (payload?.content ?? []);
          setTodayList(list);
          setStats(s => ({
            ...s,
            todayAppointments: list.length,
            pendingAppointments: list.filter((a: Appointment) => a.status === 'PENDING').length,
          }));
        } catch { /* ignore */ }
      } finally {
        setLoading(false);
      }
    };
    load();
  }, []);

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Xin chào, {user?.fullName || 'Bác sĩ'}! 👋</h1>
        <p className="text-sm text-gray-500 mt-1">Đây là tổng quan hoạt động của bạn.</p>
      </div>

      {/* Stats */}
      <div className="grid grid-cols-2 md:grid-cols-5 gap-4 mb-6">
        <StatCard title="Hôm nay" value={stats.todayAppointments} icon={CalendarCheck} color="primary" />
        <StatCard title="Chờ duyệt" value={stats.pendingAppointments} icon={Clock} color="warning" />
        <StatCard title="Hoàn thành" value={stats.completedAppointments} icon={CheckCircle} color="success" />
        <StatCard title="Tổng lịch hẹn" value={stats.totalAppointments} icon={CalendarCheck} color="secondary" />
        <StatCard title="Hồ sơ bệnh án" value={stats.totalRecords} icon={FileText} color="secondary" />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
        {/* Today appointments */}
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-gray-100 flex justify-between items-center">
            <h2 className="text-base font-semibold text-gray-900">Lịch hẹn hôm nay</h2>
            <Link
              id="view-all-doctor-apts"
              to="/doctor/appointments"
              className="flex items-center gap-1 text-sm text-blue-600 hover:text-blue-800 font-medium"
            >
              Xem tất cả <ChevronRight size={16} />
            </Link>
          </div>
          {loading ? (
            <div className="p-6 space-y-3">
              {Array.from({ length: 3 }).map((_, i) => (
                <div key={i} className="h-14 bg-gray-100 rounded-xl animate-pulse" />
              ))}
            </div>
          ) : todayList.length === 0 ? (
            <div className="flex flex-col items-center gap-3 py-12 text-gray-400">
              <CalendarCheck size={36} className="opacity-30" />
              <p className="text-sm">Không có lịch hẹn hôm nay</p>
            </div>
          ) : (
            <div className="divide-y divide-gray-50">
              {todayList.map(apt => (
                <div key={apt.id} className="flex items-center gap-4 px-5 py-3.5 hover:bg-gray-50/60 transition-colors">
                  <div className="flex flex-col items-center min-w-[56px] text-center">
                    <span className="text-sm font-bold text-blue-600">
                      {apt.appointmentTime ? new Date(apt.appointmentTime).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' }) : '—'}
                    </span>
                  </div>
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-semibold text-gray-900">{apt.patientName}</p>
                    <p className="text-xs text-gray-500 mt-0.5 truncate">{apt.symptomDescription || '—'}</p>
                  </div>
                  <Badge status={apt.status} />
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Quick links */}
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-gray-100">
            <h2 className="text-base font-semibold text-gray-900">Thao tác nhanh</h2>
          </div>
          <div className="p-5 grid grid-cols-2 gap-3">
            {[
              { to: '/doctor/appointments', icon: CalendarCheck, label: 'Tất cả lịch hẹn', color: 'bg-blue-50 text-blue-600' },
              { to: '/doctor/records/upload', icon: FileText, label: 'Tạo hồ sơ bệnh án', color: 'bg-teal-50 text-teal-600' },
              { to: '/doctor/records', icon: FileText, label: 'Hồ sơ đã tạo', color: 'bg-indigo-50 text-indigo-600' },
              { to: '/doctor/reviews', icon: Star, label: 'Đánh giá của tôi', color: 'bg-yellow-50 text-yellow-600' },
              { to: '/doctor/patients', icon: CheckCircle, label: 'Danh sách bệnh nhân', color: 'bg-green-50 text-green-600' },
              { to: '/profile', icon: Clock, label: 'Hồ sơ cá nhân', color: 'bg-gray-50 text-gray-600' },
            ].map(item => (
              <Link
                key={item.to}
                to={item.to}
                className="flex items-center gap-3 p-3 rounded-xl hover:shadow-sm border border-gray-100 transition-all hover:-translate-y-0.5"
              >
                <span className={`w-9 h-9 rounded-lg flex items-center justify-center flex-shrink-0 ${item.color}`}>
                  <item.icon size={18} />
                </span>
                <span className="text-sm font-medium text-gray-700">{item.label}</span>
              </Link>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};

export default DoctorDashboard;
