import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { LogOut, Heart, Menu } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import NotificationBell from '../common/NotificationBell';

interface HeaderProps { onMenuToggle?: () => void; }

const Header: React.FC<HeaderProps> = ({ onMenuToggle }) => {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const handleLogout = () => { logout(); navigate('/login'); };

  const roleLabel: Record<string, string> = {
    ADMIN: 'Quản trị viên',
    DOCTOR: 'Bác sĩ',
    PATIENT: 'Bệnh nhân',
    RECEPTIONIST: 'Lễ tân / Thu ngân',
    PHARMACIST: 'Dược sĩ',
  };

  return (
    <header className="fixed top-0 left-0 right-0 h-[60px] bg-white border-b border-gray-100 flex items-center justify-between px-5 z-[100] shadow-sm">
      <div className="flex items-center gap-3">
        {onMenuToggle && (
          <button
            id="menu-toggle-btn"
            className="flex items-center p-1.5 rounded-lg text-gray-500 hover:bg-gray-100 hover:text-blue-600 transition-colors"
            onClick={onMenuToggle}
            aria-label="Toggle menu"
          >
            <Menu size={22} />
          </button>
        )}
        <Link to="/" className="flex items-center gap-2.5 no-underline hover:no-underline">
          <div className="relative w-9 h-9 bg-gradient-to-br from-blue-600 to-blue-800 rounded-xl flex items-center justify-center shadow-md shadow-blue-200">
            <Heart size={18} fill="white" className="text-white" />
            <span className="absolute -top-0.5 right-0.5 text-[10px] font-black text-white leading-none">+</span>
          </div>
          <span className="text-lg font-bold text-blue-600 tracking-tight">MedCare+</span>
        </Link>
      </div>

      {user && (
        <div className="flex items-center gap-2.5">
          <NotificationBell />
          <Link
            id="profile-link"
            to="/profile"
            className="flex items-center gap-2.5 px-3 py-1.5 rounded-lg hover:bg-gray-50 transition-colors no-underline hover:no-underline"
          >
            <div className="w-8 h-8 rounded-full bg-gradient-to-br from-blue-600 to-teal-500 flex items-center justify-center text-white font-bold text-sm flex-shrink-0">
              {user.fullName.charAt(0).toUpperCase()}
            </div>
            <div className="hidden sm:flex flex-col">
              <span className="text-[13px] font-semibold text-gray-900 leading-tight">{user.fullName}</span>
              <span className="text-[11px] text-gray-500">{roleLabel[user.role] || user.role}</span>
            </div>
          </Link>
          <button
            id="logout-btn"
            className="flex items-center p-2 rounded-lg text-gray-400 hover:bg-red-50 hover:text-red-500 transition-colors"
            onClick={handleLogout}
            title="Đăng xuất"
          >
            <LogOut size={18} />
          </button>
        </div>
      )}
    </header>
  );
};

export default Header;
