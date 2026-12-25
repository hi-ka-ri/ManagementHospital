import axios from 'axios';

// Không set baseURL → dùng Vite proxy (vite.config.ts) để tránh CORS
// Proxy sẽ tự forward /api/* → http://localhost:8080
const api = axios.create({
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
});

let isRefreshing = false;
let refreshQueue: Array<{
  resolve: (token: string | null) => void;
  reject: (error: unknown) => void;
}> = [];

const clearAuthState = () => {
  localStorage.removeItem('hms_user');
  localStorage.removeItem('hms_token');
  localStorage.removeItem('hms_refresh_token');
  window.dispatchEvent(new Event('auth:logout'));
  if (!window.location.pathname.startsWith('/login')) {
    window.location.href = '/login';
  }
};

const emitAuthState = (accessToken: string, refreshToken?: string) => {
  if (refreshToken) {
    localStorage.setItem('hms_refresh_token', refreshToken);
  }
  const existingUserRaw = localStorage.getItem('hms_user');
  if (existingUserRaw) {
    try {
      const existingUser = JSON.parse(existingUserRaw);
      existingUser.token = accessToken;
      localStorage.setItem('hms_user', JSON.stringify(existingUser));
    } catch {
      // ignore invalid user payload
    }
  }
  localStorage.setItem('hms_token', accessToken);
  window.dispatchEvent(new CustomEvent('auth:token-updated', {
    detail: {
      accessToken,
      refreshToken: refreshToken || localStorage.getItem('hms_refresh_token'),
    },
  }));
};

const processRefreshQueue = (error: unknown, token: string | null = null) => {
  refreshQueue.forEach(({ resolve, reject }) => {
    if (error) reject(error);
    else resolve(token);
  });
  refreshQueue = [];
};

// Attach JWT token to every request except refresh/login endpoints
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('hms_token');
  const skipAuthUrls = ['/auth/login', '/auth/register', '/auth/forgot-password', '/auth/reset-password', '/auth/refresh'];
  const shouldSkipAuth = skipAuthUrls.some((segment) => config.url?.includes(segment));

  if (shouldSkipAuth) {
    delete config.headers.Authorization;
    return config;
  }

  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Handle 401 and automatically refresh the access token when possible
api.interceptors.response.use(
  (res) => res,
  async (err) => {
    const originalRequest = err.config;
    const shouldRefresh = err.response?.status === 401 && !originalRequest?._retry;
    const isRefreshRequest =
      originalRequest?.url?.includes('/auth/refresh') ||
      originalRequest?.headers?.['X-Skip-Auth-Refresh'] === 'true';

    if (!shouldRefresh || isRefreshRequest) {
      return Promise.reject(err);
    }

    const refreshToken = localStorage.getItem('hms_refresh_token');

    // Queue concurrent requests while refresh is in-flight
    if (isRefreshing) {
      return new Promise((resolve, reject) => {
        refreshQueue.push({
          resolve: (token) => {
            if (!token) {
              reject(err);
              return;
            }
            originalRequest._retry = true;
            originalRequest.headers.Authorization = `Bearer ${token}`;
            resolve(api(originalRequest));
          },
          reject,
        });
      });
    }

    isRefreshing = true;
    try {
      const refreshResponse = await api.post(
        '/api/v1/auth/refresh',
        refreshToken ? { refreshToken } : {},
        { headers: { 'X-Skip-Auth-Refresh': 'true' } }
      );

      const responseData = refreshResponse?.data?.data ?? refreshResponse?.data ?? {};
      const nextAccessToken = responseData.accessToken ?? responseData.token;
      const nextRefreshToken = responseData.refreshToken ?? refreshToken;

      if (!nextAccessToken) {
        throw new Error('No access token returned by refresh endpoint');
      }

      emitAuthState(nextAccessToken, nextRefreshToken);
      processRefreshQueue(null, nextAccessToken);
      originalRequest._retry = true;
      originalRequest.headers.Authorization = `Bearer ${nextAccessToken}`;
      return api(originalRequest);
    } catch (refreshError) {
      processRefreshQueue(refreshError);
      clearAuthState();
      return Promise.reject(refreshError);
    } finally {
      isRefreshing = false;
    }
  }
);

