import React from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertTriangle, Home } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

interface ErrorPageProps { code?: 403 | 404; }

const ErrorPage: React.FC<ErrorPageProps> = ({ code = 404 }) => {
  const { user } = useAuth();
  const navigate = useNavigate();
  const homeRoute = !user ? '/login' : user.role === 'ADMIN' ? '/admin/dashboard' : user.role === 'DOCTOR' ? '/doctor/dashboard' : '/patient/home';
  const msg = code === 403
    ? { title: 'Không có quyền truy cập', desc: 'Bạn không có quyền truy cập trang này.' }
    : { title: 'Trang không tồn tại', desc: 'Trang bạn đang tìm không tồn tại hoặc đã bị xóa.' };

  return (
    <div className="min-h-screen bg-white flex items-center justify-center">
      <div className="text-center p-10">
        <div className="relative mb-6 flex items-center justify-center">
          <span className="text-[120px] font-extrabold text-gray-100 leading-none select-none">{code}</span>
          <AlertTriangle size={64} className="absolute text-gray-300" />
        </div>
        <h1 className="text-2xl font-bold text-gray-900 mb-3">{msg.title}</h1>
        <p className="text-gray-500 mb-7">{msg.desc}</p>
        <button
          id="error-home-btn"
          className="inline-flex items-center gap-2 px-5 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors"
          onClick={() => navigate(homeRoute)}
        >
          <Home size={18} /> Về trang chủ
        </button>
      </div>
    </div>
  );
};

export default ErrorPage;
