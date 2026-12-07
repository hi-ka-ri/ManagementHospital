import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Users, CalendarCheck, FileText, Clock,
  UserCheck, UserX, Star, ShieldCheck,
} from 'lucide-react';
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip,
  ResponsiveContainer, PieChart, Pie, Cell,
} from 'recharts';
import StatCard from '../../components/common/StatCard';
import Badge from '../../components/common/Badge';
import { adminDashboardApi } from '../../services/api';
import type { AdminDashboardStats, MonthlyAppointmentStat, TopDoctorStat, Appointment } from '../../types';

const PIE_COLORS = ['#F59E0B', '#2563EB', '#22C55E', '#EF4444', '#8B5CF6'];

const AdminDashboard: React.FC = () => {
  const [stats, setStats] = useState<AdminDashboardStats | null>(null);
  const [monthly, setMonthly] = useState<MonthlyAppointmentStat[]>([]);
  const [topDoctors, setTopDoctors] = useState<TopDoctorStat[]>([]);
  const [byStatus, setByStatus] = useState<{ name: string; value: number }[]>([]);
  const [recentAppts, setRecentAppts] = useState<Appointment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const load = async () => {
      try {
        setLoading(true);
        const [statsRes, monthlyRes, topRes, statusRes] = await Promise.all([
          adminDashboardApi.getStats(),
          adminDashboardApi.getAppointmentsByMonth(),
          adminDashboardApi.getTopDoctors(5),
          adminDashboardApi.getAppointmentsByStatus(),
        ]);

        const s: AdminDashboardStats = statsRes.data?.data ?? statsRes.data;
        setStats(s);

        const m: MonthlyAppointmentStat[] = monthlyRes.data?.data ?? monthlyRes.data ?? [];
        setMonthly(m);

        const t: TopDoctorStat[] = topRes.data?.data ?? topRes.data ?? [];
        setTopDoctors(t);

        const statusMap: Record<string, number> = statusRes.data?.data ?? statusRes.data ?? {};
        setByStatus(Object.entries(statusMap).map(([name, value]) => ({ name, value: value as number })));

        // Get recent appointments
        const { adminAppointmentApi } = await import('../../services/api');
        const apptR = await adminAppointmentApi.getAll({ page: 0, size: 5 });
        const apptPayload = apptR.data?.data ?? apptR.data;
        setRecentAppts(apptPayload?.content ?? []);
      } catch (e: any) {
        setError(e?.response?.data?.message || 'Không thể tải dữ liệu dashboard');
      } finally {
        setLoading(false);
      }
    };
    load();
  }, []);

  if (loading) {
    return (
      <div className="p-7 max-w-[1280px]">
        <div className="grid grid-cols-4 gap-4 mb-6">
          {Array.from({ length: 8 }).map((_, i) => (
            <div key={i} className="h-24 bg-gray-100 rounded-xl animate-pulse" />
          ))}
        </div>
        <div className="grid grid-cols-2 gap-5">
          <div className="h-80 bg-gray-100 rounded-xl animate-pulse" />
          <div className="h-80 bg-gray-100 rounded-xl animate-pulse" />
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-7 flex items-center justify-center min-h-[300px]">
        <div className="text-center">
          <p className="text-red-500 font-medium">{error}</p>
          <button
            onClick={() => window.location.reload()}
            className="mt-3 px-4 py-2 bg-blue-600 text-white text-sm rounded-lg hover:bg-blue-700"
          >
            Thử lại
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Dashboard</h1>
        <p className="text-sm text-gray-500 mt-1">Tổng quan hệ thống quản lý bệnh viện</p>
      </div>

      {/* Stats grid */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-6">
        <StatCard title="Tổng người dùng" value={stats?.totalUsers ?? 0} icon={Users} color="primary" />
        <StatCard title="Bác sĩ" value={stats?.totalDoctors ?? 0} icon={ShieldCheck} color="secondary" />
        <StatCard title="Đang chờ duyệt" value={stats?.pendingAppointments ?? 0} icon={Clock} color="warning" />
        <StatCard title="Hoàn thành" value={stats?.completedAppointments ?? 0} icon={CalendarCheck} color="success" />
        <StatCard title="Tài khoản active" value={stats?.activeUsers ?? 0} icon={UserCheck} color="success" />
        <StatCard title="Tài khoản khóa" value={stats?.inactiveUsers ?? 0} icon={UserX} color="danger" />
        <StatCard title="Hồ sơ bệnh án" value={stats?.totalMedicalRecords ?? 0} icon={FileText} color="secondary" />
        <StatCard title="Tổng đánh giá" value={stats?.totalReviews ?? 0} icon={Star} color="warning" />
      </div>

      <div className="grid grid-cols-2 gap-5 mb-5">
        {/* Monthly bar chart */}
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-gray-100">
            <h2 className="text-base font-semibold text-gray-900">Lịch khám theo tháng</h2>
          </div>
          <div className="p-5">
            <ResponsiveContainer width="100%" height={240}>
              <BarChart data={monthly} margin={{ top: 5, right: 10, left: 0, bottom: 5 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#F3F4F6" />
                <XAxis dataKey="monthName" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip />
                <Bar dataKey="count" name="Lịch khám" fill="#2563EB" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Appointment status pie chart */}
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-gray-100">
            <h2 className="text-base font-semibold text-gray-900">Trạng thái lịch hẹn</h2>
          </div>
          <div className="p-5 flex items-center justify-center">
            <ResponsiveContainer width="100%" height={240}>
              <PieChart>
                <Pie
                  data={byStatus}
                  dataKey="value"
                  nameKey="name"
                  cx="50%"
                  cy="50%"
                  outerRadius={90}
                  label={({ name, value }) => `${name}: ${value}`}
                >
                  {byStatus.map((_, i) => (
                    <Cell key={i} fill={PIE_COLORS[i % PIE_COLORS.length]} />
                  ))}
                </Pie>
                <Tooltip />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-5">
        {/* Top Doctors */}
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-gray-100 flex justify-between items-center">
            <h2 className="text-base font-semibold text-gray-900">Top bác sĩ</h2>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="bg-gray-50">
                  <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide">#</th>
                  <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide">Bác sĩ</th>
                  <th className="text-right px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide">Lịch khám</th>
                </tr>
              </thead>
              <tbody>
                {topDoctors.map((d, i) => (
                  <tr key={d.doctorId} className="border-t border-gray-50 hover:bg-gray-50/60">
                    <td className="px-4 py-3 text-gray-400 font-medium">{i + 1}</td>
                    <td className="px-4 py-3">
                      <p className="font-medium text-gray-900">{d.doctorName}</p>
                      <p className="text-xs text-gray-400">{d.email}</p>
                    </td>
                    <td className="px-4 py-3 text-right font-semibold text-blue-600">{d.appointmentCount}</td>
                  </tr>
                ))}
                {topDoctors.length === 0 && (
                  <tr><td colSpan={3} className="px-4 py-6 text-center text-gray-400 text-sm">Chưa có dữ liệu</td></tr>
                )}
              </tbody>
            </table>
          </div>
        </div>

        {/* Recent appointments */}
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-gray-100 flex justify-between items-center">
            <h2 className="text-base font-semibold text-gray-900">Lịch hẹn gần đây</h2>
            <Link id="view-all-appointments" to="/admin/appointments" className="text-sm text-blue-600 hover:text-blue-800 font-medium">
              Xem tất cả →
            </Link>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="bg-gray-50">
                  <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide">Bệnh nhân</th>
                  <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide">Bác sĩ</th>
                  <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide">Ngày giờ</th>
                  <th className="text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide">TT</th>
                </tr>
              </thead>
              <tbody>
                {recentAppts.map(apt => (
                  <tr key={apt.id} className="border-t border-gray-50 hover:bg-gray-50/60 transition-colors">
                    <td className="px-4 py-3 font-medium text-gray-900">{apt.patientName}</td>
                    <td className="px-4 py-3 text-gray-600">{apt.doctorName}</td>
                    <td className="px-4 py-3 text-gray-600 text-xs">
                      {apt.appointmentTime ? new Date(apt.appointmentTime).toLocaleString('vi-VN') : '—'}
                    </td>
                    <td className="px-4 py-3"><Badge status={apt.status} /></td>
                  </tr>
                ))}
                {recentAppts.length === 0 && (
                  <tr><td colSpan={4} className="px-4 py-6 text-center text-gray-400 text-sm">Chưa có lịch hẹn</td></tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
};

export default AdminDashboard;
