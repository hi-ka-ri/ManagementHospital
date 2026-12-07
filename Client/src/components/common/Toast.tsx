import React from 'react';
import type { Toast as ToastType, ToastType as TType } from '../../hooks/useToast';
import { CheckCircle, XCircle, AlertTriangle, Info, X } from 'lucide-react';

interface ToastContainerProps {
  toasts: ToastType[];
  removeToast: (id: number) => void;
}

const icons: Record<TType, React.ReactNode> = {
  success: <CheckCircle size={18} />,
  error: <XCircle size={18} />,
  warning: <AlertTriangle size={18} />,
  info: <Info size={18} />,
};

const typeStyles: Record<TType, string> = {
  success: 'bg-green-50 text-green-800 border border-green-200',
  error: 'bg-red-50 text-red-800 border border-red-200',
  warning: 'bg-yellow-50 text-yellow-800 border border-yellow-200',
  info: 'bg-blue-50 text-blue-800 border border-blue-200',
};

const ToastContainer: React.FC<ToastContainerProps> = ({ toasts, removeToast }) => {
  return (
    <div className="fixed top-5 right-5 z-[500] flex flex-col gap-2.5 pointer-events-none">
      {toasts.map((t) => (
        <div
          key={t.id}
          className={`flex items-center gap-2.5 px-4 py-3 rounded-lg shadow-lg text-sm font-medium pointer-events-auto slide-in min-w-[280px] max-w-sm ${typeStyles[t.type]}`}
        >
          <span className="flex-shrink-0">{icons[t.type]}</span>
          <span className="flex-1">{t.message}</span>
          <button
            className="flex items-center opacity-60 hover:opacity-100 rounded p-0.5"
            onClick={() => removeToast(t.id)}
          >
            <X size={14} />
          </button>
        </div>
      ))}
    </div>
  );
};

export default ToastContainer;