// ========== AUTH ==========
export const authApi = {
  login: (data: { username: string; password: string }) =>
    api.post('/api/v1/auth/login', data),
  register: (data: object) => api.post('/api/v1/auth/register', data),
  forgotPassword: (email: string) =>
    api.post('/api/v1/auth/forgot-password', { email }),
  resetPassword: (data: { token: string; newPassword: string }) =>
    api.post('/api/v1/auth/reset-password', {
      resetToken: data.token,
      newPassword: data.newPassword,
    }),
  changePassword: (data: { currentPassword: string; newPassword: string }) =>
    api.post('/api/v1/auth/change-password', {
      oldPassword: data.currentPassword,
      newPassword: data.newPassword,
    }),
  logout: (refreshToken?: string) =>
    api.post('/api/v1/auth/logout', refreshToken ? { refreshToken } : {}),
};

// ========== ADMIN — Users ==========
export const adminUserApi = {
  getAll: (params?: Record<string, unknown>) => {
    // backend uses 'keyword' not 'search'
    if (params && 'search' in params) {
      const { search, ...rest } = params;
      return api.get('/api/v1/admin/users', { params: { keyword: search, ...rest } });
    }
    return api.get('/api/v1/admin/users', { params });
  },
  getById: (id: number) => api.get(`/api/v1/admin/users/${id}`),
  create: (data: object) => api.post('/api/v1/admin/users', data),
  update: (id: number, data: object) => api.put(`/api/v1/admin/users/${id}`, data),
  deactivate: (id: number) => api.delete(`/api/v1/admin/users/${id}`),
  activate: (id: number) => api.put(`/api/v1/admin/users/${id}/activate`),
  resetPassword: (id: number) => api.put(`/api/v1/admin/users/${id}/reset-password`),
  getByRole: (role: string, params?: object) =>
    api.get(`/api/v1/admin/users/role/${role}`, { params }),
  getInactive: (params?: object) =>
    api.get('/api/v1/admin/users/inactive', { params }),
};

// ========== ADMIN — Appointments ==========
export const adminAppointmentApi = {
  getAll: (params?: object) => api.get('/api/v1/admin/appointments', { params }),
  getToday: (params?: object) => api.get('/api/v1/admin/appointments/today', { params }),
  filter: (params?: object) => api.get('/api/v1/admin/appointments/filter', { params }),
  updateStatus: (id: number, status: string) =>
    api.put(`/api/v1/admin/appointments/${id}/status`, { status }),
  delete: (id: number) => api.delete(`/api/v1/admin/appointments/${id}`),
};

// ========== ADMIN — Records ==========
export const adminRecordApi = {
  getAll: (params?: object) => api.get('/api/v1/admin/records', { params }),
  getById: (id: number) => api.get(`/api/v1/admin/records/${id}`),
  getByPatient: (patientId: number, params?: object) =>
    api.get(`/api/v1/admin/records/patient/${patientId}`, { params }),
  getByDoctor: (doctorId: number, params?: object) =>
    api.get(`/api/v1/admin/records/doctor/${doctorId}`, { params }),
  delete: (id: number) => api.delete(`/api/v1/admin/records/${id}`),
  downloadPrescriptionPdf: (id: number) =>
    api.get(`/api/v1/admin/records/${id}/prescription-pdf`, { responseType: 'blob' }),
};

// ========== ADMIN — Dashboard ==========
export const adminDashboardApi = {
  getStats: () => api.get('/api/v1/admin/dashboard/stats'),
  getAppointmentsByStatus: () => api.get('/api/v1/admin/dashboard/appointments-by-status'),
  getAppointmentsByMonth: (year?: number) =>
    api.get('/api/v1/admin/dashboard/appointments-by-month', { params: year ? { year } : {} }),
  getTopDoctors: (limit = 5) =>
    api.get('/api/v1/admin/dashboard/top-doctors', { params: { limit } }),
  getUsersByRole: () => api.get('/api/v1/admin/dashboard/users-by-role'),
};

// ========== ADMIN — Audit Log ==========
export const adminAuditApi = {
  getAll: (params?: object) => api.get('/api/v1/admin/audit-logs', { params }),
  getByUser: (username: string, params?: object) =>
    api.get('/api/v1/admin/audit-logs/by-user', { params: { username, ...params } }),
  getByEntity: (entityType: string, params?: object) =>
    api.get('/api/v1/admin/audit-logs/by-entity', { params: { entityType, ...params } }),
  getByAction: (action: string, params?: object) =>
    api.get('/api/v1/admin/audit-logs/by-action', { params: { action, ...params } }),
};

// ========== ADMIN — Reviews ==========
export const adminReviewApi = {
  getAll: (params?: object) => api.get('/api/v1/admin/reviews', { params }),
  delete: (id: number) => api.delete(`/api/v1/admin/reviews/${id}`),
};

