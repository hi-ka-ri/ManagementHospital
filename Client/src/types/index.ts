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
export type InvoiceType = 'CONSULTATION' | 'MEDICINE' | 'COMBINED';
export type PaymentGateway = 'VIETQR' | 'VNPAY' | 'MOMO' | 'CASH';
export type BatchStatus = 'ACTIVE' | 'EXPIRED' | 'DEPLETED' | 'DISPOSED';
export type StockTransactionType = 'IMPORT' | 'EXPORT_PRESCRIPTION' | 'RETURN_PRESCRIPTION' | 'DISPOSE' | 'ADJUST';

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
  minStock?: number;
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

export interface LabResult {
  id?: number;
  testName: string;
  resultValue: string;
  unit?: string;
  referenceRange?: string;
  abnormal: boolean;
  note?: string;
  attachmentUrl?: string;
  createdAt?: string;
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
  prescriptionCode?: string;
  medicines?: PrescribedMedicine[];
  labResults?: LabResult[];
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
  invoiceType?: InvoiceType;
  medicalRecordId?: number | null;
  appointmentStatus: AppointmentStatus;
  invoiceStatus: InvoiceStatus;
  bookingType: BookingType;
  paymentMethod: PaymentMethod;
  paymentGateway?: PaymentGateway | null;
  gatewayTxnRef?: string | null;
  consultationFee?: number;
  medicineFee?: number;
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
  medicineInvoiceCode?: string;
  medicineInvoiceAmount?: number;
  medicineInvoiceStatus?: InvoiceStatus;
  medicineInvoicePaidAt?: string;
  medicalRecord?: MedicalRecord | null;
}

export interface DoctorScheduleItem {
  id?: number;
  doctorId?: number;
  doctorName?: string;
  dayOfWeek: number;
  dayLabel?: string;
  startTime: string;
  endTime: string;
  active: boolean;
}

export interface DoctorLeaveItem {
  id: number;
  doctorId: number;
  doctorName: string;
  leaveDate: string;
  startTime?: string | null;
  endTime?: string | null;
  fullDay: boolean;
  reason?: string | null;
  createdAt: string;
}

export interface Supplier {
  id: number;
  name: string;
  phone?: string | null;
  email?: string | null;
  address?: string | null;
  active: boolean;
  createdAt?: string;
}

export interface MedicineBatch {
  id: number;
  medicineId: number;
  medicineName: string;
  medicineUnit: string;
  supplierId?: number | null;
  supplierName?: string | null;
  batchNumber: string;
  manufactureDate: string;
  expiryDate: string;
  quantityInitial: number;
  quantityRemaining: number;
  unitCost: number;
  status: BatchStatus;
  daysUntilExpiry: number;
  expiryAlertLevel: 'EXPIRED' | 'WARNING_30' | 'WARNING_60' | 'OK';
  createdAt: string;
}

export interface StockTransaction {
  id: number;
  medicineId: number;
  medicineName: string;
  medicineUnit: string;
  batchId?: number | null;
  batchNumber?: string | null;
  transactionType: StockTransactionType;
  quantity: number;
  referenceType?: string | null;
  referenceId?: number | null;
  note?: string | null;
  performedBy?: string | null;
  createdAt: string;
}

export interface InventoryAlerts {
  expiredCount: number;
  expiring30DaysCount: number;
  expiring60DaysCount: number;
  lowStockCount: number;
  expiredBatches: MedicineBatch[];
  expiringIn30Days: MedicineBatch[];
  expiringIn60Days: MedicineBatch[];
  lowStockMedicines: Array<{
    medicineId: number;
    medicineName: string;
    unit: string;
    currentStock: number;
    minStock: number;
  }>;
}

export interface GatewayCheckoutResponse {
  invoiceCode: string;
  gateway: PaymentGateway;
  amount: number;
  paymentUrl: string;
  signature: string;
  txnRef: string;
  sandboxIpnPayload: Record<string, string>;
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
  allergies?: string;
  chronicConditions?: string;
  visits: PatientPortalVisit[];
}

export interface DoctorExamContext {
  appointmentId: number;
  bookingCode?: string;
  patientId: number;
  patientCode: string;
  patientName: string;
  phone?: string;
  dateOfBirth?: string;
  gender?: string;
  allergies?: string;
  chronicConditions?: string;
  currentSymptoms?: string;
  currentRecord?: MedicalRecord | null;
  timeline: MedicalRecord[];
}

export interface PrescriptionVerification {
  valid: boolean;
  prescriptionCode: string;
  clinicName: string;
  doctorName: string;
  doctorDegree?: string;
  specialtyName?: string;
  patientCode: string;
  maskedPatientName: string;
  issuedAt: string;
  followUpDate?: string;
  medicines: Array<{
    medicineName: string;
    unit: string;
    quantity: number;
    instruction?: string;
  }>;
  privacyNotice: string;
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
  labResults?: LabResult[];
  allergies?: string;
  chronicConditions?: string;
  autoCreateMedicationReminders?: boolean;
  chronicMedicationSchedule?: boolean;
  medicationReminderTimes?: string;
  fileUrl?: string;
}

export interface NotificationItem {
  id: number;
  type: string;
  title: string;
  message: string;
  linkUrl?: string | null;
  read: boolean;
  createdAt: string;
}

export interface MedicationReminderItem {
  id: number;
  patientId: number;
  patientName: string;
  medicalRecordId?: number | null;
  medicineName: string;
  dosageInstruction: string;
  reminderTimes: string;
  chronic: boolean;
  startDate: string;
  endDate?: string | null;
  active: boolean;
  createdBy?: string | null;
  createdAt: string;
}

export interface EmailNotificationLogItem {
  id: number;
  recipientEmail: string;
  notificationType: string;
  subject: string;
  status: 'SENT' | 'FAILED' | 'SKIPPED';
  errorMessage?: string | null;
  sentAt: string;
}
