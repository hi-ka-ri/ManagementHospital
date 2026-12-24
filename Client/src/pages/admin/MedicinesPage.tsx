import React, { useState, useEffect, useCallback } from 'react';
import {
  Search, Plus, Edit2, Trash2, Loader2, Package, RefreshCw,
  AlertTriangle, Boxes, Building2, History, Flame
} from 'lucide-react';
import { adminMedicineApi, inventoryApi } from '../../services/api';
import type {
  InventoryAlerts, Medicine, MedicineBatch, StockTransaction, Supplier
} from '../../types';
import { useToast } from '../../hooks/useToast';
import ToastContainer from '../../components/common/Toast';
import Modal from '../../components/common/Modal';
import Pagination from '../../components/common/Pagination';
import { extractPageData } from '../../utils/apiResponse';

type TabKey = 'medicines' | 'batches' | 'suppliers' | 'transactions';

const emptyMedForm = { name: '', unit: 'Viên', quantity: 0, price: 0, minStock: 20 };
const emptyBatchForm = {
  medicineId: '',
  supplierId: '',
  batchNumber: '',
  manufactureDate: '',
  expiryDate: '',
  quantity: 50,
  unitCost: 0,
  note: '',
};
const emptySupplierForm = { name: '', phone: '', email: '', address: '', active: true };

const inp =
  'w-full px-3 py-2 border border-gray-200 rounded-lg text-sm text-gray-900 outline-none focus:border-blue-600 focus:ring-2 focus:ring-blue-100 transition-all placeholder:text-gray-400 bg-white';
const thCls = 'text-left px-4 py-3 text-xs font-semibold text-gray-500 uppercase tracking-wide bg-gray-50';
const tdCls = 'px-4 py-3 border-t border-gray-50 text-sm text-gray-700';

const fmtCurrency = (n: number) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n);

