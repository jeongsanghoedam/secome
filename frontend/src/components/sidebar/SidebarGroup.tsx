'use client';

import { ChevronRight } from 'lucide-react';
import React, { useState } from 'react';

interface SidebarGroupProps {
  label: string;
  children: React.ReactNode;
}

export default function SidebarGroup({ label, children }: SidebarGroupProps) {
  const [isExpanded, setIsExpanded] = useState(true);

  return (
    <div>
      <button
        onClick={() => setIsExpanded(!isExpanded)}
        className="text-text-muted hover:text-text-primary flex w-full items-center gap-2 px-2 py-1 transition-colors"
      >
        <ChevronRight
          size={14}
          className={`transition-transform duration-200 ${isExpanded ? 'rotate-90' : ''}`}
        />
        {/* 위계는 크기가 아니라 대문자·자간·색으로 만든다. 12px 아래로 내려가지 않는다 */}
        <span className="text-xs font-semibold tracking-wider uppercase">{label}</span>
      </button>

      {isExpanded && <div className="flex flex-col gap-0.5">{children}</div>}
    </div>
  );
}
