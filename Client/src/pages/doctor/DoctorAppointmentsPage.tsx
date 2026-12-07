import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { Loader2, CalendarDays } from 'lucide-react';
import Badge from '../../components/common/Badge';
import Modal from '../../components/common/Modal';
import Pagination from '../../components/common/Pagination';
import { doctorApi } from '../../services/api';
import type { Appointment, AppointmentStatus } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';

const TABS = [
  { label: 'Tất cả', value: '' },
  { label: 'Hôm nay', value: 'TODAY' },
  { label: 'Chờ duyệt', value: 'PENDING' },
  { label: 'Đã duyệt', value: 'APPROVED' },
  { label: 'Hoàn thành', value: 'COMPLETED' },
  { label: 'Đã hủy', value: 'CANCELLED' },
];

const getActions = (s: AppointmentStatus) => {
  if (s === 'PENDING') return [
    { label: 'Duyệt', action: 'APPROVED', cls: 'bg-green-500 hover:bg-green-600 text-white' },
    { label: 'Từ chối', action: 'REJECTED', cls: 'bg-red-500 hover:bg-red-600 text-white' },
  ];
  if (s === 'APPROVED') return [
    { label: 'Hoàn thành', action: 'COMPLETED', cls: 'bg-teal-500 hover:bg-teal-600 text-white' },
    { label: 'Hủy', action: 'CANCELLED', cls: 'bg-red-500 hover:bg-red-600 text-white' },
  ];
  return [];
};