const MedicinesPage: React.FC = () => {
  const { toasts, addToast, removeToast } = useToast();
  const [activeTab, setActiveTab] = useState<TabKey>('medicines');

  // Medicines tab state
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [allMedicines, setAllMedicines] = useState<Medicine[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [pageSize, setPageSize] = useState(10);

  // Inventory FEFO state
  const [alerts, setAlerts] = useState<InventoryAlerts | null>(null);
  const [batches, setBatches] = useState<MedicineBatch[]>([]);
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [transactions, setTransactions] = useState<StockTransaction[]>([]);
  const [loadingInv, setLoadingInv] = useState(false);

  // Interactive filters for F08 tabs
  const [lowStockOnly, setLowStockOnly] = useState(false);
  const [batchMedicineFilter, setBatchMedicineFilter] = useState('');
  const [batchAlertFilter, setBatchAlertFilter] = useState<'ALL' | 'EXPIRED' | 'WARNING_30' | 'WARNING_60' | 'ACTIVE'>('ALL');
  const [txMedicineFilter, setTxMedicineFilter] = useState('');
  const [txTypeFilter, setTxTypeFilter] = useState('');

  // Medicine Modal
  const [modalOpen, setModalOpen] = useState(false);
  const [editMed, setEditMed] = useState<Medicine | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<Medicine | null>(null);
  const [form, setForm] = useState(emptyMedForm);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState(false);

  // Batch Import Modal & Dispose Modal
  const [batchModalOpen, setBatchModalOpen] = useState(false);
  const [batchForm, setBatchForm] = useState(emptyBatchForm);
  const [batchErrors, setBatchErrors] = useState<Record<string, string>>({});
  const [savingBatch, setSavingBatch] = useState(false);
  const [disposeTarget, setDisposeTarget] = useState<MedicineBatch | null>(null);
  const [disposeReason, setDisposeReason] = useState('');

  // Supplier Modal
  const [supplierModalOpen, setSupplierModalOpen] = useState(false);
  const [editSupplier, setEditSupplier] = useState<Supplier | null>(null);
  const [supplierForm, setSupplierForm] = useState(emptySupplierForm);
  const [supplierErrors, setSupplierErrors] = useState<Record<string, string>>({});
  const [savingSupplier, setSavingSupplier] = useState(false);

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

  const fetchInventoryData = useCallback(async () => {
    setLoadingInv(true);
    try {
      const [alertRes, batchRes, supRes, txRes, allMedRes] = await Promise.all([
        inventoryApi.getAlerts(),
        inventoryApi.getBatches(),
        inventoryApi.getSuppliers(),
        inventoryApi.getTransactions(),
        adminMedicineApi.getAll({ page: 0, size: 200 }),
      ]);
      setAlerts(alertRes.data?.data ?? alertRes.data ?? null);
      setBatches(batchRes.data?.data ?? batchRes.data ?? []);
      setSuppliers(supRes.data?.data ?? supRes.data ?? []);
      setTransactions(txRes.data?.data ?? txRes.data ?? []);
      const allPage = extractPageData<Medicine>(allMedRes);
      if (allPage) setAllMedicines(allPage.content || []);
    } catch {
      addToast('Không thể tải dữ liệu kho theo lô (FEFO)', 'error');
    } finally {
      setLoadingInv(false);
    }
  }, [addToast]);

  useEffect(() => {
    fetchMedicines();
  }, [fetchMedicines]);

  useEffect(() => {
    fetchInventoryData();
  }, [fetchInventoryData]);

  // Medicine handlers
  const openAddMed = () => {
    setEditMed(null);
    setForm(emptyMedForm);
    setErrors({});
    setModalOpen(true);
  };

  const openEditMed = (m: Medicine) => {
    setEditMed(m);
    setForm({ name: m.name, unit: m.unit, quantity: m.quantity, price: m.price, minStock: m.minStock ?? 20 });
    setErrors({});
    setModalOpen(true);
  };

  const handleSaveMed = async (e: React.FormEvent) => {
    e.preventDefault();
    const next: Record<string, string> = {};
    if (!form.name.trim()) next.name = 'Tên thuốc không được để trống';
    if (!form.unit.trim()) next.unit = 'Đơn vị tính không được để trống';
    if (Number.isNaN(form.quantity) || form.quantity < 0) next.quantity = 'Số lượng tồn kho không được âm';
    if (Number.isNaN(form.price) || form.price <= 0) next.price = 'Đơn giá thuốc phải lớn hơn 0';
    if (Number.isNaN(form.minStock) || form.minStock < 1) next.minStock = 'Ngưỡng tồn tối thiểu phải >= 1';
    setErrors(next);
    if (Object.keys(next).length > 0) return;

    setSaving(true);
    try {
      if (editMed) {
        await adminMedicineApi.update(editMed.id, form);
        addToast('Cập nhật thông tin thuốc thành công', 'success');
      } else {
        await adminMedicineApi.create(form);
        addToast('Thêm thuốc mới thành công', 'success');
      }
      setModalOpen(false);
      fetchMedicines();
      fetchInventoryData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Có lỗi khi lưu thuốc', 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteMed = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await adminMedicineApi.delete(deleteTarget.id);
      addToast('Đã xóa thuốc khỏi danh mục', 'success');
      setDeleteTarget(null);
      fetchMedicines();
      fetchInventoryData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Không thể xóa thuốc này (đang có lô hoặc đơn thuốc liên kết)', 'error');
    } finally {
      setDeleting(false);
    }
  };

  // Batch handlers
  const openImportBatch = () => {
    setBatchForm({
      ...emptyBatchForm,
      medicineId: allMedicines[0] ? String(allMedicines[0].id) : '',
      supplierId: suppliers[0] ? String(suppliers[0].id) : '',
    });
    setBatchErrors({});
    setBatchModalOpen(true);
  };

  const handleImportBatch = async (e: React.FormEvent) => {
    e.preventDefault();
    const errs: Record<string, string> = {};
    if (!batchForm.medicineId) errs.medicineId = 'Vui lòng chọn thuốc';
    if (!batchForm.batchNumber.trim()) errs.batchNumber = 'Vui lòng nhập số lô thuốc';
    if (!batchForm.manufactureDate) errs.manufactureDate = 'Vui lòng chọn ngày sản xuất';
    if (!batchForm.expiryDate) errs.expiryDate = 'Vui lòng chọn hạn sử dụng';
    if (batchForm.manufactureDate && batchForm.expiryDate && batchForm.expiryDate <= batchForm.manufactureDate) {
      errs.expiryDate = 'Hạn sử dụng phải lớn hơn ngày sản xuất';
    }
    if (!batchForm.quantity || batchForm.quantity <= 0) errs.quantity = 'Số lượng nhập phải lớn hơn 0';
    if (batchForm.unitCost < 0) errs.unitCost = 'Giá nhập không được âm';
    setBatchErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSavingBatch(true);
    try {
      await inventoryApi.importBatch({
        medicineId: Number(batchForm.medicineId),
        supplierId: batchForm.supplierId ? Number(batchForm.supplierId) : null,
        batchNumber: batchForm.batchNumber.trim(),
        manufactureDate: batchForm.manufactureDate,
        expiryDate: batchForm.expiryDate,
        quantity: Number(batchForm.quantity),
        unitCost: Number(batchForm.unitCost),
        note: batchForm.note.trim() || null,
      });
      addToast('Nhập lô thuốc vào kho thành công!', 'success');
      setBatchModalOpen(false);
      fetchMedicines();
      fetchInventoryData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Nhập lô thuốc thất bại', 'error');
    } finally {
      setSavingBatch(false);
    }
  };

  const handleDisposeBatch = async () => {
    if (!disposeTarget) return;
    try {
      await inventoryApi.disposeBatch(disposeTarget.id, disposeReason.trim() || 'Hủy lô hết hạn / hỏng');
      addToast(`Đã hủy lô ${disposeTarget.batchNumber} thành công`, 'success');
      setDisposeTarget(null);
      setDisposeReason('');
      fetchMedicines();
      fetchInventoryData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Hủy lô thuốc thất bại', 'error');
    }
  };

  // Supplier handlers
  const openAddSupplier = () => {
    setEditSupplier(null);
    setSupplierForm(emptySupplierForm);
    setSupplierErrors({});
    setSupplierModalOpen(true);
  };

  const openEditSupplier = (s: Supplier) => {
    setEditSupplier(s);
    setSupplierForm({
      name: s.name,
      phone: s.phone || '',
      email: s.email || '',
      address: s.address || '',
      active: s.active,
    });
    setSupplierErrors({});
    setSupplierModalOpen(true);
  };

  const handleSaveSupplier = async (e: React.FormEvent) => {
    e.preventDefault();
    const errs: Record<string, string> = {};
    if (!supplierForm.name.trim()) errs.name = 'Tên nhà cung cấp là bắt buộc';
    if (supplierForm.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(supplierForm.email)) {
      errs.email = 'Email không hợp lệ';
    }
    setSupplierErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSavingSupplier(true);
    try {
      if (editSupplier) {
        await inventoryApi.updateSupplier(editSupplier.id, supplierForm);
        addToast('Cập nhật nhà cung cấp thành công', 'success');
      } else {
        await inventoryApi.createSupplier(supplierForm);
        addToast('Thêm nhà cung cấp thành công', 'success');
      }
      setSupplierModalOpen(false);
      fetchInventoryData();
    } catch (err: unknown) {
      const apiErr = err as { response?: { data?: { message?: string } } };
      addToast(apiErr.response?.data?.message || 'Lưu nhà cung cấp thất bại', 'error');
    } finally {
      setSavingSupplier(false);
    }
  };

  const renderBatchAlertBadge = (b: MedicineBatch) => {
    if (b.status === 'DISPOSED') return <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-gray-100 text-gray-600">Đã hủy</span>;
    if (b.status === 'DEPLETED') return <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-slate-100 text-slate-600">Đã xuất hết</span>;
    if (b.expiryAlertLevel === 'EXPIRED') return <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-red-100 text-red-700">Quá hạn ({Math.abs(b.daysUntilExpiry)} ngày)</span>;
    if (b.expiryAlertLevel === 'WARNING_30') return <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-orange-100 text-orange-700">Sắp hết hạn ({b.daysUntilExpiry} ngày)</span>;
    if (b.expiryAlertLevel === 'WARNING_60') return <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-amber-100 text-amber-700">Cảnh báo 60 ngày ({b.daysUntilExpiry} ngày)</span>;
    return <span className="px-2 py-0.5 rounded-full text-xs font-semibold bg-emerald-50 text-emerald-700">Còn {b.daysUntilExpiry} ngày</span>;
  };

  const txTypeLabel: Record<string, { label: string; cls: string }> = {
    IMPORT: { label: 'Nhập lô', cls: 'bg-emerald-50 text-emerald-700' },
    EXPORT_PRESCRIPTION: { label: 'Xuất FEFO (Đơn thuốc)', cls: 'bg-blue-50 text-blue-700' },
    RETURN_PRESCRIPTION: { label: 'Hoàn kho', cls: 'bg-indigo-50 text-indigo-700' },
    DISPOSE: { label: 'Hủy lô', cls: 'bg-red-50 text-red-700' },
    ADJUST: { label: 'Điều chỉnh', cls: 'bg-gray-100 text-gray-700' },
  };

  return (
    <div className="p-6 sm:p-7 max-w-[1320px] space-y-6 fade-in">
      <ToastContainer toasts={toasts} removeToast={removeToast} />

      <div className="flex flex-wrap justify-between items-start gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Quản lý Kho thuốc theo Lô & FEFO</h1>
          <p className="text-sm text-gray-500 mt-1">
            Kiểm soát tồn kho theo lô (NSX/HSD), nhà cung cấp, xuất kho tự động ưu tiên lô cận hạn (FEFO) và cảnh báo sắp hết hạn.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={openImportBatch}
            className="flex items-center gap-1.5 px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-lg"
          >
            <Boxes size={16} /> Nhập lô thuốc
          </button>
          <button
            type="button"
            id="add-medicine-btn"
            onClick={openAddMed}
            className="flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold rounded-lg"
          >
            <Plus size={16} /> Thêm thuốc mới
          </button>
        </div>
      </div>

      {/* Alert Summary Banner Cards (clickable quick-filters) */}
      {alerts && (
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          <button
            type="button"
            onClick={() => { setActiveTab('batches'); setBatchAlertFilter('EXPIRED'); }}
            className="text-left bg-white rounded-xl border border-red-200 hover:border-red-400 hover:shadow-sm p-4 transition-all"
          >
            <div className="text-xs font-semibold text-red-600 flex items-center gap-1.5"><Flame size={14} /> Lô đã quá hạn</div>
            <div className="text-2xl font-extrabold text-red-700 mt-1">{alerts.expiredCount}</div>
            <div className="text-[11px] text-gray-500">Bấm để lọc & hủy lô quá hạn</div>
          </button>
          <button
            type="button"
            onClick={() => { setActiveTab('batches'); setBatchAlertFilter('WARNING_30'); }}
            className="text-left bg-white rounded-xl border border-orange-200 hover:border-orange-400 hover:shadow-sm p-4 transition-all"
          >
            <div className="text-xs font-semibold text-orange-600 flex items-center gap-1.5"><AlertTriangle size={14} /> Sắp hết hạn ≤ 30 ngày</div>
            <div className="text-2xl font-extrabold text-orange-700 mt-1">{alerts.expiring30DaysCount}</div>
            <div className="text-[11px] text-gray-500">Ưu tiên xuất trước theo FEFO</div>
          </button>
          <button
            type="button"
            onClick={() => { setActiveTab('batches'); setBatchAlertFilter('WARNING_60'); }}
            className="text-left bg-white rounded-xl border border-amber-200 hover:border-amber-400 hover:shadow-sm p-4 transition-all"
          >
            <div className="text-xs font-semibold text-amber-600 flex items-center gap-1.5"><AlertTriangle size={14} /> Sắp hết hạn 31–60 ngày</div>
            <div className="text-2xl font-extrabold text-amber-700 mt-1">{alerts.expiring60DaysCount}</div>
            <div className="text-[11px] text-gray-500">Theo dõi kế hoạch xả kho</div>
          </button>
          <button
            type="button"
            onClick={() => { setActiveTab('medicines'); setLowStockOnly(true); }}
            className="text-left bg-white rounded-xl border border-blue-200 hover:border-blue-400 hover:shadow-sm p-4 transition-all"
          >
            <div className="text-xs font-semibold text-blue-600 flex items-center gap-1.5"><Package size={14} /> Dưới tồn tối thiểu</div>
            <div className="text-2xl font-extrabold text-blue-700 mt-1">{alerts.lowStockCount}</div>
            <div className="text-[11px] text-gray-500">Bấm để lọc thuốc cần nhập thêm</div>
          </button>
        </div>
      )}

      {/* Navigation Tabs */}
      <div className="flex flex-wrap gap-2 border-b border-gray-200 pb-2">
        {[
          { key: 'medicines', label: 'Danh mục thuốc', icon: <Package size={15} /> },
          { key: 'batches', label: `Lô thuốc FEFO (${batches.length})`, icon: <Boxes size={15} /> },
          { key: 'suppliers', label: `Nhà cung cấp (${suppliers.length})`, icon: <Building2 size={15} /> },
          { key: 'transactions', label: `Lịch sử Nhập–Xuất–Hủy (${transactions.length})`, icon: <History size={15} /> },
        ].map((t) => (
          <button
            key={t.key}
            type="button"
            onClick={() => setActiveTab(t.key as TabKey)}
            className={`inline-flex items-center gap-1.5 px-4 py-2 rounded-lg text-sm font-semibold transition-colors ${
              activeTab === t.key
                ? 'bg-blue-600 text-white'
                : 'bg-white text-gray-600 border border-gray-200 hover:bg-gray-50'
            }`}
          >
            {t.icon} {t.label}
          </button>
        ))}
      </div>

      {/* TAB 1: MEDICINES */}
      {activeTab === 'medicines' && (
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="p-4 flex flex-wrap gap-3 border-b border-gray-100 justify-between items-center">
            <div className="flex flex-wrap items-center gap-3 flex-1">
              <div className="relative flex items-center max-w-xs flex-1 min-w-[200px]">
                <input
                  id="medicine-search"
                  className={`${inp} pr-10`}
                  placeholder="Tìm tên thuốc..."
                  value={search}
                  onChange={(e) => { setSearch(e.target.value); setPage(0); }}
                />
                <Search size={16} className="absolute right-3 text-gray-400 pointer-events-none" />
              </div>
              <label className="inline-flex items-center gap-2 text-xs font-semibold text-gray-700 cursor-pointer bg-slate-50 px-3 py-2 rounded-lg border border-gray-200">
                <input
                  type="checkbox"
                  checked={lowStockOnly}
                  onChange={(e) => setLowStockOnly(e.target.checked)}
                />
                Chỉ hiển thị dưới tồn tối thiểu
              </label>
            </div>
            <button
              onClick={() => { fetchMedicines(); fetchInventoryData(); }}
              className="p-2 border border-gray-200 rounded-lg hover:bg-gray-50 text-gray-600"
              title="Làm mới"
            >
              <RefreshCw size={16} className={loading ? 'animate-spin' : ''} />
            </button>
          </div>

          <div className="overflow-x-auto">
            {loading ? (
              <div className="flex justify-center py-16 text-blue-600"><Loader2 size={32} className="animate-spin" /></div>
            ) : medicines.length === 0 ? (
              <div className="flex flex-col items-center gap-3 py-16 text-gray-400">
                <Package size={44} className="opacity-30" />
                <p className="text-sm font-medium">Không tìm thấy loại thuốc nào</p>
              </div>
            ) : (
              <table className="w-full text-sm" id="medicines-table">
                <thead>
                  <tr>
                    <th className={thCls}>Mã</th>
                    <th className={thCls}>Tên thuốc</th>
                    <th className={thCls}>ĐVT</th>
                    <th className={thCls}>Đơn giá bán</th>
                    <th className={thCls}>Tồn khả dụng</th>
                    <th className={thCls}>Tồn tối thiểu</th>
                    <th className={thCls}>Trạng thái</th>
                    <th className={thCls}>Hành động</th>
                  </tr>
                </thead>
                <tbody>
                  {(lowStockOnly ? medicines.filter((m) => m.quantity <= (m.minStock ?? 20)) : medicines).map((m) => {
                    const min = m.minStock ?? 20;
                    return (
                      <tr key={m.id} className="hover:bg-gray-50/60">
                        <td className={`${tdCls} font-mono font-semibold text-gray-500`}>#{m.id}</td>
                        <td className={`${tdCls} font-semibold text-gray-900`}>{m.name}</td>
                        <td className={tdCls}><span className="px-2 py-0.5 bg-gray-100 text-gray-600 rounded text-xs font-medium">{m.unit}</span></td>
                        <td className={`${tdCls} text-blue-700 font-semibold`}>{fmtCurrency(m.price)}</td>
                        <td className={tdCls}><span className={`font-bold ${m.quantity <= min ? 'text-red-600' : 'text-gray-900'}`}>{m.quantity}</span></td>
                        <td className={`${tdCls} text-gray-500`}>{min}</td>
                        <td className={tdCls}>
                          {m.quantity <= 0 ? (
                            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-red-50 text-red-700">Hết hàng</span>
                          ) : m.quantity <= min ? (
                            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-yellow-50 text-yellow-700">Dưới tồn tối thiểu</span>
                          ) : (
                            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-green-50 text-green-700">An toàn</span>
                          )}
                        </td>
                        <td className={tdCls}>
                          <div className="flex items-center gap-2">
                            <button onClick={() => openEditMed(m)} className="p-1.5 rounded-lg text-blue-600 hover:bg-blue-50" title="Sửa"><Edit2 size={15} /></button>
                            <button onClick={() => setDeleteTarget(m)} className="p-1.5 rounded-lg text-red-500 hover:bg-red-50" title="Xóa"><Trash2 size={15} /></button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            )}
          </div>

          <div className="p-4 border-t border-gray-100">
            <Pagination
              currentPage={page}
              totalPages={totalPages}
              totalElements={totalElements}
              pageSize={pageSize}
              onPageChange={setPage}
              onPageSizeChange={(s) => { setPageSize(s); setPage(0); }}
            />
          </div>
        </div>
      )}

      {/* TAB 2: BATCHES (FEFO) */}
      {activeTab === 'batches' && (() => {
        const filteredBatches = batches.filter((b) => {
          if (batchMedicineFilter && String(b.medicineId) !== batchMedicineFilter) return false;
          if (batchAlertFilter === 'EXPIRED') return b.expiryAlertLevel === 'EXPIRED' && b.quantityRemaining > 0 && b.status !== 'DISPOSED';
          if (batchAlertFilter === 'WARNING_30') return b.expiryAlertLevel === 'WARNING_30' && b.quantityRemaining > 0;
          if (batchAlertFilter === 'WARNING_60') return b.expiryAlertLevel === 'WARNING_60' && b.quantityRemaining > 0;
          if (batchAlertFilter === 'ACTIVE') return b.status === 'ACTIVE' && b.quantityRemaining > 0;
          return true;
        });
        return (
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="p-4 border-b border-gray-100 flex flex-wrap gap-3 items-center justify-between">
            <div className="flex flex-wrap gap-3 items-center">
              <select
                className="px-3 py-2 border border-gray-200 rounded-lg text-xs font-medium bg-white"
                value={batchMedicineFilter}
                onChange={(e) => setBatchMedicineFilter(e.target.value)}
              >
                <option value="">Tất cả loại thuốc</option>
                {allMedicines.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
              </select>
              <select
                className="px-3 py-2 border border-gray-200 rounded-lg text-xs font-medium bg-white"
                value={batchAlertFilter}
                onChange={(e) => setBatchAlertFilter(e.target.value as 'ALL' | 'EXPIRED' | 'WARNING_30' | 'WARNING_60' | 'ACTIVE')}
              >
                <option value="ALL">Tất cả trạng thái HSD</option>
                <option value="ACTIVE">Đang hoạt động (Còn hạn)</option>
                <option value="EXPIRED">Lô đã quá hạn</option>
                <option value="WARNING_30">Sắp hết hạn ≤ 30 ngày</option>
                <option value="WARNING_60">Sắp hết hạn 31–60 ngày</option>
              </select>
            </div>
            <span className="text-xs text-gray-500 font-medium">Hiển thị {filteredBatches.length} / {batches.length} lô (sắp theo HSD tăng dần — FEFO)</span>
          </div>
          {loadingInv ? (
            <div className="flex justify-center py-16 text-blue-600"><Loader2 size={28} className="animate-spin" /></div>
          ) : filteredBatches.length === 0 ? (
            <div className="py-16 text-center text-sm text-gray-400">Không có lô thuốc nào phù hợp bộ lọc.</div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr>
                    <th className={thCls}>Số lô</th>
                    <th className={thCls}>Tên thuốc</th>
                    <th className={thCls}>Nhà cung cấp</th>
                    <th className={thCls}>NSX / HSD</th>
                    <th className={thCls}>Tồn lô / Nhập</th>
                    <th className={thCls}>Giá nhập</th>
                    <th className={thCls}>Cảnh báo HSD</th>
                    <th className={thCls}>Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredBatches.map((b) => (
                    <tr key={b.id} className="hover:bg-gray-50/60">
                      <td className={`${tdCls} font-mono font-bold text-blue-700`}>{b.batchNumber}</td>
                      <td className={`${tdCls} font-semibold text-gray-900`}>{b.medicineName}</td>
                      <td className={`${tdCls} text-xs text-gray-600`}>{b.supplierName || '—'}</td>
                      <td className={`${tdCls} text-xs`}>
                        <div>NSX: {new Date(b.manufactureDate).toLocaleDateString('vi-VN')}</div>
                        <div className="font-semibold text-gray-900">HSD: {new Date(b.expiryDate).toLocaleDateString('vi-VN')}</div>
                      </td>
                      <td className={`${tdCls} font-semibold`}>{b.quantityRemaining} / {b.quantityInitial} {b.medicineUnit}</td>
                      <td className={tdCls}>{fmtCurrency(b.unitCost)}</td>
                      <td className={tdCls}>{renderBatchAlertBadge(b)}</td>
                      <td className={tdCls}>
                        {b.quantityRemaining > 0 && b.status !== 'DISPOSED' && (
                          <button
                            type="button"
                            onClick={() => { setDisposeTarget(b); setDisposeReason(''); }}
                            className="px-2.5 py-1 bg-red-50 hover:bg-red-100 text-red-700 text-xs font-semibold rounded-lg"
                          >
                            Hủy lô
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
        );
      })()}

      {/* TAB 3: SUPPLIERS */}
      {activeTab === 'suppliers' && (
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="p-4 border-b border-gray-100 flex justify-between items-center">
            <h2 className="text-sm font-bold text-gray-900">Danh sách Nhà cung cấp dược phẩm</h2>
            <button
              type="button"
              onClick={openAddSupplier}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold rounded-lg"
            >
              <Plus size={14} /> Thêm nhà cung cấp
            </button>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr>
                  <th className={thCls}>Tên nhà cung cấp</th>
                  <th className={thCls}>Điện thoại</th>
                  <th className={thCls}>Email</th>
                  <th className={thCls}>Địa chỉ</th>
                  <th className={thCls}>Trạng thái</th>
                  <th className={thCls}>Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {suppliers.map((s) => (
                  <tr key={s.id} className="hover:bg-gray-50/60">
                    <td className={`${tdCls} font-semibold text-gray-900`}>{s.name}</td>
                    <td className={tdCls}>{s.phone || '—'}</td>
                    <td className={tdCls}>{s.email || '—'}</td>
                    <td className={`${tdCls} text-xs text-gray-600`}>{s.address || '—'}</td>
                    <td className={tdCls}>
                      <span className={`px-2 py-0.5 rounded-full text-xs font-semibold ${s.active ? 'bg-emerald-50 text-emerald-700' : 'bg-gray-100 text-gray-500'}`}>
                        {s.active ? 'Đang hợp tác' : 'Ngưng'}
                      </span>
                    </td>
                    <td className={tdCls}>
                      <button onClick={() => openEditSupplier(s)} className="p-1.5 text-blue-600 hover:bg-blue-50 rounded-lg"><Edit2 size={15} /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* TAB 4: STOCK TRANSACTIONS */}
      {activeTab === 'transactions' && (() => {
        const filteredTx = transactions.filter((tx) => {
          if (txMedicineFilter && String(tx.medicineId) !== txMedicineFilter) return false;
          if (txTypeFilter && tx.transactionType !== txTypeFilter) return false;
          return true;
        });
        return (
        <div className="bg-white rounded-xl border border-gray-100 shadow-sm overflow-hidden">
          <div className="p-4 border-b border-gray-100 flex flex-wrap gap-3 items-center justify-between">
            <div className="flex flex-wrap gap-3 items-center">
              <select
                className="px-3 py-2 border border-gray-200 rounded-lg text-xs font-medium bg-white"
                value={txMedicineFilter}
                onChange={(e) => setTxMedicineFilter(e.target.value)}
              >
                <option value="">Tất cả loại thuốc</option>
                {allMedicines.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
              </select>
              <select
                className="px-3 py-2 border border-gray-200 rounded-lg text-xs font-medium bg-white"
                value={txTypeFilter}
                onChange={(e) => setTxTypeFilter(e.target.value)}
              >
                <option value="">Tất cả loại giao dịch</option>
                <option value="IMPORT">Nhập lô</option>
                <option value="EXPORT_PRESCRIPTION">Xuất FEFO (Đơn thuốc)</option>
                <option value="RETURN_PRESCRIPTION">Hoàn kho</option>
                <option value="DISPOSE">Hủy lô</option>
              </select>
            </div>
            <span className="text-xs text-gray-500 font-medium">{filteredTx.length} giao dịch</span>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr>
                  <th className={thCls}>Thời gian</th>
                  <th className={thCls}>Loại giao dịch</th>
                  <th className={thCls}>Thuốc / Số lô</th>
                  <th className={thCls}>Số lượng</th>
                  <th className={thCls}>Người thực hiện</th>
                  <th className={thCls}>Ghi chú</th>
                </tr>
              </thead>
              <tbody>
                {filteredTx.length === 0 ? (
                  <tr><td colSpan={6} className="py-12 text-center text-sm text-gray-400">Không có giao dịch nhập–xuất–hủy nào phù hợp.</td></tr>
                ) : filteredTx.map((tx) => {
                  const meta = txTypeLabel[tx.transactionType] || { label: tx.transactionType, cls: 'bg-gray-100 text-gray-700' };
                  return (
                    <tr key={tx.id} className="hover:bg-gray-50/60">
                      <td className={`${tdCls} text-xs whitespace-nowrap`}>
                        {new Date(tx.createdAt).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' })}
                      </td>
                      <td className={tdCls}><span className={`px-2 py-0.5 rounded-full text-xs font-semibold ${meta.cls}`}>{meta.label}</span></td>
                      <td className={tdCls}>
                        <div className="font-semibold text-gray-900">{tx.medicineName}</div>
                        {tx.batchNumber && <div className="text-xs font-mono text-gray-500">Lô: {tx.batchNumber}</div>}
                      </td>
                      <td className={`${tdCls} font-bold`}>{tx.quantity} {tx.medicineUnit}</td>
                      <td className={`${tdCls} text-xs`}>{tx.performedBy || 'system'}</td>
                      <td className={`${tdCls} text-xs text-gray-600`}>{tx.note || '—'}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
        );
      })()}

      {/* MODAL: ADD / EDIT MEDICINE */}
      <Modal isOpen={modalOpen} onClose={() => setModalOpen(false)} title={editMed ? 'Cập nhật thuốc' : 'Thêm thuốc mới'}>
        <form onSubmit={handleSaveMed} noValidate className="space-y-4">
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Tên thuốc *</label>
            <input className={`${inp} ${errors.name ? 'border-red-500' : ''}`} value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            {errors.name && <p className="text-xs text-red-500 mt-1">{errors.name}</p>}
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Đơn vị tính *</label>
              <input className={`${inp} ${errors.unit ? 'border-red-500' : ''}`} value={form.unit} onChange={(e) => setForm({ ...form, unit: e.target.value })} />
              {errors.unit && <p className="text-xs text-red-500 mt-1">{errors.unit}</p>}
            </div>
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Đơn giá bán (VNĐ) *</label>
              <input type="number" className={`${inp} ${errors.price ? 'border-red-500' : ''}`} value={form.price} onChange={(e) => setForm({ ...form, price: Number(e.target.value) })} />
              {errors.price && <p className="text-xs text-red-500 mt-1">{errors.price}</p>}
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Tồn kho hiện tại</label>
              <input type="number" className={`${inp} ${errors.quantity ? 'border-red-500' : ''}`} value={form.quantity} onChange={(e) => setForm({ ...form, quantity: Number(e.target.value) })} />
              {errors.quantity && <p className="text-xs text-red-500 mt-1">{errors.quantity}</p>}
            </div>
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Ngưỡng tồn tối thiểu *</label>
              <input type="number" className={`${inp} ${errors.minStock ? 'border-red-500' : ''}`} value={form.minStock} onChange={(e) => setForm({ ...form, minStock: Number(e.target.value) })} />
              {errors.minStock && <p className="text-xs text-red-500 mt-1">{errors.minStock}</p>}
            </div>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalOpen(false)} className="px-4 py-2 border border-gray-200 rounded-lg text-sm font-medium text-gray-600">Hủy</button>
            <button type="submit" disabled={saving} className="px-5 py-2 bg-blue-600 text-white rounded-lg text-sm font-semibold disabled:opacity-60">
              {saving ? 'Đang lưu...' : 'Lưu'}
            </button>
          </div>
        </form>
      </Modal>

      {/* MODAL: IMPORT BATCH */}
      <Modal isOpen={batchModalOpen} onClose={() => setBatchModalOpen(false)} title="Nhập lô thuốc mới vào kho (FEFO)">
        <form onSubmit={handleImportBatch} noValidate className="space-y-3.5">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Thuốc *</label>
              <select className={`${inp} ${batchErrors.medicineId ? 'border-red-500' : ''}`} value={batchForm.medicineId} onChange={(e) => setBatchForm({ ...batchForm, medicineId: e.target.value })}>
                <option value="">-- Chọn thuốc --</option>
                {allMedicines.map((m) => <option key={m.id} value={m.id}>{m.name} ({m.unit})</option>)}
              </select>
              {batchErrors.medicineId && <p className="text-xs text-red-500 mt-1">{batchErrors.medicineId}</p>}
            </div>
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Nhà cung cấp</label>
              <select className={inp} value={batchForm.supplierId} onChange={(e) => setBatchForm({ ...batchForm, supplierId: e.target.value })}>
                <option value="">-- Không chọn --</option>
                {suppliers.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
              </select>
            </div>
          </div>
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Số lô (Batch Number) *</label>
            <input className={`${inp} ${batchErrors.batchNumber ? 'border-red-500' : ''}`} placeholder="VD: LOT-2026-01A" value={batchForm.batchNumber} onChange={(e) => setBatchForm({ ...batchForm, batchNumber: e.target.value })} />
            {batchErrors.batchNumber && <p className="text-xs text-red-500 mt-1">{batchErrors.batchNumber}</p>}
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Ngày sản xuất *</label>
              <input type="date" className={`${inp} ${batchErrors.manufactureDate ? 'border-red-500' : ''}`} value={batchForm.manufactureDate} onChange={(e) => setBatchForm({ ...batchForm, manufactureDate: e.target.value })} />
              {batchErrors.manufactureDate && <p className="text-xs text-red-500 mt-1">{batchErrors.manufactureDate}</p>}
            </div>
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Hạn sử dụng *</label>
              <input type="date" className={`${inp} ${batchErrors.expiryDate ? 'border-red-500' : ''}`} value={batchForm.expiryDate} onChange={(e) => setBatchForm({ ...batchForm, expiryDate: e.target.value })} />
              {batchErrors.expiryDate && <p className="text-xs text-red-500 mt-1">{batchErrors.expiryDate}</p>}
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Số lượng nhập *</label>
              <input type="number" className={`${inp} ${batchErrors.quantity ? 'border-red-500' : ''}`} value={batchForm.quantity} onChange={(e) => setBatchForm({ ...batchForm, quantity: Number(e.target.value) })} />
              {batchErrors.quantity && <p className="text-xs text-red-500 mt-1">{batchErrors.quantity}</p>}
            </div>
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Giá nhập / ĐVT (VNĐ) *</label>
              <input type="number" className={`${inp} ${batchErrors.unitCost ? 'border-red-500' : ''}`} value={batchForm.unitCost} onChange={(e) => setBatchForm({ ...batchForm, unitCost: Number(e.target.value) })} />
              {batchErrors.unitCost && <p className="text-xs text-red-500 mt-1">{batchErrors.unitCost}</p>}
            </div>
          </div>
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Ghi chú nhập kho</label>
            <input className={inp} placeholder="Số hóa đơn nhập, tình trạng bảo quản..." value={batchForm.note} onChange={(e) => setBatchForm({ ...batchForm, note: e.target.value })} />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setBatchModalOpen(false)} className="px-4 py-2 border border-gray-200 rounded-lg text-sm">Hủy</button>
            <button type="submit" disabled={savingBatch} className="px-5 py-2 bg-emerald-600 text-white rounded-lg text-sm font-semibold disabled:opacity-60">
              {savingBatch ? 'Đang nhập...' : 'Xác nhận nhập lô'}
            </button>
          </div>
        </form>
      </Modal>

      {/* MODAL: DISPOSE BATCH */}
      <Modal isOpen={!!disposeTarget} onClose={() => setDisposeTarget(null)} title="Xác nhận Hủy lô thuốc" size="sm">
        {disposeTarget && (
          <div className="space-y-4">
            <p className="text-sm text-gray-700">
              Bạn chắc chắn muốn hủy <strong>{disposeTarget.quantityRemaining} {disposeTarget.medicineUnit}</strong> của thuốc{' '}
              <strong>{disposeTarget.medicineName}</strong> (Lô <code>{disposeTarget.batchNumber}</code>, HSD: {new Date(disposeTarget.expiryDate).toLocaleDateString('vi-VN')})?
            </p>
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Lý do hủy lô</label>
              <input className={inp} placeholder="VD: Quá hạn sử dụng / hư hỏng bao bì" value={disposeReason} onChange={(e) => setDisposeReason(e.target.value)} />
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setDisposeTarget(null)} className="px-4 py-2 border border-gray-200 rounded-lg text-sm">Hủy</button>
              <button type="button" onClick={handleDisposeBatch} className="px-4 py-2 bg-red-600 text-white rounded-lg text-sm font-semibold">Xác nhận hủy lô</button>
            </div>
          </div>
        )}
      </Modal>

      {/* MODAL: ADD / EDIT SUPPLIER */}
      <Modal isOpen={supplierModalOpen} onClose={() => setSupplierModalOpen(false)} title={editSupplier ? 'Cập nhật nhà cung cấp' : 'Thêm nhà cung cấp mới'}>
        <form onSubmit={handleSaveSupplier} noValidate className="space-y-3.5">
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Tên nhà cung cấp *</label>
            <input className={`${inp} ${supplierErrors.name ? 'border-red-500' : ''}`} value={supplierForm.name} onChange={(e) => setSupplierForm({ ...supplierForm, name: e.target.value })} />
            {supplierErrors.name && <p className="text-xs text-red-500 mt-1">{supplierErrors.name}</p>}
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Số điện thoại</label>
              <input className={inp} value={supplierForm.phone} onChange={(e) => setSupplierForm({ ...supplierForm, phone: e.target.value })} />
            </div>
            <div>
              <label className="block text-xs font-semibold text-gray-700 mb-1">Email</label>
              <input className={`${inp} ${supplierErrors.email ? 'border-red-500' : ''}`} value={supplierForm.email} onChange={(e) => setSupplierForm({ ...supplierForm, email: e.target.value })} />
              {supplierErrors.email && <p className="text-xs text-red-500 mt-1">{supplierErrors.email}</p>}
            </div>
          </div>
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Địa chỉ</label>
            <input className={inp} value={supplierForm.address} onChange={(e) => setSupplierForm({ ...supplierForm, address: e.target.value })} />
          </div>
          <label className="inline-flex items-center gap-2 text-sm text-gray-700 cursor-pointer">
            <input type="checkbox" checked={supplierForm.active} onChange={(e) => setSupplierForm({ ...supplierForm, active: e.target.checked })} />
            Đang hợp tác
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setSupplierModalOpen(false)} className="px-4 py-2 border border-gray-200 rounded-lg text-sm">Hủy</button>
            <button type="submit" disabled={savingSupplier} className="px-5 py-2 bg-blue-600 text-white rounded-lg text-sm font-semibold disabled:opacity-60">
              {savingSupplier ? 'Đang lưu...' : 'Lưu nhà cung cấp'}
            </button>
          </div>
        </form>
      </Modal>

      {/* MODAL: DELETE MEDICINE */}
      <Modal isOpen={!!deleteTarget} onClose={() => setDeleteTarget(null)} title="Xác nhận xóa thuốc" size="sm">
        <div className="space-y-4">
          <p className="text-sm text-gray-600">
            Bạn có chắc chắn muốn xóa thuốc <strong>{deleteTarget?.name}</strong> khỏi danh mục?
          </p>
          <div className="flex justify-end gap-2">
            <button onClick={() => setDeleteTarget(null)} className="px-4 py-2 border border-gray-200 rounded-lg text-sm">Hủy</button>
            <button onClick={handleDeleteMed} disabled={deleting} className="px-4 py-2 bg-red-600 text-white rounded-lg text-sm font-semibold disabled:opacity-60">
              {deleting ? 'Đang xóa...' : 'Xóa thuốc'}
            </button>
          </div>
        </div>
      </Modal>
    </div>
  );
};

export default MedicinesPage;
