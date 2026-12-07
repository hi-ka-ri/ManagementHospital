import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import AppLayout from './components/Layout/AppLayout';

// Auth pages
import LoginPage from './pages/auth/LoginPage';
import RegisterPage from './pages/auth/RegisterPage';
import ForgotPasswordPage from './pages/auth/ForgotPasswordPage';
import ResetPasswordPage from './pages/auth/ResetPasswordPage';
import ForceChangePasswordPage from './pages/auth/ForceChangePasswordPage';
import ErrorPage from './pages/ErrorPage';

// Admin pages
import AdminDashboard from './pages/admin/AdminDashboard';
import UsersPage from './pages/admin/UsersPage';
import AppointmentsAdminPage from './pages/admin/AppointmentsPage';
import RecordsAdminPage from './pages/admin/RecordsPage';
import RecordDetailPage from './pages/admin/RecordDetailPage';
import AuditLogPage from './pages/admin/AuditLogPage';
import AdminReviewsPage from './pages/admin/AdminReviewsPage';
import MedicinesPage from './pages/admin/MedicinesPage';

// Doctor pages
import DoctorDashboard from './pages/doctor/DoctorDashboard';
import DoctorAppointmentsPage from './pages/doctor/DoctorAppointmentsPage';
import UploadRecordPage from './pages/doctor/UploadRecordPage';
import DoctorRecordsPage from './pages/doctor/DoctorRecordsPage';
import DoctorRecordDetailPage from './pages/doctor/DoctorRecordDetailPage';
import DoctorReviewsPage from './pages/doctor/DoctorReviewsPage';
import DoctorPatientsPage from './pages/doctor/DoctorPatientsPage';

// Patient pages
import PatientHome from './pages/patient/PatientHome';
import BookAppointmentPage from './pages/patient/BookAppointmentPage';
import AppointmentHistoryPage from './pages/patient/AppointmentHistoryPage';
import MyRecordsPage from './pages/patient/MyRecordsPage';
import ProfilePage from './pages/patient/ProfilePage';
import PatientReviewsPage from './pages/patient/PatientReviewsPage';
import FindDoctorsPage from './pages/patient/FindDoctorsPage';

// Loading spinner for root redirect
const Spinner = () => (
  <div className="flex items-center justify-center min-h-screen bg-gray-50">
    <div className="w-10 h-10 border-4 border-gray-200 border-t-blue-600 rounded-full animate-spin" />
  </div>
);

const RootRedirect: React.FC = () => {
  const { user, isAuthenticated, isLoading } = useAuth();
  if (isLoading) return <Spinner />;
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  if (user?.mustChangePassword) return <Navigate to="/change-password-required" replace />;
  if (user?.role === 'ADMIN') return <Navigate to="/admin/dashboard" replace />;
  if (user?.role === 'DOCTOR') return <Navigate to="/doctor/dashboard" replace />;
  return <Navigate to="/patient/home" replace />;
};

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          {/* Root */}
          <Route path="/" element={<RootRedirect />} />

          {/* Auth Routes */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/change-password-required" element={<ForceChangePasswordPage />} />
          <Route path="/403" element={<ErrorPage code={403} />} />
          <Route path="/404" element={<ErrorPage code={404} />} />

          {/* Admin Routes */}
          <Route
            path="/admin"
            element={
              <ProtectedRoute allowedRoles={['ADMIN']}>
                <AppLayout />
              </ProtectedRoute>
            }
          >
            <Route index element={<Navigate to="/admin/dashboard" replace />} />
            <Route path="dashboard" element={<AdminDashboard />} />
            <Route path="users" element={<UsersPage />} />
            <Route path="appointments" element={<AppointmentsAdminPage />} />
            <Route path="medicines" element={<MedicinesPage />} />
            <Route path="records" element={<RecordsAdminPage />} />
            <Route path="records/:id" element={<RecordDetailPage />} />
            <Route path="reviews" element={<AdminReviewsPage />} />
            <Route path="audit-logs" element={<AuditLogPage />} />
          </Route>

          {/* Doctor Routes */}
          <Route
            path="/doctor"
            element={
              <ProtectedRoute allowedRoles={['DOCTOR']}>
                <AppLayout />
              </ProtectedRoute>
            }
          >
            <Route index element={<Navigate to="/doctor/dashboard" replace />} />
            <Route path="dashboard" element={<DoctorDashboard />} />
            <Route path="appointments" element={<DoctorAppointmentsPage />} />
            <Route path="records/upload" element={<UploadRecordPage />} />
            <Route path="records" element={<DoctorRecordsPage />} />
            <Route path="records/:id" element={<DoctorRecordDetailPage />} />
            <Route path="reviews" element={<DoctorReviewsPage />} />
            <Route path="patients" element={<DoctorPatientsPage />} />
          </Route>

          {/* Patient Routes */}
          <Route
            path="/patient"
            element={
              <ProtectedRoute allowedRoles={['PATIENT']}>
                <AppLayout />
              </ProtectedRoute>
            }
          >
            <Route index element={<Navigate to="/patient/home" replace />} />
            <Route path="home" element={<PatientHome />} />
            <Route path="appointments/new" element={<BookAppointmentPage />} />
            <Route path="appointments" element={<AppointmentHistoryPage />} />
            <Route path="records" element={<MyRecordsPage />} />
            <Route path="reviews" element={<PatientReviewsPage />} />
            <Route path="doctors" element={<FindDoctorsPage />} />
          </Route>

          {/* Profile — shared across all roles */}
          <Route
            path="/profile"
            element={
              <ProtectedRoute>
                <AppLayout />
              </ProtectedRoute>
            }
          >
            <Route index element={<ProfilePage />} />
          </Route>

          {/* Fallback */}
          <Route path="*" element={<ErrorPage code={404} />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