const fmtTime = (s: string) => {
  try { return new Date(s).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' }); } catch { return s; }
};

const thCls = 'text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide bg-gray-50';
const tdCls = 'px-4 py-3 border-t border-gray-50 text-sm';

const DoctorAppointmentsPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [appointments, setAppointments] = useState<Appointment[]>([]);
  const [activeTab, setActiveTab] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(false);
  const [confirmModal, setConfirmModal] = useState<{ apt: Appointment; action: AppointmentStatus } | null>(null);
  const [processing, setProcessing] = useState(false);

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      let res;
      if (activeTab === 'TODAY') {
        // Dùng endpoint /doctor/appointments/today
        res = await doctorApi.getAppointmentsToday({ page, size: 10 });
      } else {
        res = await doctorApi.getAppointments({ page, size: 10, status: activeTab || undefined });
      }
      const payload = res.data?.data ?? res.data;
      const pageData = Array.isArray(payload) ? { content: payload, totalPages: 1 } : payload;
      setAppointments(pageData?.content ?? []);
      setTotalPages(pageData?.totalPages ?? 1);
    } catch {
      setAppointments([]);
    } finally {
      setLoading(false);
    }
  }, [page, activeTab]);

  useEffect(() => { fetchData(); }, [fetchData]);

  const handleAction = async () => {
    if (!confirmModal) return;
    setProcessing(true);
    try {
      await doctorApi.updateAppointmentStatus(confirmModal.apt.id, confirmModal.action);
      setAppointments(p => p.map(a => a.id === confirmModal.apt.id ? { ...a, status: confirmModal.action } : a));
      addToast('Cập nhật thành công!', 'success');
      setConfirmModal(null);
    } catch {
      addToast('Cập nhật thất bại', 'error');
    } finally {
      setProcessing(false);
    }
  };

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Lịch hẹn của tôi</h1>
        <p className="text-sm text-gray-500 mt-1">Quản lý các lịch hẹn được phân công</p>
      </div>

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        {/* Tab bar */}
        <div className="flex gap-1 p-3 bg-gray-50 border-b border-gray-100 overflow-x-auto">
          {TABS.map(t => (
            <button
              key={t.value}
              id={`tab-${t.value || 'all'}`}
              onClick={() => { setActiveTab(t.value); setPage(0); }}
              className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-sm font-medium whitespace-nowrap transition-colors ${
                activeTab === t.value
                  ? 'bg-white text-blue-700 shadow-sm font-semibold'
                  : 'text-gray-500 hover:text-blue-600'
              }`}
            >
              {t.value === 'TODAY' && <CalendarDays size={14} />}
              {t.label}
            </button>
          ))}
        </div>

        <div className="overflow-x-auto">
          {loading ? (
            <div className="flex justify-center py-12 text-blue-600">
              <Loader2 size={28} className="animate-spin" />
            </div>
          ) : (
            <table className="w-full text-sm" id="doctor-appointments-table">
              <thead>
                <tr>
                  <th className={thCls}>Bệnh nhân</th>
                  <th className={thCls}>Ngày giờ khám</th>
                  <th className={thCls}>Triệu chứng</th>
                  <th className={thCls}>Trạng thái</th>
                  <th className={thCls}>Hành động</th>
                </tr>
              </thead>
              <tbody>
                {appointments.map(apt => (
                  <tr key={apt.id} className="hover:bg-gray-50/60 transition-colors">
                    <td className={tdCls + ' font-medium text-gray-900'}>{apt.patientName}</td>
                    <td className={tdCls + ' text-gray-600 whitespace-nowrap'}>{fmtTime(apt.appointmentTime)}</td>
                    <td className={tdCls + ' text-gray-600 max-w-[200px] truncate'} title={apt.symptomDescription}>{apt.symptomDescription || '—'}</td>
                    <td className={tdCls}><Badge status={apt.status} /></td>
                    <td className={tdCls}>
                      <div className="flex gap-1.5 flex-wrap">
                        {getActions(apt.status).map(ac => (
                          <button
                            key={ac.action}
                            id={`doctor-apt-${ac.action.toLowerCase()}-${apt.id}`}
                            className={`px-2.5 py-1 text-xs font-semibold rounded-lg transition-colors ${ac.cls}`}
                            onClick={() => setConfirmModal({ apt, action: ac.action as AppointmentStatus })}
                          >
                            {ac.label}
                          </button>
                        ))}
                        {(apt.status === 'APPROVED' || apt.status === 'COMPLETED') && (
                          <Link
                            id={`create-record-${apt.id}`}
                            to={`/doctor/records/upload?appointmentId=${apt.id}&patientName=${encodeURIComponent(apt.patientName)}`}
                            className="px-2.5 py-1 border border-blue-200 text-blue-600 text-xs font-semibold rounded-lg hover:bg-blue-50 transition-colors no-underline"
                          >
                            + Hồ sơ
                          </Link>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
                {appointments.length === 0 && (
                  <tr>
                    <td colSpan={5} className="text-center py-10 text-gray-400">
                      {activeTab === 'TODAY' ? 'Không có lịch hẹn hôm nay' : 'Không có lịch hẹn'}
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          )}
        </div>
        <Pagination currentPage={page} totalPages={Math.max(totalPages, 1)} onPageChange={setPage} />
      </div>

      <Modal isOpen={!!confirmModal} onClose={() => setConfirmModal(null)} title="Xác nhận thao tác" size="sm">
        {confirmModal && (
          <>
            <p className="text-gray-700">
              Xác nhận <strong>{
                confirmModal.action === 'APPROVED' ? 'duyệt'
                  : confirmModal.action === 'REJECTED' ? 'từ chối'
                  : confirmModal.action === 'CANCELLED' ? 'hủy'
                  : 'hoàn thành'
              }</strong> lịch hẹn của <strong>{confirmModal.apt.patientName}</strong>?
            </p>
            <div className="flex justify-end gap-3 pt-4 mt-4 border-t border-gray-100">
              <button onClick={() => setConfirmModal(null)} className="px-4 py-2 border border-gray-200 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50">Hủy</button>
              <button
                onClick={handleAction}
                disabled={processing}
                className={`flex items-center gap-1.5 px-4 py-2 text-white text-sm font-semibold rounded-lg disabled:opacity-60 ${
                  ['APPROVED', 'COMPLETED'].includes(confirmModal.action) ? 'bg-blue-600 hover:bg-blue-700' : 'bg-red-500 hover:bg-red-600'
                }`}
              >
                {processing ? <><Loader2 size={15} className="animate-spin" />Đang xử lý...</> : 'Xác nhận'}
              </button>
            </div>
          </>
        )}
      </Modal>
    </div>
  );
};

export default DoctorAppointmentsPage;
