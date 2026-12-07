// ===================== AUTH =====================
export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  fullName: string;
  username: string;
  email: string;
  phone: string;
  password: string;
}

export interface JwtResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  mustChangePassword?: boolean;
}

export interface AuthUser {
  id: number;
  username: string;
  email: string;
  fullName: string;
  role: 'ADMIN' | 'DOCTOR' | 'PATIENT';
  token: string;
  mustChangePassword?: boolean;
}

// ===================== USER =====================
export interface User {
  id: number;
  fullName: string;
  username: string;
  email: string;
  phone: string;
  role: 'ADMIN' | 'DOCTOR' | 'PATIENT';
  active: boolean; // backend field is 'active', not 'enabled'
  mustChangePassword?: boolean;
}

export interface UserCreateRequest {
  fullName: string;
  username: string;
  email: string;
  phone: string;
  password: string;
  role: 'ADMIN' | 'DOCTOR' | 'PATIENT';
}

// ===================== APPOINTMENT =====================
export type AppointmentStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED' | 'COMPLETED';

export interface Appointment {
  id: number;
  patientId: number;
  patientName: string;
  doctorId: number;
  doctorName: string;
  appointmentTime: string; // ISO LocalDateTime: "2025-07-17T09:00:00"
  symptomDescription: string;
  status: AppointmentStatus;
}

export interface AppointmentCreateRequest {
  doctorId: number;
  appointmentTime: string; // ISO LocalDateTime
  symptomDescription: string;
}

// ===================== MEDICINE =====================
export interface Medicine {
  id: number;
  name: string;
  unit: string;
  quantity: number;
  price: number;
}

export interface PrescribedMedicine {
  id: number;
  medicineId: number;
  medicineName: string;
  unit: string;
  quantity: number;
  price: number;
  instruction?: string;
}

export interface PrescribedMedicineRequest {
  medicineId: number;
  quantity: number;
  instruction?: string;
}

// ===================== MEDICAL RECORD =====================
export interface MedicalRecord {
  id: number;
  appointmentId: number;
  patientId: number;
  patientName: string;
  doctorId: number;
  doctorName: string;
  diagnosis: string;
  medicines?: PrescribedMedicine[];
  symptomDescription?: string;
  fileUrl: string;
  createdAt: string;
}

export interface MedicalRecordCreateRequest {
  appointmentId: number;
  diagnosis: string;
  medicines?: PrescribedMedicineRequest[];
}

// ===================== REVIEW =====================
export interface Review {
  id: number;
  patientId: number;
  patientName: string;
  doctorId: number;
  doctorName: string;
  appointmentId: number;
  rating: number;
  comment: string;
  createdAt: string;
}

export interface ReviewCreateRequest {
  appointmentId: number;
  rating: number; // 1-5
  comment: string;
}

export interface DoctorDetailResponse {
  id: number;
  username: string;
  fullName: string;
  email: string;
  phone: string;
  active: boolean;
  averageRating: number | null;
  totalReviews: number;
  recentReviews: Review[];
}

// ===================== AUDIT LOG =====================
export interface AuditLog {
  id: number;
  action: string;
  performedBy: string;
  entityType: string;
  entityId: number;
  detail: string;
  createdAt: string;
}

// ===================== PAGINATION =====================
export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number; // current page (0-indexed)
}

// ===================== DASHBOARD =====================
export interface AdminDashboardStats {
  totalUsers: number;
  totalAdmins: number;
  totalDoctors: number;
  totalPatients: number;
  activeUsers: number;
  inactiveUsers: number;
  totalAppointments: number;
  todayAppointments: number;
  pendingAppointments: number;
  approvedAppointments: number;
  completedAppointments: number;
  cancelledAppointments: number;
  totalMedicalRecords: number;
  totalReviews: number;
}

export interface MonthlyAppointmentStat {
  month: number;
  monthName: string;
  count: number;
}

export interface TopDoctorStat {
  doctorId: number;
  doctorName: string;
  email: string;
  phone: string;
  appointmentCount: number;
}

export interface DoctorDashboardStats {
  totalAppointments: number;
  todayAppointments: number;
  pendingAppointments: number;
  completedAppointments: number;
  totalRecords: number;
}
