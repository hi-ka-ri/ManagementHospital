import React from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard, Users, CalendarCheck, FileText,
  Home, User, LogOut, ClipboardPlus, ClipboardList,
  ScrollText, Star, MessageSquare, Package, Banknote, Stethoscope, HeartPulse, CalendarClock, BellRing
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';

interface NavItem { to: string; icon: React.ReactNode; label: string; }

const adminNav: NavItem[] = [
  { to: '/admin/dashboard',    icon: <LayoutDashboard size={18} />, label: 'Dashboard' },
  { to: '/staff/counter',      icon: <Banknote size={18} />,        label: 'Tiếp đón & Thu ngân' },
  { to: '/admin/users',        icon: <Users size={18} />,           label: 'Quản lý người dùng' },
  { to: '/admin/schedules',    icon: <CalendarClock size={18} />,   label: 'Ca làm việc bác sĩ' },
  { to: '/admin/appointments', icon: <CalendarCheck size={18} />,   label: 'Quản lý lịch hẹn' },
  { to: '/admin/medicines',    icon: <Package size={18} />,         label: 'Kho thuốc (FEFO)' },
  { to: '/admin/records',      icon: <FileText size={18} />,        label: 'Hồ sơ bệnh án' },
  { to: '/admin/reviews',      icon: <Star size={18} />,            label: 'Đánh giá' },
  { to: '/admin/audit-logs',   icon: <ScrollText size={18} />,      label: 'Audit Log' },
  { to: '/profile',            icon: <User size={18} />,            label: 'Hồ sơ cá nhân' },
];

const receptionistNav: NavItem[] = [
  { to: '/staff/counter', icon: <Banknote size={18} />, label: 'Tiếp đón & Thu ngân' },
  { to: '/profile',       icon: <User size={18} />,     label: 'Hồ sơ cá nhân' },
];

const pharmacistNav: NavItem[] = [
  { to: '/staff/inventory', icon: <Package size={18} />, label: 'Kho thuốc (FEFO)' },
  { to: '/profile',         icon: <User size={18} />,    label: 'Hồ sơ cá nhân' },
];

const doctorNav: NavItem[] = [
  { to: '/doctor/dashboard',       icon: <LayoutDashboard size={18} />, label: 'Dashboard' },
  { to: '/doctor/exams',           icon: <Stethoscope size={18} />,     label: 'Khám & Ghi nhận xét' },
  { to: '/doctor/schedule',        icon: <CalendarClock size={18} />,   label: 'Ca làm việc & Ngày nghỉ' },
  { to: '/doctor/appointments',    icon: <CalendarCheck size={18} />,   label: 'Lịch hẹn của tôi' },
  { to: '/doctor/patients',        icon: <Users size={18} />,           label: 'Danh sách bệnh nhân' },
  { to: '/doctor/records/upload',  icon: <ClipboardPlus size={18} />,   label: 'Tạo hồ sơ bệnh án' },
  { to: '/doctor/records',         icon: <ClipboardList size={18} />,   label: 'Hồ sơ đã tạo' },
  { to: '/doctor/reviews',         icon: <Star size={18} />,            label: 'Đánh giá của tôi' },
  { to: '/profile',                icon: <User size={18} />,            label: 'Hồ sơ cá nhân' },
];

const patientNav: NavItem[] = [
  { to: '/patient/portal',           icon: <HeartPulse size={18} />,    label: 'Hồ sơ & Nhận xét BS' },
  { to: '/patient/reminders',        icon: <BellRing size={18} />,      label: 'Nhắc uống thuốc (Email)' },
  { to: '/patient/home',             icon: <Home size={18} />,          label: 'Tổng quan' },
  { to: '/patient/doctors',          icon: <Users size={18} />,         label: 'Tìm bác sĩ' },
  { to: '/patient/appointments/new', icon: <CalendarCheck size={18} />, label: 'Đặt lịch khám' },
  { to: '/patient/appointments',     icon: <ClipboardList size={18} />, label: 'Lịch sử khám bệnh' },
  { to: '/patient/records',          icon: <FileText size={18} />,      label: 'Hồ sơ bệnh án' },
  { to: '/patient/reviews',          icon: <MessageSquare size={18} />, label: 'Đánh giá của tôi' },
  { to: '/profile',                  icon: <User size={18} />,          label: 'Hồ sơ cá nhân' },
];

const Sidebar: React.FC<{ collapsed?: boolean }> = ({ collapsed }) => {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const navItems =
    user?.role === 'ADMIN'        ? adminNav :
    user?.role === 'RECEPTIONIST' ? receptionistNav :
    user?.role === 'PHARMACIST'   ? pharmacistNav :
    user?.role === 'DOCTOR'       ? doctorNav :
    patientNav;

  const handleLogout = () => { logout(); navigate('/login'); };

  return (
    <aside className={`bg-white border-r border-gray-100 flex flex-col py-4 gap-1 flex-shrink-0 transition-all duration-250 h-full overflow-y-auto ${collapsed ? 'w-16 px-2' : 'w-60 px-2'}`}>
      <nav className="flex flex-col gap-0.5 flex-1">
        {navItems.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            className={({ isActive }) =>
              `flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-all duration-150 overflow-hidden whitespace-nowrap
              ${isActive
                ? 'bg-blue-50 text-blue-700 font-semibold'
                : 'text-gray-600 hover:bg-blue-50 hover:text-blue-700'
              }`
            }
          >
            <span className="flex-shrink-0 flex items-center">{item.icon}</span>
            {!collapsed && <span className="truncate">{item.label}</span>}
          </NavLink>
        ))}
      </nav>
      <button
        onClick={handleLogout}
        className="flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium text-gray-500 hover:bg-red-50 hover:text-red-600 transition-colors w-full overflow-hidden whitespace-nowrap"
      >
        <LogOut size={18} className="flex-shrink-0" />
        {!collapsed && <span>Đăng xuất</span>}
      </button>
    </aside>
  );
};

export default Sidebar;
