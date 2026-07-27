import { LucideIcon } from 'lucide-react';
import Link from 'next/link';
import React from 'react';

interface SidebarItemProps {
  icon: LucideIcon;
  label: string;
  iconColor?: string;
  isActive?: boolean;
  isSubItem?: boolean;
  badge?: number;
  href?: string;
}

export default function SidebarItem({
  icon: Icon,
  label,
  iconColor = 'text-text-secondary',
  isActive = false,
  isSubItem = false,
  badge,
  href,
}: SidebarItemProps) {
  const content = (
    <>
      <div className="flex items-center gap-3">
        <Icon size={14} className={iconColor} />
        <span className="text-[12px]">{label}</span>
      </div>
      {badge !== undefined && (
        <span className="flex h-5 min-w-5 items-center justify-center rounded-full bg-[var(--color-badge)] px-1.5 text-[10px] font-bold text-white">
          {badge}
        </span>
      )}
    </>
  );

  const className = `flex w-full items-center justify-between rounded-md py-2 transition-colors ${
    isSubItem ? 'pl-4 pr-2' : 'px-2'
  } ${
    isActive ? 'text-text-active font-medium' : 'text-text-primary hover:bg-bg-hover'
  }`;

  if (href) {
    return (
      <Link href={href} className={className}>
        {content}
      </Link>
    );
  }

  return (
    <button className={className}>
      {content}
    </button>
  );
}
