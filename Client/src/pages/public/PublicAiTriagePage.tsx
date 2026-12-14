import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Bot, Send, Loader2, AlertTriangle, DoorOpen, CalendarPlus, ShieldAlert } from 'lucide-react';
import PublicHeader from '../../components/Layout/PublicHeader';
import { publicApi } from '../../services/api';
import type { PublicAiTriageResponse } from '../../types';

const SAMPLE_PROMPTS = [
  'Tôi bị đau vùng thượng vị, ợ chua sau ăn 3 ngày nay',
  'Tôi bị đau họng, nghẹt mũi và đau nhức vùng trán',
  'Da tay nổi mẩn đỏ và ngứa nhiều vào ban đêm',
  'Gần đây tôi hay hồi hộp, đo huyết áp ở nhà thấy hơi cao',
];

const fmtVnd = (n?: number) =>
  typeof n === 'number' ? new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n) : '—';

const PublicAiTriagePage: React.FC = () => {
  const navigate = useNavigate();
  const [symptoms, setSymptoms] = useState('');
  const [symptomError, setSymptomError] = useState('');
  const [loading, setLoading] = useState(false);
  const [apiError, setApiError] = useState('');
  const [result, setResult] = useState<PublicAiTriageResponse | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setApiError('');
    if (!symptoms.trim()) {
      setSymptomError('Vui lòng mô tả triệu chứng hoặc tình trạng sức khỏe hiện tại của bạn');
      return;
    }
    setSymptomError('');
    setLoading(true);
    try {
      const res = await publicApi.aiTriage(symptoms.trim());
      setResult(res.data?.data ?? res.data);
    } catch (err: unknown) {
      const apiErr = err as { response?: { status?: number; data?: { message?: string } } };
      if (apiErr.response?.status === 429) {
        setApiError(apiErr.response?.data?.message || 'Bạn đã vượt quá giới hạn lượt hỏi AI trong giờ. Vui lòng thử lại sau.');
      } else {
        setApiError(apiErr.response?.data?.message || 'Không thể kết nối Trợ lý AI lúc này. Vui lòng thử lại.');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleBookRecommended = () => {
    if (!result?.recommendedSpecialty) return;
    const params = new URLSearchParams({
      specialtyId: String(result.recommendedSpecialty.id),
      symptoms: result.suggestedSymptoms || symptoms.trim(),
    });
    navigate(`/booking?${params.toString()}`);
  };

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      <PublicHeader />

      <main className="max-w-3xl mx-auto px-4 sm:px-6 py-10 flex-1 w-full">
        <div className="bg-white rounded-2xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="bg-gradient-to-r from-blue-600 to-indigo-700 text-white p-6">
            <div className="flex items-center gap-3">
              <div className="w-11 h-11 rounded-xl bg-white/15 flex items-center justify-center">
                <Bot size={24} />
              </div>
              <div>
                <h1 className="text-xl font-bold">Trợ lý AI Tư vấn Chọn Khoa Khám</h1>
                <p className="text-xs sm:text-sm text-blue-100 mt-0.5">
                  Mô tả triệu chứng hiện tại để AI đối chiếu cẩm nang phân luồng & gợi ý đúng chuyên khoa, số phòng khám.
                </p>
              </div>
            </div>
          </div>

          <div className="p-6 space-y-5">
            {/* Fixed medical disclaimer */}
            <div className="flex items-start gap-2.5 bg-amber-50 border border-amber-200 text-amber-900 rounded-xl p-3.5 text-xs leading-relaxed">
              <ShieldAlert size={16} className="mt-0.5 flex-shrink-0 text-amber-600" />
              <span>
                <strong>Lưu ý miễn trừ trách nhiệm y tế:</strong> Trợ lý AI chỉ hỗ trợ định hướng chuyên khoa dựa trên tài liệu phân luồng,{' '}
                <strong>không chẩn đoán bệnh và không kê đơn thuốc</strong>. Nếu có dấu hiệu nguy hiểm (đau ngực dữ dội, khó thở, ngất xỉu, chảy máu nhiều...), hãy gọi cấp cứu <strong>115</strong> ngay lập tức.
              </span>
            </div>

            {/* Sample prompts */}
            <div>
              <div className="text-xs font-semibold text-gray-500 mb-2">Gợi ý mô tả nhanh:</div>
              <div className="flex flex-wrap gap-2">
                {SAMPLE_PROMPTS.map((sample) => (
                  <button
                    key={sample}
                    type="button"
                    onClick={() => {
                      setSymptoms(sample);
                      setSymptomError('');
                    }}
                    className="text-xs px-3 py-1.5 rounded-full bg-slate-100 hover:bg-blue-50 hover:text-blue-700 text-gray-700 transition-colors"
                  >
                    {sample}
                  </button>
                ))}
              </div>
            </div>

            <form onSubmit={handleSubmit} id="public-ai-triage-form" className="space-y-3" noValidate>
              <div>
                <label htmlFor="triage-symptoms" className="block text-sm font-semibold text-gray-700 mb-1.5">
                  Tình trạng sức khỏe / Triệu chứng hiện tại của bạn
                </label>
                <textarea
                  id="triage-symptoms"
                  rows={4}
                  className={`w-full px-3.5 py-2.5 border rounded-xl text-sm text-gray-900 outline-none focus:ring-2 transition-all placeholder:text-gray-400 ${
                    symptomError
                      ? 'border-red-500 focus:border-red-600 focus:ring-red-100'
                      : 'border-gray-200 focus:border-blue-600 focus:ring-blue-100'
                  }`}
                  placeholder="Ví dụ: Tôi bị đau vùng thượng vị, ợ chua sau ăn 3 ngày nay..."
                  value={symptoms}
                  onChange={(e) => {
                    setSymptoms(e.target.value);
                    if (symptomError) setSymptomError('');
                  }}
                />
                {symptomError && <p className="text-xs text-red-500 mt-1">{symptomError}</p>}
              </div>

              {apiError && (
                <div className="px-4 py-2.5 rounded-lg bg-red-50 border border-red-200 text-red-700 text-sm">
                  {apiError}
                </div>
              )}

              <button
                type="submit"
                id="triage-submit-btn"
                disabled={loading}
                className="w-full sm:w-auto inline-flex items-center justify-center gap-2 px-6 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-xl transition-colors disabled:opacity-60"
              >
                {loading ? <><Loader2 size={16} className="animate-spin" /> Đang phân tích phân luồng...</> : <><Send size={16} /> Phân tích & Gợi ý khoa khám</>}
              </button>
            </form>

            {/* Result Card */}
            {result && (
              <div className="pt-4 border-t border-gray-100 space-y-4">
                {result.emergency ? (
                  <div className="bg-red-50 border-2 border-red-300 rounded-2xl p-5 space-y-2">
                    <div className="flex items-center gap-2 text-red-700 font-bold text-base">
                      <AlertTriangle size={20} /> Cảnh báo dấu hiệu cấp cứu
                    </div>
                    <p className="text-sm text-red-800 whitespace-pre-line leading-relaxed">{result.reply}</p>
                  </div>
                ) : (
                  <>
                    <div className="bg-blue-50/60 border border-blue-100 rounded-2xl p-5 space-y-2">
                      <div className="text-xs font-bold uppercase tracking-wide text-blue-700">
                        Phản hồi tham khảo từ Trợ lý AI
                      </div>
                      <p className="text-sm text-gray-800 whitespace-pre-line leading-relaxed">{result.reply}</p>
                    </div>

                    {result.recommendedSpecialty && (
                      <div className="bg-emerald-50/70 border border-emerald-200 rounded-2xl p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                        <div className="space-y-1">
                          <div className="text-xs font-semibold uppercase tracking-wide text-emerald-700">
                            Chuyên khoa & Phòng khám đề xuất
                          </div>
                          <div className="text-lg font-bold text-gray-900">{result.recommendedSpecialty.name}</div>
                          <div className="flex flex-wrap items-center gap-3 text-xs text-gray-700">
                            <span className="inline-flex items-center gap-1 font-semibold text-emerald-800">
                              <DoorOpen size={14} /> {result.recommendedSpecialty.roomNumber}
                            </span>
                            <span>•</span>
                            <span>
                              Phí khám dự kiến: <strong>{fmtVnd(result.recommendedSpecialty.consultationFee)}</strong>
                            </span>
                          </div>
                        </div>

                        <button
                          type="button"
                          id="book-recommended-specialty-btn"
                          onClick={handleBookRecommended}
                          className="inline-flex items-center justify-center gap-2 px-5 py-3 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-xl shadow-sm transition-colors flex-shrink-0"
                        >
                          <CalendarPlus size={17} /> Đăng ký khám khoa này ngay
                        </button>
                      </div>
                    )}
                  </>
                )}

                <p className="text-[11px] text-gray-500 italic">{result.disclaimer}</p>
              </div>
            )}
          </div>
        </div>
      </main>
    </div>
  );
};

export default PublicAiTriagePage;
