import React from 'react';
import type { LucideIcon } from 'lucide-react';

interface StatCardProps {
  title: string;
  value: number | string;
  icon: LucideIcon;
  color?: 'primary' | 'success' | 'warning' | 'danger' | 'secondary';
  subtitle?: string;
}

const colorStyles: Record<string, { icon: string; card: string }> = {
  primary:   { icon: 'bg-blue-100 text-blue-600',   card: '' },
  success:   { icon: 'bg-green-100 text-green-600',  card: '' },
  warning:   { icon: 'bg-yellow-100 text-yellow-600', card: '' },
  danger:    { icon: 'bg-red-100 text-red-600',      card: '' },
  secondary: { icon: 'bg-teal-100 text-teal-600',    card: '' },
};

const StatCard: React.FC<StatCardProps> = ({ title, value, icon: Icon, color = 'primary', subtitle }) => {
  const styles = colorStyles[color];
  return (
    <div className="bg-white rounded-xl border border-gray-100 shadow-sm p-5 flex items-center gap-4 hover:shadow-md hover:-translate-y-0.5 transition-all duration-200">
      <div className={`w-13 h-13 rounded-xl flex items-center justify-center flex-shrink-0 w-[52px] h-[52px] ${styles.icon}`}>
        <Icon size={24} />
      </div>
      <div>
        <div className="text-2xl font-bold text-gray-900 leading-none">{value}</div>
        <div className="text-sm text-gray-500 mt-1">{title}</div>
        {subtitle && <div className="text-xs text-gray-400 mt-0.5">{subtitle}</div>}
      </div>
    </div>
  );
};

export default StatCard;
