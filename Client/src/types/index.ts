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

export type RoleName = 'ADMIN' | 'DOCTOR' | 'PATIENT' | 'RECEPTIONIST' | 'PHARMACIST';

export interface AuthUser {
  id: number;
  username: string;
  email: string;
  fullName: string;
  role: RoleName;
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
  role: RoleName;
  active: boolean; // backend field is 'active', not 'enabled'
  mustChangePassword?: boolean;
}

export interface UserCreateRequest {
  fullName: string;
  username: string;
  email: string;
  phone: string;
  password: string;
  role: RoleName;
}

// ===================== APPOINTMENT =====================
export type AppointmentStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'COMPLETED'
  | 'PENDING_PAYMENT'
  | 'PENDING_COUNTER'
  | 'CONFIRMED'
  | 'IN_EXAMINATION'
  | 'EXPIRED_CANCELLED';

export type BookingType = 'ONLINE' | 'AT_COUNTER';
export type PaymentMethod = 'QR_TRANSFER' | 'CASH';
export type InvoiceStatus = 'UNPAID' | 'PAID' | 'CANCELLED';

export interface Appointment {
  id: number;
  bookingCode?: string;
  patientId?: number | null;
  patientName: string;
  patientPhone?: string;
  doctorId: number;
  doctorName: string;
  specialtyId?: number;
  specialtyName?: string;
  roomNumber?: string;
  appointmentTime: string; // ISO LocalDateTime: "2025-07-17T09:00:00"
  symptomDescription: string;
  status: AppointmentStatus;
  bookingType?: BookingType;
  paymentMethod?: PaymentMethod;
  paymentExpiresAt?: string;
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
  bloodPressure?: string;
  heartRate?: number;
  temperature?: number;
  spo2?: number;
  weightKg?: number;
  doctorReview?: string;
  doctorAdvice?: string;
  followUpDate?: string;
  medicines?: PrescribedMedicine[];
  symptomDescription?: string;
  fileUrl?: string;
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

// ===================== PUBLIC CLINIC PORTAL, BOOKING & PAYMENT =====================
export interface PublicDoctor {
  id: number;
  fullName: string;
  degree?: string;
  experienceYears: number;
  bio?: string;
  specialtyId?: number;
  specialtyCode?: string;
  specialtyName?: string;
  roomNumber?: string;
  consultationFee?: number;
  averageRating?: number | null;
  totalReviews: number;
}

export interface SpecialtyItem {
  id: number;
  code: string;
  name: string;
  roomNumber: string;
  description?: string;
  commonSymptoms?: string;
  consultationFee: number;
  doctors?: PublicDoctor[];
}

export interface ClinicInfo {
  clinicName: string;
  tagline: string;
  address: string;
  hotline: string;
  email: string;
  workingHours: string;
  workflowSteps: string[];
  specialties: SpecialtyItem[];
}

export interface AvailableSlot {
  time: string;
  dateTime: string;
  available: boolean;
}

export interface PublicAiTriageResponse {
  reply: string;
  emergency: boolean;
  recommendedSpecialty?: SpecialtyItem | null;
  suggestedSymptoms: string;
  disclaimer: string;
}

export interface ProvisionedAccount {
  newlyCreated: boolean;
  patientCode: string;
  username: string;
  temporaryPassword?: string | null;
  message: string;
}

export interface PublicBookingResponse {
  appointmentId: number;
  bookingCode: string;
  invoiceCode: string;
  appointmentStatus: AppointmentStatus;
  invoiceStatus: InvoiceStatus;
  bookingType: BookingType;
  paymentMethod: PaymentMethod;
  amount: number;
  specialtyId?: number;
  specialtyName?: string;
  roomNumber?: string;
  doctorId?: number;
  doctorName?: string;
  appointmentTime: string;
  paymentExpiresAt?: string | null;
  qrPayload?: string | null;
  transferContent?: string | null;
  guestFullName?: string;
  guestPhone?: string;
  guestCccd?: string;
  guestDateOfBirth?: string;
  guestGender?: string;
  guestEmail?: string;
  symptomDescription?: string;
  paidAt?: string | null;
  confirmedByName?: string | null;
  provisionedAccount?: ProvisionedAccount | null;
  notice?: string;
}

export interface PublicBookingRequest {
  specialtyId: number;
  doctorId: number;
  appointmentTime: string;
  bookingType: BookingType;
  paymentMethod: PaymentMethod;
  fullName: string;
  phone: string;
  cccd: string;
  dateOfBirth: string;
  gender: string;
  email?: string;
  symptoms: string;
}

export interface PatientPortalVisit {
  appointmentId: number;
  bookingCode?: string;
  appointmentTime: string;
  appointmentStatus: AppointmentStatus;
  specialtyName?: string;
  roomNumber?: string;
  doctorName?: string;
  symptomDescription?: string;
  invoiceCode?: string;
  invoiceAmount?: number;
  invoiceStatus?: InvoiceStatus;
  paymentMethod?: PaymentMethod;
  paidAt?: string;
  medicalRecord?: MedicalRecord | null;
}

export interface PatientPortalOverview {
  patientCode: string;
  fullName: string;
  username: string;
  phone?: string;
  cccd?: string;
  dateOfBirth?: string;
  gender?: string;
  email?: string;
  visits: PatientPortalVisit[];
}

export interface DoctorExamRequest {
  diagnosis: string;
  bloodPressure?: string;
  heartRate?: number;
  temperature?: number;
  spo2?: number;
  weightKg?: number;
  doctorReview: string;
  doctorAdvice?: string;
  followUpDate?: string;
  medicines?: PrescribedMedicineRequest[];
  fileUrl?: string;
}
