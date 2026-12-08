import React, { useState, useEffect, useCallback } from 'react';
import { Search, Loader2 } from 'lucide-react';
import Badge from '../../components/common/Badge';
import Modal from '../../components/common/Modal';
import Pagination from '../../components/common/Pagination';
import { adminApi } from '../../services/api';
import type { Appointment, AppointmentStatus } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';

const STATUSES: AppointmentStatus[] = ['PENDING','APPROVED','REJECTED','CANCELLED','COMPLETED'];
const getActions = (s: AppointmentStatus) => {
  if (s==='PENDING') return [{ label:'Duyệt', action:'APPROVED', cls:'bg-green-500 hover:bg-green-600 text-white' },{ label:'Từ chối', action:'REJECTED', cls:'bg-red-500 hover:bg-red-600 text-white' }];
  if (s==='APPROVED') return [{ label:'Hoàn thành', action:'COMPLETED', cls:'bg-teal-500 hover:bg-teal-600 text-white' },{ label:'Hủy', action:'CANCELLED', cls:'bg-red-500 hover:bg-red-600 text-white' }];
  return [];
};

const inp = 'px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 transition-all bg-white';
const thCls = 'text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide bg-gray-50';
const tdCls = 'px-4 py-3 border-t border-gray-50 text-sm';

const AppointmentsAdminPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [appointments, setAppointments] = useState<Appointment[]>([]);
  const [loading, setLoading] = useState(false);
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [dateFrom, setDateFrom] = useState('');
  const [dateTo, setDateTo] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [confirmModal, setConfirmModal] = useState<{ apt: Appointment; action: AppointmentStatus } | null>(null);
  const [processing, setProcessing] = useState(false);

  const fetchData = useCallback(async () => {
    setLoading(true);
    try {
      const res = await adminApi.getAppointments({ page, size:10, status: statusFilter || undefined, search: search || undefined });
      const payload = res.data?.data ?? res.data;
      const pageData = Array.isArray(payload) ? { content: payload, totalPages: 1 } : payload;
      if (pageData?.content) {
        setAppointments(pageData.content);
        setTotalPages(pageData.totalPages || 1);
      }
    } catch { /* ignore */ } finally { setLoading(false); }
  }, [page, statusFilter, search]);

  useEffect(() => { fetchData(); }, [fetchData]);

  const handleAction = async () => {
    if (!confirmModal) return;
    setProcessing(true);
    try {
      await adminApi.updateAppointmentStatus(confirmModal.apt.id, confirmModal.action);
      setAppointments(p => p.map(a => a.id===confirmModal.apt.id ? {...a, status: confirmModal.action} : a));
      addToast('Cập nhật thành công!', 'success');
      setConfirmModal(null);
    } catch { addToast('Cập nhật thất bại','error'); } finally { setProcessing(false); }
  };

  const filtered = appointments.filter(a =>
    (!search || a.patientName.toLowerCase().includes(search.toLowerCase()) || a.doctorName.toLowerCase().includes(search.toLowerCase()))
    && (!statusFilter || a.status===statusFilter)
    && (!dateFrom || (a.appointmentTime && a.appointmentTime >= dateFrom))
    && (!dateTo || (a.appointmentTime && a.appointmentTime <= dateTo + 'T23:59:59'))
  );

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Quản lý lịch hẹn</h1>
        <p className="text-sm text-gray-500 mt-1">Duyệt, từ chối và quản lý toàn bộ lịch hẹn</p>
      </div>

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        <div className="p-4 flex flex-wrap gap-3 border-b border-gray-100">
          <div className="relative flex items-center flex-1 min-w-[200px]">
            <input id="apt-search" className={`${inp} w-full pr-10`} placeholder="Tìm bệnh nhân, bác sĩ..." value={search} onChange={e => { setSearch(e.target.value); setPage(0); }} />
            <Search size={16} className="absolute right-3 text-gray-400 pointer-events-none" />
          </div>
          <select id="apt-status-filter" className={inp} value={statusFilter} onChange={e => { setStatusFilter(e.target.value); setPage(0); }}>
            <option value="">Tất cả trạng thái</option>
            {STATUSES.map(s => <option key={s} value={s}>{s}</option>)}
          </select>
          <input id="date-from" type="date" className={inp} value={dateFrom} onChange={e => setDateFrom(e.target.value)} />
          <input id="date-to" type="date" className={inp} value={dateTo} onChange={e => setDateTo(e.target.value)} />
        </div>

        <div className="overflow-x-auto">
          {loading ? <div className="flex justify-center py-12 text-blue-600"><Loader2 size={28} className="spin" /></div> : (
            <table className="w-full text-sm" id="appointments-table">
              <thead><tr><th className={thCls}>#</th><th className={thCls}>Bệnh nhân</th><th className={thCls}>Bác sĩ</th><th className={thCls}>Ngày giờ khám</th><th className={thCls}>Lý do</th><th className={thCls}>Trạng thái</th><th className={thCls}>Hành động</th></tr></thead>
              <tbody>
                {filtered.map(apt => (
                  <tr key={apt.id} className="hover:bg-gray-50/60 transition-colors">
                    <td className={tdCls + ' text-gray-500'}>{apt.id}</td>
                    <td className={tdCls + ' font-medium text-gray-900'}>{apt.patientName}</td>
                    <td className={tdCls + ' text-gray-600'}>{apt.doctorName}</td>
                    <td className={tdCls + ' text-gray-600 whitespace-nowrap'}>{apt.appointmentTime ? new Date(apt.appointmentTime).toLocaleString('vi-VN', {dateStyle:'short',timeStyle:'short'}) : '—'}</td>
                    <td className={tdCls + ' text-gray-600 max-w-[180px] truncate'}>{apt.symptomDescription}</td>
                    <td className={tdCls}><Badge status={apt.status} /></td>
                    <td className={tdCls}>
                      <div className="flex gap-1.5">
                        {getActions(apt.status).map(ac => (
                          <button key={ac.action} id={`apt-${ac.action.toLowerCase()}-${apt.id}`}
                            className={`px-2.5 py-1 text-xs font-semibold rounded-lg transition-colors ${ac.cls}`}
                            onClick={() => setConfirmModal({ apt, action: ac.action as AppointmentStatus })}>
                            {ac.label}
                          </button>
                        ))}
                      </div>
                    </td>
                  </tr>
                ))}
                {filtered.length===0 && <tr><td colSpan={7} className="text-center py-10 text-gray-400">Không có dữ liệu</td></tr>}
              </tbody>
            </table>
          )}
        </div>
        <Pagination currentPage={page} totalPages={Math.max(totalPages,1)} onPageChange={setPage} />
      </div>

      <Modal isOpen={!!confirmModal} onClose={() => setConfirmModal(null)} title="Xác nhận thao tác" size="sm">
        {confirmModal && (
          <>
            <p className="text-gray-700">Xác nhận <strong className="text-gray-900">{confirmModal.action==='APPROVED'?'duyệt':confirmModal.action==='REJECTED'?'từ chối':confirmModal.action==='CANCELLED'?'hủy':'hoàn thành'}</strong> lịch hẹn của <strong className="text-gray-900">{confirmModal.apt.patientName}</strong>?</p>
            <div className="flex justify-end gap-3 pt-4 mt-4 border-t border-gray-100">
              <button id="cancel-action-btn" onClick={() => setConfirmModal(null)} className="px-4 py-2 border border-gray-200 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50">Hủy</button>
              <button id="confirm-action-btn" onClick={handleAction} disabled={processing}
                className={`flex items-center gap-1.5 px-4 py-2 text-white text-sm font-semibold rounded-lg disabled:opacity-60 transition-colors ${['APPROVED','COMPLETED'].includes(confirmModal.action) ? 'bg-blue-600 hover:bg-blue-700' : 'bg-red-500 hover:bg-red-600'}`}>
                {processing ? <><Loader2 size={15} className="spin" /> Đang xử lý...</> : 'Xác nhận'}
              </button>
            </div>
          </>
        )}
      </Modal>
    </div>
  );
};

export default AppointmentsAdminPage;
