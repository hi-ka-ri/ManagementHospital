import React, { useEffect, useState, useCallback } from 'react';
import { Search, Phone, Mail, FileText } from 'lucide-react';
import { doctorApi } from '../../services/api';
import type { User } from '../../types';

const DoctorPatientsPage: React.FC = () => {
  const [patients, setPatients] = useState<User[]>([]);
  const [filtered, setFiltered] = useState<User[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await doctorApi.getPatients();
      const payload = res.data?.data ?? res.data;
      const list: User[] = Array.isArray(payload) ? payload : (payload?.content ?? []);
      setPatients(list);
      setFiltered(list);
    } catch {
      setPatients([]);
      setFiltered([]);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  useEffect(() => {
    if (!search.trim()) {
      setFiltered(patients);
      return;
    }
    const q = search.toLowerCase();
    setFiltered(patients.filter(p =>
      p.fullName.toLowerCase().includes(q) ||
      p.email.toLowerCase().includes(q) ||
      p.phone?.toLowerCase().includes(q)
    ));
  }, [search, patients]);

  const Avatar = ({ name }: { name: string }) => {
    const initials = name.split(' ').map(w => w[0]).join('').slice(0, 2).toUpperCase();
    return (
      <div className="w-10 h-10 rounded-full bg-gradient-to-br from-blue-500 to-teal-400 flex items-center justify-center text-white text-sm font-bold flex-shrink-0">
        {initials}
      </div>
    );
  };

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Danh sách bệnh nhân</h1>
        <p className="text-sm text-gray-500 mt-1">Các bệnh nhân đã từng có lịch hẹn với bạn</p>
      </div>

      {/* Search */}
      <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-4 mb-5">
        <div className="relative max-w-sm">
          <Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" />
          <input
            id="patient-search"
            className="w-full pl-9 pr-3 py-2 border border-gray-200 rounded-lg text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100"
            placeholder="Tìm theo tên, email, SĐT..."
            value={search}
            onChange={e => setSearch(e.target.value)}
          />
        </div>
      </div>

      {/* Cards Grid */}
      {loading ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {Array.from({ length: 6 }).map((_, i) => (
            <div key={i} className="h-28 bg-gray-100 rounded-xl animate-pulse" />
          ))}
        </div>
      ) : filtered.length === 0 ? (
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm py-16 text-center text-gray-400">
          <Search size={40} className="mx-auto mb-3 text-gray-200" />
          <p>{search ? 'Không tìm thấy bệnh nhân phù hợp' : 'Chưa có bệnh nhân nào'}</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {filtered.map(patient => (
            <div
              key={patient.id}
              id={`patient-card-${patient.id}`}
              className="bg-white rounded-xl border border-gray-100 shadow-sm p-5 hover:shadow-md hover:-translate-y-0.5 transition-all duration-200"
            >
              <div className="flex items-center gap-3 mb-3">
                <Avatar name={patient.fullName} />
                <div className="flex-1 min-w-0">
                  <p className="font-semibold text-gray-900 truncate">{patient.fullName}</p>
                  <span className={`inline-flex items-center gap-1 text-xs font-medium ${patient.active ? 'text-green-600' : 'text-gray-400'}`}>
                    <span className={`w-1.5 h-1.5 rounded-full ${patient.active ? 'bg-green-500' : 'bg-gray-300'}`} />
                    {patient.active ? 'Hoạt động' : 'Đã khóa'}
                  </span>
                </div>
              </div>
              <div className="space-y-1.5 text-sm text-gray-600">
                <div className="flex items-center gap-2">
                  <Mail size={13} className="text-gray-400 flex-shrink-0" />
                  <span className="truncate">{patient.email}</span>
                </div>
                <div className="flex items-center gap-2">
                  <Phone size={13} className="text-gray-400 flex-shrink-0" />
                  <span>{patient.phone || '—'}</span>
                </div>
              </div>
              <a
                id={`view-patient-records-${patient.id}`}
                href={`/doctor/records?patientId=${patient.id}`}
                className="mt-3 flex items-center gap-1.5 text-xs text-blue-600 hover:text-blue-800 font-medium"
              >
                <FileText size={13} /> Xem hồ sơ bệnh án
              </a>
            </div>
          ))}
        </div>
      )}

      {!loading && filtered.length > 0 && (
        <p className="text-sm text-gray-400 mt-4 text-right">Hiển thị {filtered.length} / {patients.length} bệnh nhân</p>
      )}
    </div>
  );
};

export default DoctorPatientsPage;
