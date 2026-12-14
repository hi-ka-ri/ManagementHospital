import React from 'react';
import type { AppointmentStatus } from '../../types';

interface BadgeProps {
  status: AppointmentStatus | string;
  label?: string;
}

const statusConfig: Record<string, { label: string; className: string }> = {
  PENDING:           { label: 'Chờ duyệt',             className: 'bg-yellow-100 text-yellow-800' },
  APPROVED:          { label: 'Đã duyệt',              className: 'bg-blue-100 text-blue-800' },
  COMPLETED:         { label: 'Đã có kết quả khám',    className: 'bg-green-100 text-green-800' },
  REJECTED:          { label: 'Từ chối',               className: 'bg-red-100 text-red-800' },
  CANCELLED:         { label: 'Đã hủy',                className: 'bg-red-100 text-red-800' },
  PENDING_PAYMENT:   { label: 'Chờ thanh toán QR',     className: 'bg-amber-100 text-amber-800' },
  PENDING_COUNTER:   { label: 'Chờ thu tiền tại quầy', className: 'bg-orange-100 text-orange-800' },
  CONFIRMED:         { label: 'Đã xác nhận',           className: 'bg-emerald-100 text-emerald-800' },
  IN_EXAMINATION:    { label: 'Đang khám',             className: 'bg-indigo-100 text-indigo-800' },
  EXPIRED_CANCELLED: { label: 'Hết hạn thanh toán',    className: 'bg-gray-200 text-gray-700' },
  UNPAID:            { label: 'Chưa thanh toán',       className: 'bg-amber-100 text-amber-800' },
  PAID:              { label: 'Đã thanh toán',         className: 'bg-green-100 text-green-800' },
  ADMIN:             { label: 'Admin',                 className: 'bg-blue-100 text-blue-800' },
  DOCTOR:            { label: 'Bác sĩ',                className: 'bg-indigo-100 text-indigo-800' },
  PATIENT:           { label: 'Bệnh nhân',             className: 'bg-green-100 text-green-800' },
  RECEPTIONIST:      { label: 'Lễ tân / Thu ngân',     className: 'bg-purple-100 text-purple-800' },
  PHARMACIST:        { label: 'Dược sĩ',               className: 'bg-teal-100 text-teal-800' },
};

const Badge: React.FC<BadgeProps> = ({ status, label }) => {
  const config = statusConfig[status] ?? { label: label || status, className: 'bg-gray-100 text-gray-700' };
  return (
    <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold whitespace-nowrap ${config.className}`}>
      {label || config.label}
    </span>
  );
};

export default Badge;
