import React from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';

interface PaginationProps {
  currentPage: number;
  totalPages: number;
  onPageChange: (page: number) => void;
  pageSize?: number;
  onPageSizeChange?: (size: number) => void;
  totalElements?: number;
}

const PAGE_SIZE_OPTIONS = [10, 20, 50];

const Pagination: React.FC<PaginationProps> = ({
  currentPage, totalPages, onPageChange,
  pageSize = 10, onPageSizeChange, totalElements,
}) => {
  const pages = Array.from({ length: Math.min(totalPages, 5) }, (_, i) => {
    let start = Math.max(0, currentPage - 2);
    if (start + 5 > totalPages) start = Math.max(0, totalPages - 5);
    return start + i;
  }).filter((p) => p < totalPages);

  const btnBase = 'min-w-[32px] h-8 px-2 border border-gray-200 bg-white rounded-lg text-sm text-gray-700 flex items-center justify-center transition-colors';
  const btnHover = 'hover:border-blue-600 hover:text-blue-600 hover:bg-blue-50';
  const btnDisabled = 'disabled:opacity-40 disabled:cursor-not-allowed';

  return (
    <div className="flex justify-between items-center px-5 py-3.5 border-t border-gray-100 text-sm text-gray-500">
      <div className="flex items-center gap-3">
        {totalElements !== undefined && (
          <span>Tổng <span className="font-semibold text-gray-700">{totalElements}</span> bản ghi</span>
        )}
        {onPageSizeChange && (
          <select
            className="px-2 py-1 border border-gray-200 rounded-lg text-xs bg-white text-gray-700"
            value={pageSize}
            onChange={(e) => onPageSizeChange(Number(e.target.value))}
          >
            {PAGE_SIZE_OPTIONS.map((s) => (
              <option key={s} value={s}>{s} / trang</option>
            ))}
          </select>
        )}
      </div>
      <div className="flex gap-1">
        <button
          className={`${btnBase} ${btnHover} ${btnDisabled}`}
          disabled={currentPage === 0}
          onClick={() => onPageChange(currentPage - 1)}
          aria-label="Trang trước"
        >
          <ChevronLeft size={16} />
        </button>
        {pages.map((p) => (
          <button
            key={p}
            className={`${btnBase} ${btnHover} ${p === currentPage ? '!bg-blue-600 !border-blue-600 !text-white' : ''}`}
            onClick={() => onPageChange(p)}
          >
            {p + 1}
          </button>
        ))}
        <button
          className={`${btnBase} ${btnHover} ${btnDisabled}`}
          disabled={currentPage >= totalPages - 1}
          onClick={() => onPageChange(currentPage + 1)}
          aria-label="Trang tiếp"
        >
          <ChevronRight size={16} />
        </button>
      </div>
    </div>
  );
};

export default Pagination;