// ========== ADMIN — Medicines ==========
export const adminMedicineApi = {
  getAll: (params?: object) => api.get('/api/v1/admin/medicines', { params }),
  getById: (id: number) => api.get(`/api/v1/admin/medicines/${id}`),
  create: (data: object) => api.post('/api/v1/admin/medicines', data),
  update: (id: number, data: object) => api.put(`/api/v1/admin/medicines/${id}`, data),
  delete: (id: number) => api.delete(`/api/v1/admin/medicines/${id}`),
};

// ========== LEGACY alias (backward compat for existing pages) ==========
export const adminApi = {
  getUsers: (params?: Record<string, unknown>) => adminUserApi.getAll(params),
  getUserById: (id: number) => adminUserApi.getById(id),
  createUser: (data: object) => adminUserApi.create(data),
  updateUser: (id: number, data: object) => adminUserApi.update(id, data),
  deleteUser: (id: number) => adminUserApi.deactivate(id),
  getAppointments: (params?: object) => adminAppointmentApi.getAll(params),
  updateAppointmentStatus: (id: number, status: string) =>
    adminAppointmentApi.updateStatus(id, status),
  getRecords: (params?: object) => adminRecordApi.getAll(params),
  getRecordById: (id: number) => adminRecordApi.getById(id),
};

