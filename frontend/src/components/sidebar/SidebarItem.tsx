import React from 'react';
import { LucideIcon } from 'lucide-react';

interface SidebarItemProps {
  icon: LucideIcon;
  label: string;
  iconColor?: string;
  isActive?: boolean;
  isSubItem?: boolean;
  badge?: number;
}

export default function SidebarItem({
  icon: Icon,
  label,
  iconColor = 'text-text-secondary',
  isActive = false,
  isSubItem = false,
  badge,
}: SidebarItemProps) {
  return (
    <button
      className={`flex w-full items-center justify-between rounded-md py-2 transition-colors ${
        isSubItem ? 'pl-4 pr-2' : 'px-2'
      } ${
        isActive ? 'text-text-active font-medium' : 'text-text-primary hover:bg-bg-hover'
      }`}
    >
      <div className="flex items-center gap-3">
        <Icon size={14} className={iconColor} />
        <span className="text-[12px]">{label}</span>
      </div>
      {badge !== undefined && (
        <span className="flex h-5 min-w-5 items-center justify-center rounded-full bg-accent px-1.5 text-[10px] font-bold text-white">
          {badge}
        </span>
      )}
    </button>
  );
}
