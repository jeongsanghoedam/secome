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
        <Icon size={16} className={iconColor} />
        {/* 내비게이션 라벨은 본문과 같은 14px — 사이드바라고 한 단계 줄이지 않는다 */}
        <span className="text-sm">{label}</span>
      </div>
      {badge !== undefined && (
        <span className="bg-badge text-badge-text flex h-5 min-w-5 items-center justify-center rounded-full px-1.5 text-xs font-bold">
          {badge > 99 ? '99+' : badge}
        </span>
      )}
    </>
  );

  // 선택 상태는 사다리 04(bg-active) — hover(03)보다 한 단 진해야 "지금 여기"가 읽힌다.
  const className = `flex w-full items-center justify-between rounded-md py-2 transition-colors ${
    isSubItem ? 'pl-4 pr-2' : 'px-2'
  } ${
    isActive
      ? 'bg-bg-active text-text-primary font-medium'
      : 'text-text-primary hover:bg-bg-hover'
  }`;

  if (href) {
    return (
      <Link href={href} className={className}>
        {content}
      </Link>
    );
  }

  return <button className={className}>{content}</button>;
}