// ========== DOCTOR ==========
export const doctorApi = {
  getDashboard: () => api.get('/api/v1/doctor/dashboard'),
  getAppointments: (params?: object) => api.get('/api/v1/doctor/appointments', { params }),
  getAppointmentsToday: (params?: object) =>
    api.get('/api/v1/doctor/appointments/today', { params }),
  filterAppointments: (params?: object) =>
    api.get('/api/v1/doctor/appointments/filter', { params }),
  updateAppointmentStatus: (id: number, status: string) =>
    api.put(`/api/v1/doctor/appointments/${id}/status`, { status }),
  uploadRecord: (formData: FormData) =>
    api.post('/api/v1/doctor/records/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }),
  getRecords: (params?: object) => api.get('/api/v1/doctor/records', { params }),
  getRecordById: (id: number) => api.get(`/api/v1/doctor/records/${id}`),
  updateRecord: (id: number, data: object) => api.put(`/api/v1/doctor/records/${id}`, data),
  getRecordsByPatient: (patientId: number) =>
    api.get(`/api/v1/doctor/records/patient/${patientId}`),
  getProfile: () => api.get('/api/v1/doctor/profile'),
  updateProfile: (data: { fullName: string; phone: string }) =>
    api.put('/api/v1/doctor/profile', data),
  getPatients: () => api.get('/api/v1/doctor/patients'),
  getReviews: (params?: object) => api.get('/api/v1/doctor/reviews', { params }),
  getMedicines: () => api.get('/api/v1/doctor/medicines'),
};

// ========== PATIENT ==========
export const patientApi = {
  getAppointments: (params?: object) => api.get('/api/v1/patient/appointments', { params }),
  getAppointmentById: (id: number) => api.get(`/api/v1/patient/appointments/${id}`),
  getUpcomingAppointments: (params?: object) =>
    api.get('/api/v1/patient/appointments/upcoming', { params }),
  createAppointment: (data: object) => api.post('/api/v1/patient/appointments', data),
  cancelAppointment: (id: number) =>
    api.put(`/api/v1/patient/appointments/${id}/cancel`),
  getRecords: (params?: object) => api.get('/api/v1/patient/records', { params }),
  getRecordById: (id: number) => api.get(`/api/v1/patient/records/${id}`),
  getDoctors: (params?: object) => api.get('/api/v1/patient/doctors', { params }),
  searchDoctors: (name: string, params?: object) =>
    api.get('/api/v1/patient/doctors/search', { params: { name, ...params } }),
  getProfile: () => api.get('/api/v1/patient/profile'),
  updateProfile: (data: { fullName: string; phone: string }) =>
    api.put('/api/v1/patient/profile', data),
  submitReview: (data: object) => api.post('/api/v1/patient/reviews', data),
  getMyReviews: (params?: object) => api.get('/api/v1/patient/reviews', { params }),
};

// ========== PUBLIC — Reviews ==========
export const reviewApi = {
  getDoctorReviews: (doctorId: number, params?: object) =>
    api.get(`/api/v1/reviews/doctors/${doctorId}`, { params }),
  getDoctorProfile: (doctorId: number) =>
    api.get(`/api/v1/reviews/doctors/${doctorId}/profile`),
};

// ========== AI ASSISTANT ==========
export const aiApi = {
  chat: (message: string) => api.post('/api/v1/ai/chat', { message }),
};

// ========== PUBLIC CLINIC PORTAL, AI TRIAGE, BOOKING & PAYMENT ==========
export const publicApi = {
  getClinicInfo: () => api.get('/api/v1/public/clinic-info'),
  getSpecialties: () => api.get('/api/v1/public/specialties'),
  getDoctors: (specialtyId?: number) =>
    api.get('/api/v1/public/doctors', { params: specialtyId ? { specialtyId } : undefined }),
  getAvailableSlots: (doctorId: number, date: string) =>
    api.get(`/api/v1/public/doctors/${doctorId}/available-slots`, { params: { date } }),
  aiTriage: (symptoms: string) => api.post('/api/v1/public/ai/triage', { symptoms }),
  createBooking: (data: object) => api.post('/api/v1/public/bookings', data),
  getBooking: (code: string) => api.get(`/api/v1/public/bookings/${encodeURIComponent(code)}`),
  confirmDemoQrPayment: (invoiceCode: string) =>
    api.post(`/api/v1/public/payments/qr/${encodeURIComponent(invoiceCode)}/confirm-demo`),
  createVnPayCheckout: (invoiceCode: string) =>
    api.post(`/api/v1/public/payments/vnpay/create/${encodeURIComponent(invoiceCode)}`),
  confirmVnPayIpn: (payload: Record<string, string>) =>
    api.post('/api/v1/public/payments/vnpay/ipn', payload),
  createMoMoCheckout: (invoiceCode: string) =>
    api.post(`/api/v1/public/payments/momo/create/${encodeURIComponent(invoiceCode)}`),
  confirmMoMoIpn: (payload: Record<string, string>) =>
    api.post('/api/v1/public/payments/momo/ipn', payload),
  downloadInvoicePdf: (invoiceCode: string) =>
    api.get(`/api/v1/public/invoices/${encodeURIComponent(invoiceCode)}/pdf`, { responseType: 'blob' }),
  downloadCombinedInvoicePdf: (appointmentId: number) =>
    api.get(`/api/v1/public/appointments/${appointmentId}/combined-invoice-pdf`, { responseType: 'blob' }),
  verifyPrescription: (code: string) =>
    api.get(`/api/v1/public/prescriptions/verify/${encodeURIComponent(code)}`),
};

// ========== STAFF COUNTER (RECEPTIONIST / ADMIN) ==========
export const staffCounterApi = {
  searchBookings: (params?: { query?: string; status?: string }) =>
    api.get('/api/v1/staff/counter/bookings', { params }),
  confirmCashPayment: (code: string) =>
    api.post(`/api/v1/staff/counter/bookings/${encodeURIComponent(code)}/confirm-cash`),
  downloadInvoicePdf: (invoiceCode: string) =>
    api.get(`/api/v1/staff/counter/invoices/${encodeURIComponent(invoiceCode)}/pdf`, { responseType: 'blob' }),
  downloadCombinedInvoicePdf: (appointmentId: number) =>
    api.get(`/api/v1/staff/counter/appointments/${appointmentId}/combined-invoice-pdf`, { responseType: 'blob' }),
};

// ========== DOCTOR SCHEDULES & LEAVES (F05) ==========
export const doctorScheduleApi = {
  getMySchedules: () => api.get('/api/v1/doctor/schedule'),
  saveMySchedules: (shifts: object[]) => api.put('/api/v1/doctor/schedule', shifts),
  getMyLeaves: () => api.get('/api/v1/doctor/leaves'),
  addMyLeave: (data: object) => api.post('/api/v1/doctor/leaves', data),
  deleteMyLeave: (leaveId: number) => api.delete(`/api/v1/doctor/leaves/${leaveId}`),
  getDoctorSchedules: (doctorId: number) => api.get(`/api/v1/admin/doctors/${doctorId}/schedule`),
  saveDoctorSchedules: (doctorId: number, shifts: object[]) =>
    api.put(`/api/v1/admin/doctors/${doctorId}/schedule`, shifts),
  getDoctorLeaves: (doctorId: number) => api.get(`/api/v1/admin/doctors/${doctorId}/leaves`),
  addDoctorLeave: (doctorId: number, data: object) =>
    api.post(`/api/v1/admin/doctors/${doctorId}/leaves`, data),
  deleteDoctorLeave: (doctorId: number, leaveId: number) =>
    api.delete(`/api/v1/admin/doctors/${doctorId}/leaves/${leaveId}`),
};

// ========== INVENTORY — SUPPLIERS, BATCHES (FEFO) & ALERTS (F08) ==========
export const inventoryApi = {
  getSuppliers: () => api.get('/api/v1/staff/inventory/suppliers'),
  createSupplier: (data: object) => api.post('/api/v1/staff/inventory/suppliers', data),
  updateSupplier: (id: number, data: object) => api.put(`/api/v1/staff/inventory/suppliers/${id}`, data),
  getBatches: (medicineId?: number) =>
    api.get('/api/v1/staff/inventory/batches', { params: medicineId ? { medicineId } : undefined }),
  importBatch: (data: object) => api.post('/api/v1/staff/inventory/batches/import', data),
  disposeBatch: (batchId: number, reason: string) =>
    api.post(`/api/v1/staff/inventory/batches/${batchId}/dispose`, { reason }),
  getAlerts: () => api.get('/api/v1/staff/inventory/alerts'),
  getTransactions: (medicineId?: number) =>
    api.get('/api/v1/staff/inventory/transactions', { params: medicineId ? { medicineId } : undefined }),
};

// ========== PATIENT PORTAL (AUTHENTICATED PATIENT) ==========
export const patientPortalApi = {
  getOverview: () => api.get('/api/v1/patient/portal/overview'),
  explainPrescription: (recordId: number) =>
    api.post(`/api/v1/patient/portal/records/${recordId}/explain-prescription`),
  downloadInvoicePdf: (invoiceCode: string) =>
    api.get(`/api/v1/patient/portal/invoices/${encodeURIComponent(invoiceCode)}/pdf`, { responseType: 'blob' }),
  downloadCombinedInvoicePdf: (appointmentId: number) =>
    api.get(`/api/v1/patient/portal/appointments/${appointmentId}/combined-invoice-pdf`, { responseType: 'blob' }),
  downloadPrescriptionPdf: (recordId: number) =>
    api.get(`/api/v1/patient/portal/records/${recordId}/prescription-pdf`, { responseType: 'blob' }),
};

// ========== DOCTOR EXAM & CLINICAL REVIEW ==========
export const doctorExamApi = {
  getExamAppointments: () => api.get('/api/v1/doctor/exams/appointments'),
  getExamContext: (appointmentId: number) =>
    api.get(`/api/v1/doctor/exams/appointments/${appointmentId}/context`),
  completeExamination: (appointmentId: number, data: object) =>
    api.post(`/api/v1/doctor/exams/appointments/${appointmentId}/complete`, data),
  uploadLabAttachment: (file: File) => {
    const fd = new FormData();
    fd.append('file', file);
    return api.post('/api/v1/doctor/exams/upload-attachment', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
  downloadPrescriptionPdf: (recordId: number) =>
    api.get(`/api/v1/doctor/exams/records/${recordId}/prescription-pdf`, { responseType: 'blob' }),
};

// ========== REAL-TIME SSE NOTIFICATIONS & EMAIL LOGS (F11 / F12) ==========
export const notificationApi = {
  getMyNotifications: () => api.get('/api/v1/notifications'),
  getUnreadCount: () => api.get('/api/v1/notifications/unread-count'),
  markAsRead: (id: number) => api.put(`/api/v1/notifications/${id}/read`),
  markAllAsRead: () => api.put('/api/v1/notifications/read-all'),
  getMyEmailLogs: () => api.get('/api/v1/notifications/email-logs'),
  getAllEmailLogs: () => api.get('/api/v1/admin/notifications/email-logs'),
  runAdminJobsNow: () => api.post('/api/v1/admin/notifications/run-jobs'),
};

// ========== CHRONIC MEDICATION EMAIL REMINDERS (F11) ==========
export const medicationReminderApi = {
  getMyReminders: () => api.get('/api/v1/patient/reminders'),
  createMyReminder: (data: object) => api.post('/api/v1/patient/reminders', data),
  updateMyReminder: (id: number, data: object) => api.put(`/api/v1/patient/reminders/${id}`, data),
  toggleMyReminder: (id: number, active: boolean) =>
    api.patch(`/api/v1/patient/reminders/${id}/toggle`, { active }),
  deleteMyReminder: (id: number) => api.delete(`/api/v1/patient/reminders/${id}`),
  sendTestEmailNow: (id: number) => api.post(`/api/v1/patient/reminders/${id}/test-email`),
  getPatientReminders: (patientId: number) => api.get(`/api/v1/doctor/patients/${patientId}/reminders`),
  createForPatient: (patientId: number, data: object) =>
    api.post(`/api/v1/doctor/patients/${patientId}/reminders`, data),
};

export default api;
