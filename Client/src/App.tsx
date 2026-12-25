import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import AppLayout from './components/Layout/AppLayout';

// Public Clinic Portal pages (Guest – no login required)
import ClinicLandingPage from './pages/public/ClinicLandingPage';
import PublicAiTriagePage from './pages/public/PublicAiTriagePage';
import PublicBookingPage from './pages/public/PublicBookingPage';
import PublicInvoicePage from './pages/public/PublicInvoicePage';
import PrescriptionVerifyPage from './pages/public/PrescriptionVerifyPage';

// Auth pages (NO public /register route)
import LoginPage from './pages/auth/LoginPage';
import ForgotPasswordPage from './pages/auth/ForgotPasswordPage';
import ResetPasswordPage from './pages/auth/ResetPasswordPage';
import ForceChangePasswordPage from './pages/auth/ForceChangePasswordPage';
import ErrorPage from './pages/ErrorPage';

// Staff Counter page (Receptionist / Admin)
import CounterCashierPage from './pages/staff/CounterCashierPage';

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
import DoctorExamPage from './pages/doctor/DoctorExamPage';
import DoctorSchedulePage from './pages/doctor/DoctorSchedulePage';
import UploadRecordPage from './pages/doctor/UploadRecordPage';
import DoctorRecordsPage from './pages/doctor/DoctorRecordsPage';
import DoctorRecordDetailPage from './pages/doctor/DoctorRecordDetailPage';
import DoctorReviewsPage from './pages/doctor/DoctorReviewsPage';
import DoctorPatientsPage from './pages/doctor/DoctorPatientsPage';

// Patient pages
import PatientPortalPage from './pages/patient/PatientPortalPage';
import MedicationRemindersPage from './pages/patient/MedicationRemindersPage';
import PatientHome from './pages/patient/PatientHome';
import BookAppointmentPage from './pages/patient/BookAppointmentPage';
import AppointmentHistoryPage from './pages/patient/AppointmentHistoryPage';
import MyRecordsPage from './pages/patient/MyRecordsPage';
import ProfilePage from './pages/patient/ProfilePage';
import PatientReviewsPage from './pages/patient/PatientReviewsPage';
import FindDoctorsPage from './pages/patient/FindDoctorsPage';

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          {/* Public Clinic Portal */}
          <Route path="/" element={<ClinicLandingPage />} />
          <Route path="/triage" element={<PublicAiTriagePage />} />
          <Route path="/booking" element={<PublicBookingPage />} />
          <Route path="/booking/:code" element={<PublicInvoicePage />} />
          <Route path="/verify/prescription" element={<PrescriptionVerifyPage />} />
          <Route path="/verify/prescription/:code" element={<PrescriptionVerifyPage />} />

          {/* Auth Routes (public self-registration disabled -> redirect to /booking) */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<Navigate to="/booking" replace />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/change-password-required" element={<ForceChangePasswordPage />} />
          <Route path="/403" element={<ErrorPage code={403} />} />
          <Route path="/404" element={<ErrorPage code={404} />} />

          {/* Staff Counter (Receptionist & Admin) & Inventory (Pharmacist & Admin) */}
          <Route
            path="/staff"
            element={
              <ProtectedRoute allowedRoles={['RECEPTIONIST', 'PHARMACIST', 'ADMIN']}>
                <AppLayout />
              </ProtectedRoute>
            }
          >
            <Route index element={<Navigate to="/staff/counter" replace />} />
            <Route path="counter" element={<CounterCashierPage />} />
            <Route path="inventory" element={<MedicinesPage />} />
          </Route>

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
            <Route path="schedules" element={<DoctorSchedulePage />} />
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
            <Route path="exams" element={<DoctorExamPage />} />
            <Route path="schedule" element={<DoctorSchedulePage />} />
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
            <Route index element={<Navigate to="/patient/portal" replace />} />
            <Route path="portal" element={<PatientPortalPage />} />
            <Route path="reminders" element={<MedicationRemindersPage />} />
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
