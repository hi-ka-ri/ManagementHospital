import React, { useState, useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Upload, X, FileText, Image, Loader2, ArrowLeft, Plus, Trash2, Info } from 'lucide-react';
import { doctorApi } from '../../services/api';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';
import type { Medicine } from '../../types';

interface PrescribedItem {
  medicineId: string;
  quantity: number;
  instruction: string;
}

const UploadRecordPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { toasts, addToast, removeToast } = useToast();

  const appointmentId = searchParams.get('appointmentId') || '';
  const patientName = searchParams.get('patientName') || 'Bệnh nhân';

  const [form, setForm] = useState({
    appointmentId,
    diagnosis: '',
  });
  const [prescribed, setPrescribed] = useState<PrescribedItem[]>([]);
  const [availableMedicines, setAvailableMedicines] = useState<Medicine[]>([]);
  const [loadingMeds, setLoadingMeds] = useState(false);

  const [file, setFile] = useState<File | null>(null);
  const [dragOver, setDragOver] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [uploadProgress, setUploadProgress] = useState(0);
  const [errors, setErrors] = useState<Record<string, string>>({});

  // Fetch available medicines for the dropdown list
  useEffect(() => {
    const fetchMeds = async () => {
      setLoadingMeds(true);
      try {
        const res = await doctorApi.getMedicines();
        if (res.data && res.data.data) {
          setAvailableMedicines(res.data.data);
        }
      } catch {
        addToast('Lỗi khi tải danh sách thuốc trong kho', 'error');
      } finally {
        setLoadingMeds(false);
      }
    };
    fetchMeds();
  }, [addToast]);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    setForm((p) => ({ ...p, [e.target.name]: e.target.value }));
    if (errors[e.target.name]) {
      setErrors((prev) => {
        const next = { ...prev };
        delete next[e.target.name];
        return next;
      });
    }
  };

  const handleFile = (incoming: File) => {
    setFile(incoming);
    if (errors.file) {
      setErrors((prev) => {
        const next = { ...prev };
        delete next.file;
        return next;
      });
    }
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    setDragOver(false);
    if (e.dataTransfer.files && e.dataTransfer.files[0]) {
      handleFile(e.dataTransfer.files[0]);
    }
  };

  const removeFile = () => {
    setFile(null);
  };

  // Prescription List Management
  const addPrescribedRow = () => {
    setPrescribed((prev) => [...prev, { medicineId: '', quantity: 1, instruction: '' }]);
  };

  const removePrescribedRow = (idx: number) => {
    setPrescribed((prev) => prev.filter((_, i) => i !== idx));
  };

  const updatePrescribedRow = (idx: number, field: keyof PrescribedItem, val: any) => {
    setPrescribed((prev) =>
      prev.map((item, i) => {
        if (i !== idx) return item;
        return { ...item, [field]: val };
      })
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const nextErrors: Record<string, string> = {};

    if (!form.diagnosis.trim()) {
      nextErrors.diagnosis = 'Chẩn đoán không được để trống';
    }
    if (!file) {
      nextErrors.file = 'Vui lòng tải lên tài liệu đính kèm (X-quang, PDF...)';
    }

    // Validate medicines selection and quantities
    let hasMedError = false;
    prescribed.forEach((item, idx) => {
      if (!item.medicineId) {
        nextErrors[`medicine_${idx}`] = 'Vui lòng chọn thuốc';
        hasMedError = true;
      } else {
        const med = availableMedicines.find((m) => m.id.toString() === item.medicineId);
        if (med) {
          if (item.quantity <= 0) {
            nextErrors[`qty_${idx}`] = 'Số lượng phải lớn hơn 0';
            hasMedError = true;
          } else if (item.quantity > med.quantity) {
            nextErrors[`qty_${idx}`] = `Số lượng vượt quá tồn kho (Tối đa: ${med.quantity} ${med.unit})`;
            hasMedError = true;
          }
        }
      }
    });

    if (Object.keys(nextErrors).length > 0) {
      setErrors(nextErrors);
      addToast(
        hasMedError
          ? 'Vui lòng kiểm tra lại số lượng hoặc chọn loại thuốc phù hợp'
          : 'Vui lòng điền đầy đủ chẩn đoán và tải file đính kèm',
        'error'
      );
      return;
    }

    setUploading(true);
    setUploadProgress(0);
    try {
      const formData = new FormData();
      formData.append('appointmentId', form.appointmentId);
      formData.append('diagnosis', form.diagnosis);
      formData.append('file', file!);

      prescribed.forEach((item, idx) => {
        formData.append(`medicines[${idx}].medicineId`, item.medicineId);
        formData.append(`medicines[${idx}].quantity`, item.quantity.toString());
        formData.append(`medicines[${idx}].instruction`, item.instruction);
      });

      const interval = setInterval(() => {
        setUploadProgress((p) => Math.min(p + 15, 90));
      }, 200);

      await doctorApi.uploadRecord(formData);
      clearInterval(interval);
      setUploadProgress(100);
      addToast('Tạo hồ sơ bệnh án thành công!', 'success');
      setTimeout(() => navigate('/doctor/records'), 1000);
    } catch (err: any) {
      addToast(err.response?.data?.message || 'Lỗi khi tạo hồ sơ bệnh án', 'error');
    } finally {
      setUploading(false);
    }
  };

  const inp = 'w-full px-3 py-2.5 border rounded-lg text-sm text-gray-900 outline-none transition-all bg-white placeholder:text-gray-400 focus:border-blue-600 focus:ring-2 focus:ring-blue-100';
  const inpReadonly = 'w-full px-3 py-2.5 border border-gray-100 rounded-lg text-sm text-gray-500 bg-gray-50 outline-none cursor-not-allowed';
  const labelStyle = 'block text-[13px] font-medium text-gray-700 mb-1.5';

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div className="mb-6">
        <button onClick={() => navigate(-1)} className="inline-flex items-center gap-2 text-sm text-gray-500 hover:text-blue-600 transition-colors mb-2">
          <ArrowLeft size={18} /> Quay lại
        </button>
        <h1 className="text-2xl font-bold text-gray-900">Tạo hồ sơ bệnh án</h1>
        <p className="text-sm text-gray-500 mt-1">Lập bệnh án mới cho bệnh nhân của bạn</p>
      </div>

      <div className="max-w-3xl mx-auto">
        <form onSubmit={handleSubmit} id="upload-record-form" className="space-y-5" noValidate>

          {/* Patient Info */}
          <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
            <div className="px-6 py-4 border-b border-gray-100">
              <h2 className="text-base font-semibold text-gray-900">Thông tin lịch hẹn</h2>
            </div>
            <div className="p-6">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelStyle}>Bệnh nhân</label>
                  <input className={inpReadonly} value={patientName} readOnly />
                </div>
                <div>
                  <label className={labelStyle}>Mã lịch hẹn</label>
                  <input className={inpReadonly} value={appointmentId || 'N/A'} readOnly />
                </div>
              </div>
            </div>
          </div>

          {/* Diagnosis */}
          <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
            <div className="px-6 py-4 border-b border-gray-100">
              <h2 className="text-base font-semibold text-gray-900">Thông tin khám bệnh</h2>
            </div>
            <div className="p-6">
              <div>
                <label className={labelStyle} htmlFor="diagnosis">
                  Chẩn đoán của bác sĩ <span className="text-red-500">*</span>
                </label>
                <textarea
                  id="diagnosis"
                  name="diagnosis"
                  className={`${inp} resize-none ${errors.diagnosis ? 'border-red-500 focus:border-red-600 focus:ring-2 focus:ring-red-100' : 'border-gray-200 focus:border-blue-600 focus:ring-2 focus:ring-blue-100'}`}
                  rows={3}
                  placeholder="Nhập chẩn đoán cụ thể cho bệnh nhân..."
                  value={form.diagnosis}
                  onChange={handleChange}
                />
                {errors.diagnosis && <p className="text-xs text-red-500 mt-1">{errors.diagnosis}</p>}
              </div>
            </div>
          </div>

          {/* Prescription Medicine Items */}
          <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
            <div className="px-6 py-4 border-b border-gray-100 flex justify-between items-center bg-gray-50/50">
              <div>
                <h2 className="text-base font-semibold text-gray-900">Kê đơn thuốc điều trị</h2>
                <p className="text-xs text-gray-500 mt-0.5">Chọn loại thuốc và liều lượng từ kho dược phòng khám</p>
              </div>
              <button
                type="button"
                id="add-med-row-btn"
                onClick={addPrescribedRow}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-blue-600 hover:text-white border border-blue-600 hover:bg-blue-600 rounded-lg transition-colors"
              >
                <Plus size={14} /> Thêm thuốc
              </button>
            </div>
            <div className="p-6">
              {loadingMeds ? (
                <div className="flex justify-center py-6 text-blue-600">
                  <Loader2 size={24} className="animate-spin" />
                </div>
              ) : prescribed.length === 0 ? (
                <div className="flex flex-col items-center py-6 text-gray-400 border border-dashed border-gray-200 rounded-xl bg-gray-50/50">
                  <Info size={28} className="opacity-40 mb-2" />
                  <p className="text-sm font-medium">Bệnh nhân chưa được kê đơn thuốc nào</p>
                  <p className="text-xs text-gray-500 mt-0.5">Click nút "Thêm thuốc" ở góc phải để tạo đơn kê</p>
                </div>
              ) : (
                <div className="space-y-4">
                  {prescribed.map((item, idx) => {
                    const selectedMed = availableMedicines.find((m) => m.id.toString() === item.medicineId);
                    return (
                      <div key={idx} className="p-4 border border-gray-100 rounded-xl bg-gray-50/50 relative">
                        <button
                          type="button"
                          onClick={() => removePrescribedRow(idx)}
                          className="absolute top-4 right-4 p-1 text-gray-400 hover:text-red-500 transition-colors"
                          title="Xóa dòng thuốc"
                        >
                          <Trash2 size={16} />
                        </button>
                        <div className="grid grid-cols-1 sm:grid-cols-12 gap-3 pr-8">
                          {/* Medicine Dropdown */}
                          <div className="sm:col-span-6">
                            <label className="block text-xs font-semibold text-gray-600 mb-1">Tên thuốc <span className="text-red-500">*</span></label>
                            <select
                              className={`${inp} py-2 ${errors[`medicine_${idx}`] ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : 'border-gray-200'}`}
                              value={item.medicineId}
                              onChange={(e) => {
                                updatePrescribedRow(idx, 'medicineId', e.target.value);
                                if (errors[`medicine_${idx}`]) {
                                  setErrors((prev) => {
                                    const n = { ...prev };
                                    delete n[`medicine_${idx}`];
                                    return n;
                                  });
                                }
                              }}
                            >
                              <option value="">-- Chọn thuốc trong kho --</option>
                              {availableMedicines.map((m) => (
                                <option key={m.id} value={m.id}>
                                  {m.name} ({m.unit}) - Còn lại: {m.quantity}
                                </option>
                              ))}
                            </select>
                            {errors[`medicine_${idx}`] && (
                              <p className="text-xs text-red-500 mt-1">{errors[`medicine_${idx}`]}</p>
                            )}
                          </div>

                          {/* Quantity */}
                          <div className="sm:col-span-3">
                            <label className="block text-xs font-semibold text-gray-600 mb-1">Số lượng <span className="text-red-500">*</span></label>
                            <div className="flex items-center gap-1.5">
                              <input
                                type="number"
                                min="1"
                                className={`${inp} py-2 ${errors[`qty_${idx}`] ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : 'border-gray-200'}`}
                                value={item.quantity}
                                onChange={(e) => {
                                  updatePrescribedRow(idx, 'quantity', Number(e.target.value));
                                  if (errors[`qty_${idx}`]) {
                                    setErrors((prev) => {
                                      const n = { ...prev };
                                      delete n[`qty_${idx}`];
                                      return n;
                                    });
                                  }
                                }}
                              />
                              {selectedMed && (
                                <span className="text-xs font-medium text-gray-500 whitespace-nowrap bg-white px-2 py-2.5 border border-gray-200 rounded-lg">
                                  {selectedMed.unit}
                                </span>
                              )}
                            </div>
                            {errors[`qty_${idx}`] && (
                              <p className="text-xs text-red-500 mt-1">{errors[`qty_${idx}`]}</p>
                            )}
                          </div>

                          {/* Instruction */}
                          <div className="sm:col-span-12 mt-2">
                            <label className="block text-xs font-semibold text-gray-600 mb-1">Cách dùng / Hướng dẫn sử dụng</label>
                            <input
                              className={`${inp} py-2`}
                              placeholder="Ví dụ: Uống 2 lần/ngày, mỗi lần 1 viên sau ăn sáng/tối."
                              value={item.instruction}
                              onChange={(e) => updatePrescribedRow(idx, 'instruction', e.target.value)}
                            />
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </div>

          {/* File Upload */}
          <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
            <div className="px-6 py-4 border-b border-gray-100">
              <h2 className="text-base font-semibold text-gray-900">Tài liệu đính kèm (Yêu cầu)</h2>
            </div>
            <div className="p-6">
              {!file && (
                <div
                  id="dropzone"
                  onDragOver={(e) => { e.preventDefault(); setDragOver(true); }}
                  onDragLeave={() => setDragOver(false)}
                  onDrop={handleDrop}
                  className={`flex flex-col items-center gap-3 py-10 border-2 border-dashed rounded-xl transition-colors cursor-pointer ${
                    errors.file ? 'border-red-300 bg-red-50/20' : dragOver ? 'border-blue-400 bg-blue-50' : 'border-gray-200 bg-gray-50 hover:border-blue-300 hover:bg-blue-50/40'
                  }`}
                  onClick={() => document.getElementById('file-input')?.click()}
                >
                  <div className="w-12 h-12 rounded-full bg-blue-50 text-blue-600 flex items-center justify-center">
                    <Upload size={22} />
                  </div>
                  <div className="text-center">
                    <p className="text-sm font-semibold text-gray-800">Tải hồ sơ khám lên</p>
                    <p className="text-xs text-gray-500 mt-1">Kéo thả file hoặc Click để chọn tệp</p>
                  </div>
                  <input
                    id="file-input"
                    type="file"
                    className="hidden"
                    onChange={(e) => e.target.files?.[0] && handleFile(e.target.files[0])}
                  />
                </div>
              )}

              {file && (
                <div className="flex items-center justify-between p-4 border border-blue-100 bg-blue-50/30 rounded-xl">
                  <div className="flex items-center gap-3">
                    <div className="w-10 h-10 rounded-lg bg-blue-100 text-blue-600 flex items-center justify-center">
                      {file.type.startsWith('image/') ? <Image size={20} /> : <FileText size={20} />}
                    </div>
                    <div>
                      <p className="text-sm font-semibold text-gray-800 truncate max-w-md">{file.name}</p>
                      <p className="text-xs text-gray-500">{(file.size / 1024 / 1024).toFixed(2)} MB</p>
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={removeFile}
                    className="p-1.5 rounded-lg text-gray-400 hover:text-red-500 hover:bg-red-50 transition-colors"
                  >
                    <X size={18} />
                  </button>
                </div>
              )}
              {errors.file && <p className="text-xs text-red-500 mt-1">{errors.file}</p>}
            </div>
          </div>

          {/* Submit */}
          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => navigate(-1)}
              className="px-5 py-2.5 border border-gray-200 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50"
            >
              Hủy
            </button>
            <button
              type="submit"
              id="upload-record-submit-btn"
              disabled={uploading}
              className="flex items-center gap-1.5 px-6 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg shadow-sm disabled:opacity-60 transition-all"
            >
              {uploading ? (
                <>
                  <Loader2 size={16} className="animate-spin" />
                  Đang tải lên ({uploadProgress}%)
                </>
              ) : (
                'Hoàn tất bệnh án'
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default UploadRecordPage;
