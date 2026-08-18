'use client';

import { ChevronRight } from 'lucide-react';
import React, { useState } from 'react';

interface SidebarGroupProps {
  label: string;
  children: React.ReactNode;
  /** 그룹 헤더 우측 버튼(예: 회의 추가). 접기 버튼과 형제로 놓인다 — 버튼 중첩은 불가능하다 */
  action?: React.ReactNode;
}

export default function SidebarGroup({ label, children, action }: SidebarGroupProps) {
  const [isExpanded, setIsExpanded] = useState(true);

  return (
    <div>
      {/* group: 액션 버튼을 hover 때만 드러내기 위한 기준 */}
      <div className="group flex items-center gap-1 pr-1">
        <button
          onClick={() => setIsExpanded(!isExpanded)}
          className="text-text-muted hover:text-text-primary flex min-w-0 flex-1 items-center gap-2 px-2 py-1 transition-colors"
        >
          <ChevronRight
            size={14}
            className={`shrink-0 transition-transform duration-200 ${isExpanded ? 'rotate-90' : ''}`}
          />
          {/* 위계는 크기가 아니라 대문자·자간·색으로 만든다. 12px 아래로 내려가지 않는다 */}
          <span className="truncate text-xs font-semibold tracking-wider uppercase">{label}</span>
        </button>
        {action}
      </div>

      {isExpanded && <div className="flex flex-col gap-0.5">{children}</div>}
    </div>
  );
}
