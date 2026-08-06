import { LucideIcon } from 'lucide-react';
import Link from 'next/link';
import React, { ReactNode } from 'react';

interface SidebarItemProps {
  icon: LucideIcon;
  label: string;
  iconColor?: string;
  isActive?: boolean;
  isSubItem?: boolean;
  badge?: number;
  href?: string;
  /** 2행에 놓는 보조 텍스트(회의 시작 시각 등). 없으면 1행만 그린다 */
  sublabel?: string;
  /** 1행 오른쪽 끝 — 상태 배지처럼 라벨과 같은 줄에 붙는 것 */
  trailing?: ReactNode;
}

export default function SidebarItem({
  icon: Icon,
  label,
  iconColor = 'text-text-secondary',
  isActive = false,
  isSubItem = false,
  badge,
  href,
  sublabel,
  trailing,
}: SidebarItemProps) {
  const content = (
    <>
      {/* min-w-0: 이게 없으면 flex 자식이 콘텐츠 폭 아래로 줄지 않아 truncate 가 먹지 않는다 */}
      <div className="flex min-w-0 flex-1 items-center gap-3">
        <Icon size={16} className={`${iconColor} shrink-0`} />
        <div className="min-w-0 flex-1">
          <div className="flex min-w-0 items-center gap-1.5">
            {/* 내비게이션 라벨은 본문과 같은 14px — 사이드바라고 한 단계 줄이지 않는다.
                긴 제목은 줄바꿈이 아니라 자른다 — 두 줄로 늘어나면 목록의 리듬이 깨진다 */}
            <span className="truncate text-sm">{label}</span>
            {trailing && <span className="ml-auto shrink-0">{trailing}</span>}
          </div>
          {sublabel && <span className="text-text-muted block truncate text-xs">{sublabel}</span>}
        </div>
      </div>
      {badge !== undefined && (
        <span className="bg-badge text-badge-text ml-2 flex h-5 min-w-5 shrink-0 items-center justify-center rounded-full px-1.5 text-xs font-bold">
          {badge > 99 ? '99+' : badge}
        </span>
      )}
    </>
  );

  // 선택 상태는 사다리 04(bg-active) — hover(03)보다 한 단 진해야 "지금 여기"가 읽힌다.
  const className = `flex w-full items-center justify-between rounded-md py-2 transition-colors ${
    isSubItem ? 'pl-4 pr-2' : 'px-2'
  } ${
    isActive ? 'bg-bg-active text-text-primary font-medium' : 'text-text-primary hover:bg-bg-hover'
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
