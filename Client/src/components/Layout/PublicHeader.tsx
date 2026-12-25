import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import { Heart, LogIn, Bot, CalendarPlus, Search, LayoutDashboard, QrCode } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';

const PublicHeader: React.FC = () => {
  const { isAuthenticated, user } = useAuth();
  const location = useLocation();

  const portalPath =
    user?.role === 'ADMIN'
      ? '/admin/dashboard'
      : user?.role === 'RECEPTIONIST'
      ? '/staff/counter'
      : user?.role === 'PHARMACIST'
      ? '/staff/inventory'
      : user?.role === 'DOCTOR'
      ? '/doctor/dashboard'
      : '/patient/portal';

  const navLinkCls = (active: boolean) =>
    `inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm font-medium transition-colors no-underline ${
      active ? 'bg-blue-50 text-blue-700 font-semibold' : 'text-gray-600 hover:bg-gray-50 hover:text-blue-600'
    }`;

  return (
    <header className="sticky top-0 z-50 bg-white/95 backdrop-blur border-b border-gray-100 shadow-sm">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-4">
        <Link to="/" className="flex items-center gap-2.5 no-underline">
          <div className="relative w-9 h-9 bg-gradient-to-br from-blue-600 to-blue-800 rounded-xl flex items-center justify-center shadow-md shadow-blue-200">
            <Heart size={18} fill="white" className="text-white" />
            <span className="absolute -top-0.5 right-0.5 text-[10px] font-black text-white leading-none">+</span>
          </div>
          <div className="flex flex-col">
            <span className="text-lg font-bold text-blue-700 leading-tight tracking-tight">MedCare+</span>
            <span className="text-[11px] text-gray-500 leading-tight hidden sm:block">Phòng khám Đa khoa</span>
          </div>
        </Link>

        <nav className="hidden md:flex items-center gap-1">
          <Link to="/" className={navLinkCls(location.pathname === '/')}>
            Thông tin phòng khám
          </Link>
          <Link to="/triage" className={navLinkCls(location.pathname === '/triage')}>
            <Bot size={15} /> AI Tư vấn chọn khoa
          </Link>
          <Link to="/booking" className={navLinkCls(location.pathname === '/booking')}>
            <CalendarPlus size={15} /> Đặt lịch khám
          </Link>
          <Link to="/booking/lookup" className={navLinkCls(location.pathname.startsWith('/booking/'))}>
            <Search size={15} /> Tra cứu phiếu hẹn
          </Link>
          <Link to="/verify/prescription" className={navLinkCls(location.pathname.startsWith('/verify/prescription'))}>
            <QrCode size={15} /> Xác thực đơn thuốc
          </Link>
        </nav>

        <div className="flex items-center gap-2">
          {isAuthenticated ? (
            <Link
              to={portalPath}
              className="inline-flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors no-underline shadow-sm"
            >
              <LayoutDashboard size={16} /> Vào cổng của tôi
            </Link>
          ) : (
            <Link
              id="header-login-btn"
              to="/login"
              className="inline-flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors no-underline shadow-sm"
            >
              <LogIn size={16} /> Đăng nhập
            </Link>
          )}
        </div>
      </div>
    </header>
  );
};

export default PublicHeader;
