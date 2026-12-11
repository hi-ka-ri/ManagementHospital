import React, { useState, useEffect, useCallback } from 'react';
import { Search, Plus, Edit2, Trash2, Loader2, Package, RefreshCw } from 'lucide-react';
import { adminMedicineApi } from '../../services/api';
import type { Medicine } from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';
import Modal from '../../components/common/Modal';
import Pagination from '../../components/common/Pagination';
import { extractPageData } from '../../utils/apiResponse';

const emptyForm = { name: '', unit: 'Viên', quantity: 0, price: 0 };
const inp = 'w-full px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 transition-all placeholder:text-gray-400';
const thCls = 'text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide bg-gray-50';
const tdCls = 'px-4 py-3 border-t border-gray-50 text-sm text-gray-700';

const MedicinesPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [pageSize, setPageSize] = useState(10);

  // Modals
  const [modalOpen, setModalOpen] = useState(false);
  const [editMed, setEditMed] = useState<Medicine | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<Medicine | null>(null);

  // Form State & Errors
  const [form, setForm] = useState(emptyForm);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);

  const fetchMedicines = useCallback(async () => {
    setLoading(true);
    try {
      const res = await adminMedicineApi.getAll({ page, size: pageSize, search: search || undefined });
      const pageData = extractPageData<Medicine>(res);
      if (pageData) {
        setMedicines(pageData.content || []);
        setTotalPages(pageData.totalPages || 1);
        setTotalElements(pageData.totalElements || 0);
      }
    } catch {
      addToast('Lỗi khi tải danh mục thuốc', 'error');
    } finally {
      setLoading(false);
    }
  }, [page, pageSize, search, addToast]);

  useEffect(() => {
    fetchMedicines();
  }, [fetchMedicines]);

  const openAdd = () => {
    setEditMed(null);
    setForm(emptyForm);
    setErrors({});
    setModalOpen(true);
  };

  const openEdit = (m: Medicine) => {
    setEditMed(m);
    setForm({ name: m.name, unit: m.unit, quantity: m.quantity, price: m.price });
    setErrors({});
    setModalOpen(true);
  };

  const validate = () => {
    const nextErrors: Record<string, string> = {};
    if (!form.name.trim()) {
      nextErrors.name = 'Tên thuốc không được để trống';
    }
    if (!form.unit.trim()) {
      nextErrors.unit = 'Đơn vị tính không được để trống';
    }
    if (Number.isNaN(form.quantity) || form.quantity < 0) {
      nextErrors.quantity = 'Số lượng tồn kho không được âm';
    }
    if (Number.isNaN(form.price) || form.price <= 0) {
      nextErrors.price = 'Đơn giá thuốc phải lớn hơn 0';
    }
    setErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate()) return;
    setSaving(true);
    try {
      if (editMed) {
        await adminMedicineApi.update(editMed.id, form);
        addToast('Cập nhật thông tin thuốc thành công', 'success');
      } else {
        await adminMedicineApi.create(form);
        addToast('Thêm thuốc mới vào kho thành công', 'success');
      }
      setModalOpen(false);
      fetchMedicines();
    } catch (err: any) {
      addToast(err.response?.data?.message || 'Có lỗi xảy ra khi lưu thông tin thuốc', 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await adminMedicineApi.delete(deleteTarget.id);
      addToast('Đã xóa thuốc khỏi danh mục', 'success');
      setDeleteTarget(null);
      fetchMedicines();
    } catch (err: any) {
      addToast(err.response?.data?.message || 'Không thể xóa thuốc này', 'error');
    } finally {
      setDeleting(false);
    }
  };

  const fmtCurrency = (n: number) => {
    return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n);
  };

  return (
    <div className="p-7 max-w-[1280px] fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div className="flex justify-between items-start mb-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Quản lý kho thuốc</h1>
          <p className="text-sm text-gray-500 mt-1">Danh mục và số lượng tồn kho các loại thuốc của phòng khám</p>
        </div>
        <button
          id="add-medicine-btn"
          onClick={openAdd}
          className="flex items-center gap-1.5 px-4 py-2.5 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg transition-colors"
        >
          <Plus size={16} /> Thêm thuốc mới
        </button>
      </div>

      <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
        {/* Toolbar */}
        <div className="p-4 flex flex-wrap gap-3 border-b border-gray-100 justify-between items-center">
          <div className="relative flex items-center max-w-xs flex-1">
            <input
              id="medicine-search"
              className={`${inp} pr-10`}
              placeholder="Tìm tên thuốc..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
            />
            <Search size={16} className="absolute right-3 text-gray-400 pointer-events-none" />
          </div>
          <button
            onClick={fetchMedicines}
            className="p-2 border border-gray-200 rounded-lg hover:bg-gray-50 transition-colors text-gray-600"
            title="Làm mới dữ liệu"
          >
            <RefreshCw size={16} className={loading ? 'animate-spin' : ''} />
          </button>
        </div>

        {/* Table */}
        <div className="overflow-x-auto">
          {loading ? (
            <div className="flex justify-center py-16 text-blue-600">
              <Loader2 size={32} className="animate-spin" />
            </div>
          ) : medicines.length === 0 ? (
            <div className="flex flex-col items-center gap-3 py-16 text-gray-400">
              <Package size={44} className="opacity-30" />
              <p className="text-sm font-medium">Không tìm thấy loại thuốc nào trong kho</p>
            </div>
          ) : (
            <table className="w-full text-sm" id="medicines-table">
              <thead>
                <tr>
                  <th className={thCls}>Mã thuốc</th>
                  <th className={thCls}>Tên thuốc</th>
                  <th className={thCls}>Đơn vị tính</th>
                  <th className={thCls}>Đơn giá</th>
                  <th className={thCls}>Số lượng tồn</th>
                  <th className={thCls}>Trạng thái</th>
                  <th className={thCls}>Hành động</th>
                </tr>
              </thead>
              <tbody>
                {medicines.map((m) => (
                  <tr key={m.id} className="hover:bg-gray-50/60 transition-colors">
                    <td className={`${tdCls} font-mono font-semibold text-gray-500`}>#{m.id}</td>
                    <td className={`${tdCls} font-semibold text-gray-900`}>{m.name}</td>
                    <td className={tdCls}>
                      <span className="px-2 py-0.5 bg-gray-100 text-gray-600 rounded text-xs font-medium">{m.unit}</span>
                    </td>
                    <td className={`${tdCls} text-blue-700 font-semibold`}>{fmtCurrency(m.price)}</td>
                    <td className={tdCls}>
                      <span className={`font-semibold ${m.quantity <= 10 ? 'text-red-600' : 'text-gray-900'}`}>
                        {m.quantity}
                      </span>
                    </td>
                    <td className={tdCls}>
                      {m.quantity <= 0 ? (
                        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-red-50 text-red-700">
                          Hết hàng
                        </span>
                      ) : m.quantity <= 10 ? (
                        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-yellow-50 text-yellow-700">
                          Sắp hết
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-green-50 text-green-700">
                          Sẵn có
                        </span>
                      )}
                    </td>
                    <td className={tdCls}>
                      <div className="flex items-center gap-2">
                        <button
                          id={`edit-medicine-${m.id}`}
                          onClick={() => openEdit(m)}
                          className="p-1.5 rounded-lg text-blue-600 hover:bg-blue-50 transition-colors"
                          title="Sửa thông tin thuốc"
                        >
                          <Edit2 size={15} />
                        </button>
                        <button
                          id={`delete-medicine-${m.id}`}
                          onClick={() => setDeleteTarget(m)}
                          className="p-1.5 rounded-lg text-red-500 hover:bg-red-50 transition-colors"
                          title="Xóa thuốc"
                        >
                          <Trash2 size={15} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        <Pagination
          currentPage={page}
          totalPages={Math.max(totalPages, 1)}
          onPageChange={setPage}
          pageSize={pageSize}
          onPageSizeChange={setPageSize}
          totalElements={totalElements}
        />
      </div>

      {/* Add / Edit Modal */}
      <Modal isOpen={modalOpen} onClose={() => setModalOpen(false)} title={editMed ? 'Sửa thông tin thuốc' : 'Thêm thuốc mới vào kho'}>
        <form onSubmit={handleSave} className="space-y-4" id="medicine-form" noValidate>
          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Tên thuốc <span className="text-red-500">*</span></label>
            <input
              name="name"
              className={`${inp} ${errors.name ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`}
              placeholder="Ví dụ: Paracetamol 500mg, Nexium 40mg"
              value={form.name}
              onChange={(e) => {
                setForm(p => ({ ...p, name: e.target.value }));
                if (errors.name) setErrors(prev => ({ ...prev, name: '' }));
              }}
            />
            {errors.name && <p className="text-xs text-red-500 mt-1">{errors.name}</p>}
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Đơn vị tính <span className="text-red-500">*</span></label>
              <input
                name="unit"
                className={`${inp} ${errors.unit ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`}
                placeholder="Ví dụ: Viên, Gói, Vỉ, Chai"
                value={form.unit}
                onChange={(e) => {
                  setForm(p => ({ ...p, unit: e.target.value }));
                  if (errors.unit) setErrors(prev => ({ ...prev, unit: '' }));
                }}
              />
              {errors.unit && <p className="text-xs text-red-500 mt-1">{errors.unit}</p>}
            </div>

            <div>
              <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Đơn giá (VNĐ) <span className="text-red-500">*</span></label>
              <input
                name="price"
                type="number"
                min="0"
                className={`${inp} ${errors.price ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`}
                placeholder="Ví dụ: 15000"
                value={form.price || ''}
                onChange={(e) => {
                  setForm(p => ({ ...p, price: Number(e.target.value) }));
                  if (errors.price) setErrors(prev => ({ ...prev, price: '' }));
                }}
              />
              {errors.price && <p className="text-xs text-red-500 mt-1">{errors.price}</p>}
            </div>
          </div>

          <div>
            <label className="block text-[13px] font-medium text-gray-700 mb-1.5">Số lượng tồn kho <span className="text-red-500">*</span></label>
            <input
              name="quantity"
              type="number"
              min="0"
              className={`${inp} ${errors.quantity ? 'border-red-500 focus:border-red-600 focus:ring-red-100' : ''}`}
              placeholder="Ví dụ: 500"
              value={form.quantity || 0}
              onChange={(e) => {
                setForm(p => ({ ...p, quantity: Number(e.target.value) }));
                if (errors.quantity) setErrors(prev => ({ ...prev, quantity: '' }));
              }}
            />
            {errors.quantity && <p className="text-xs text-red-500 mt-1">{errors.quantity}</p>}
          </div>

          <div className="flex justify-end gap-3 pt-4 border-t border-gray-100">
            <button
              type="button"
              id="cancel-med-btn"
              onClick={() => setModalOpen(false)}
              className="px-4 py-2 border border-blue-600 text-blue-600 text-sm font-semibold rounded-lg hover:bg-blue-50 transition-colors"
            >
              Hủy
            </button>
            <button
              type="submit"
              id="save-med-btn"
              disabled={saving}
              className="flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg disabled:opacity-60"
            >
              {saving ? <><Loader2 size={15} className="animate-spin" /> Đang lưu...</> : 'Lưu'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Delete Confirm */}
      <Modal isOpen={!!deleteTarget} onClose={() => setDeleteTarget(null)} title="Xác nhận xóa thuốc" size="sm">
        <p className="text-gray-700">
          Bạn có chắc muốn xóa thuốc <strong className="text-gray-900">{deleteTarget?.name}</strong> khỏi danh mục? Hành động này không thể hoàn tác.
        </p>
        <div className="flex justify-end gap-3 pt-4 mt-4 border-t border-gray-100">
          <button
            id="cancel-delete-med-btn"
            onClick={() => setDeleteTarget(null)}
            className="px-4 py-2 border border-gray-200 text-gray-700 text-sm font-semibold rounded-lg hover:bg-gray-50"
          >
            Hủy
          </button>
          <button
            id="confirm-delete-med-btn"
            onClick={handleDelete}
            disabled={deleting}
            className="flex items-center gap-1.5 px-4 py-2 bg-red-500 hover:bg-red-600 text-white text-sm font-semibold rounded-lg disabled:opacity-60"
          >
            {deleting ? <><Loader2 size={15} className="animate-spin" /> Đang xóa...</> : 'Xóa'}
          </button>
        </div>
      </Modal>
    </div>
  );
};

export default MedicinesPage;
