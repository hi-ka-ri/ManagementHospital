import React, { useEffect, useState, useCallback } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  ShieldCheck, Search, Loader2, Pill, Stethoscope, Building2, Lock, AlertCircle, CalendarClock
} from 'lucide-react';
import PublicHeader from '../../components/Layout/PublicHeader';
import { publicApi } from '../../services/api';
import type { PrescriptionVerification } from '../../types';

const PrescriptionVerifyPage: React.FC = () => {
  const { code } = useParams<{ code?: string }>();
  const navigate = useNavigate();

  const [inputCode, setInputCode] = useState(code || '');
  const [inputError, setInputError] = useState('');
  const [loading, setLoading] = useState(!!code);
  const [result, setResult] = useState<PrescriptionVerification | null>(null);
  const [notFoundError, setNotFoundError] = useState('');

  const verify = useCallback(async (rxCode: string) => {
    setLoading(true);
    setNotFoundError('');
    try {
      const res = await publicApi.verifyPrescription(rxCode.trim());
      setResult(res.data?.data ?? res.data);
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      setResult(null);
      setNotFoundError(apiErr.response?.data?.message || 'Không tìm thấy đơn thuốc điện tử hợp lệ với mã này.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (code) {
      setInputCode(code);
      verify(code);
    }
  }, [code, verify]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!inputCode.trim()) {
      setInputError('Vui lòng nhập mã đơn thuốc điện tử (ví dụ: RX-20261224-XXXXX)');
      return;
    }
    setInputError('');
    navigate(`/verify/prescription/${encodeURIComponent(inputCode.trim())}`);
    verify(inputCode.trim());
  };

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      <PublicHeader />

      <main className="max-w-3xl mx-auto px-4 sm:px-6 py-10 flex-1 w-full space-y-6">
        <div className="text-center space-y-2">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-teal-50 border border-teal-200 text-teal-800 text-xs font-bold">
            <ShieldCheck size={15} /> Cổng Xác thực Đơn thuốc Điện tử (QR)
          </div>
          <h1 className="text-2xl font-bold text-gray-900">Tra cứu & Đối chiếu Tính hợp lệ Đơn thuốc</h1>
          <p className="text-sm text-gray-500">
            Dành cho nhà thuốc và bệnh nhân quét mã QR trên đơn thuốc PDF để xác nhận đơn thuốc được phát hành chính thức từ Phòng khám Đa khoa MedCare+.
          </p>
        </div>

        <form
          onSubmit={handleSubmit}
          noValidate
          className="bg-white rounded-2xl border border-gray-100 shadow-sm p-4 flex flex-col sm:flex-row gap-3 items-start"
        >
          <div className="flex-1 w-full">
            <input
              id="verify-rx-input"
              className={`w-full px-3.5 py-2.5 border rounded-xl text-sm font-mono outline-none focus:ring-2 ${
                inputError
                  ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
                  : 'border-gray-200 focus:border-teal-600 focus:ring-teal-100'
              }`}
              placeholder="Nhập mã đơn thuốc (VD: RX-20261224-DEMO1)"
              value={inputCode}
              onChange={(e) => {
                setInputCode(e.target.value);
                if (inputError) setInputError('');
              }}
            />
            {inputError && <p className="text-xs text-red-500 mt-1">{inputError}</p>}
          </div>
          <button
            type="submit"
            className="inline-flex items-center gap-1.5 px-5 py-2.5 bg-teal-600 hover:bg-teal-700 text-white text-sm font-semibold rounded-xl flex-shrink-0"
          >
            <Search size={16} /> Xác thực
          </button>
        </form>

        {loading && (
          <div className="flex justify-center py-14 text-teal-600">
            <Loader2 size={32} className="animate-spin" />
          </div>
        )}

        {!loading && notFoundError && (
          <div className="bg-red-50 border border-red-200 rounded-2xl p-6 text-center space-y-2">
            <AlertCircle size={32} className="mx-auto text-red-500" />
            <h2 className="text-base font-bold text-red-800">Không xác thực được đơn thuốc</h2>
            <p className="text-sm text-red-700">{notFoundError}</p>
          </div>
        )}

        {!loading && result && result.valid && (
          <div className="bg-white rounded-2xl border border-emerald-200 shadow-sm overflow-hidden">
            <div className="bg-emerald-600 text-white px-6 py-4 flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <ShieldCheck size={24} />
                <div>
                  <div className="text-xs text-emerald-100">Kết quả xác thực điện tử</div>
                  <div className="text-base font-bold">ĐƠN THUỐC HỢP LỆ — ĐƯỢC PHÁT HÀNH CHÍNH THỨC</div>
                </div>
              </div>
              <code className="bg-white/15 px-3 py-1 rounded-lg text-sm font-bold tracking-wide">
                {result.prescriptionCode}
              </code>
            </div>

            <div className="p-6 space-y-5">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm bg-slate-50 rounded-xl p-4 border border-gray-100">
                <div>
                  <div className="text-xs text-gray-500 flex items-center gap-1"><Building2 size={12} /> Cơ sở y tế</div>
                  <div className="font-bold text-gray-900 mt-0.5">{result.clinicName}</div>
                </div>
                <div>
                  <div className="text-xs text-gray-500 flex items-center gap-1"><Stethoscope size={12} /> Bác sĩ kê đơn</div>
                  <div className="font-bold text-gray-900 mt-0.5">
                    {result.doctorDegree ? `${result.doctorDegree} ` : ''}{result.doctorName}
                  </div>
                  <div className="text-xs text-gray-500">{result.specialtyName}</div>
                </div>
                <div>
                  <div className="text-xs text-gray-500">Bệnh nhân (đã ẩn danh một phần)</div>
                  <div className="font-semibold text-gray-900 mt-0.5">
                    {result.maskedPatientName} • <span className="font-mono text-xs text-blue-700">{result.patientCode}</span>
                  </div>
                </div>
                <div>
                  <div className="text-xs text-gray-500">Thời điểm kê đơn</div>
                  <div className="font-semibold text-gray-900 mt-0.5">
                    {result.issuedAt ? new Date(result.issuedAt).toLocaleString('vi-VN') : '—'}
                  </div>
                </div>
              </div>

              <div>
                <h3 className="text-xs font-bold uppercase tracking-wide text-gray-500 mb-2.5 flex items-center gap-1.5">
                  <Pill size={14} className="text-teal-600" /> Danh mục thuốc đối chiếu ({result.medicines.length} loại)
                </h3>
                <div className="overflow-x-auto border border-gray-100 rounded-xl">
                  <table className="w-full text-sm">
                    <thead className="bg-gray-50 text-xs font-semibold text-gray-500 uppercase">
                      <tr>
                        <th className="text-left px-4 py-2.5">Tên thuốc</th>
                        <th className="text-center px-4 py-2.5">Số lượng</th>
                        <th className="text-left px-4 py-2.5">Chỉ dẫn bác sĩ</th>
                      </tr>
                    </thead>
                    <tbody>
                      {result.medicines.map((m, idx) => (
                        <tr key={idx} className="border-t border-gray-100">
                          <td className="px-4 py-2.5 font-semibold text-gray-900">{m.medicineName}</td>
                          <td className="px-4 py-2.5 text-center font-bold text-teal-700 whitespace-nowrap">
                            {m.quantity} {m.unit}
                          </td>
                          <td className="px-4 py-2.5 text-xs text-gray-700">{m.instruction || 'Theo chỉ dẫn bác sĩ'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>

              {result.followUpDate && (
                <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-blue-700 bg-blue-50 px-3 py-1.5 rounded-lg">
                  <CalendarClock size={14} /> Ngày hẹn tái khám: {new Date(result.followUpDate).toLocaleDateString('vi-VN')}
                </div>
              )}

              <div className="flex items-start gap-2 text-xs text-gray-600 bg-slate-50 border border-gray-200 rounded-xl p-3.5">
                <Lock size={15} className="text-slate-500 flex-shrink-0 mt-0.5" />
                <span>{result.privacyNotice}</span>
              </div>
            </div>
          </div>
        )}
      </main>
    </div>
  );
};

export default PrescriptionVerifyPage;
