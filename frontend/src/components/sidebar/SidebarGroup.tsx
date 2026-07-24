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
        className="flex w-full items-center gap-2 px-2 py-1 text-text-muted hover:text-text-primary transition-colors"
      >
        <ChevronRight
          size={14}
          className={`transition-transform duration-200 ${isExpanded ? 'rotate-90' : ''}`}
        />
        <span className="text-[11px] font-semibold uppercase tracking-wider">{label}</span>
      </button>
      
      {isExpanded && (
        <div className="flex flex-col gap-0.5">
          {children}
        </div>
      )}
    </div>
  );
}
