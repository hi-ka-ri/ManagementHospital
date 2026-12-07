import React, { useEffect, useState, useCallback } from 'react';
import { Search, Star, CalendarCheck, Phone, Mail } from 'lucide-react';
import { patientApi } from '../../services/api';
import { useNavigate } from 'react-router-dom';

interface DoctorItem {
  id: number;
  fullName: string;
  email: string;
  phone: string;
  active: boolean;
  averageRating?: number | null;
  totalReviews?: number;
  specialization?: string;
}

const FindDoctorsPage: React.FC = () => {
  const navigate = useNavigate();
  const [doctors, setDoctors] = useState<DoctorItem[]>([]);
  const [filtered, setFiltered] = useState<DoctorItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [searching, setSearching] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    try {
      const res = await patientApi.getDoctors();
      const payload = res.data?.data ?? res.data;
      const list: DoctorItem[] = Array.isArray(payload) ? payload : (payload?.content ?? []);
      setDoctors(list);
      setFiltered(list);
    } catch {
      setDoctors([]);
      setFiltered([]);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { loadAll(); }, [loadAll]);

  // Search by name via API
  const handleSearch = useCallback(async (q: string) => {
    if (!q.trim()) {
      setFiltered(doctors);
      return;
    }
    setSearching(true);
    try {
      const res = await patientApi.searchDoctors(q);
      const payload = res.data?.data ?? res.data;
      const list: DoctorItem[] = Array.isArray(payload) ? payload : (payload?.content ?? []);
      setFiltered(list);
    } catch {
      // fallback to client-side filter
      const lq = q.toLowerCase();
      setFiltered(doctors.filter(d => d.fullName.toLowerCase().includes(lq)));
    } finally {
      setSearching(false);
    }
  }, [doctors]);

  // Debounce search
  useEffect(() => {
    const timer = setTimeout(() => { handleSearch(search); }, 400);
    return () => clearTimeout(timer);
  }, [search, handleSearch]);

  const Stars = ({ rating }: { rating: number }) => (
    <div className="flex gap-0.5">
      {Array.from({ length: 5 }).map((_, i) => (
        <Star key={i} size={12} className={i < Math.round(rating) ? 'fill-yellow-400 text-yellow-400' : 'text-gray-200'} />
      ))}
    </div>
  );

  const Avatar = ({ name }: { name: string }) => {
    const initials = name.split(' ').map(w => w[0]).join('').slice(0, 2).toUpperCase();
    return (
      <div className="w-14 h-14 rounded-full bg-gradient-to-br from-blue-500 to-indigo-500 flex items-center justify-center text-white text-lg font-bold flex-shrink-0">
        {initials}
      </div>
    );
  };

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Tìm bác sĩ</h1>
        <p className="text-sm text-gray-500 mt-1">Tìm kiếm và đặt lịch với bác sĩ phù hợp</p>
      </div>

      {/* Search bar */}
      <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-4 mb-5">
        <div className="relative">
          <Search size={18} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-gray-400" />
          {searching && (
            <div className="absolute right-3.5 top-1/2 -translate-y-1/2 w-4 h-4 border-2 border-blue-300 border-t-blue-600 rounded-full animate-spin" />
          )}
          <input
            id="doctor-search-input"
            className="w-full pl-10 pr-10 py-2.5 border border-gray-200 rounded-lg text-sm outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100"
            placeholder="Tìm theo tên bác sĩ..."
            value={search}
            onChange={e => setSearch(e.target.value)}
          />
        </div>
        <p className="text-xs text-gray-400 mt-2">Tìm thấy {filtered.length} bác sĩ</p>
      </div>

      {/* Doctor cards */}
      {loading ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {Array.from({ length: 6 }).map((_, i) => <div key={i} className="h-44 bg-gray-100 rounded-xl animate-pulse" />)}
        </div>
      ) : filtered.length === 0 ? (
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm py-16 text-center text-gray-400">
          <Search size={40} className="mx-auto mb-3 text-gray-200" />
          <p>Không tìm thấy bác sĩ nào</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {filtered.map(doc => (
            <div
              key={doc.id}
              id={`doctor-card-${doc.id}`}
              className="bg-white rounded-xl border border-gray-100 shadow-sm p-5 hover:shadow-md hover:-translate-y-0.5 transition-all duration-200 flex flex-col gap-3"
            >
              <div className="flex items-center gap-3">
                <Avatar name={doc.fullName} />
                <div className="flex-1 min-w-0">
                  <p className="font-semibold text-gray-900 leading-tight">{doc.fullName}</p>
                  {doc.specialization && (
                    <p className="text-xs text-blue-600 mt-0.5">{doc.specialization}</p>
                  )}
                  {typeof doc.averageRating === 'number' ? (
                    <div className="flex items-center gap-1.5 mt-1">
                      <Stars rating={doc.averageRating} />
                      <span className="text-xs text-gray-500">{doc.averageRating.toFixed(1)} ({doc.totalReviews})</span>
                    </div>
                  ) : (
                    <p className="text-xs text-gray-400 mt-1">Chưa có đánh giá</p>
                  )}
                </div>
              </div>

              <div className="space-y-1.5 text-sm text-gray-600">
                <div className="flex items-center gap-2">
                  <Mail size={13} className="text-gray-400 flex-shrink-0" />
                  <span className="truncate">{doc.email}</span>
                </div>
                <div className="flex items-center gap-2">
                  <Phone size={13} className="text-gray-400 flex-shrink-0" />
                  <span>{doc.phone || '—'}</span>
                </div>
              </div>

              <button
                id={`book-with-doctor-${doc.id}`}
                onClick={() => navigate(`/patient/appointments/new?doctorId=${doc.id}`)}
                className="mt-auto w-full flex items-center justify-center gap-2 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors"
              >
                <CalendarCheck size={15} /> Đặt lịch khám
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export default FindDoctorsPage;
