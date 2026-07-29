'use client';

import { Settings } from 'lucide-react';

import { useCurrentMember } from '@/hooks/useMember';

export default function SidebarFooter() {
  const { data: member, isLoading } = useCurrentMember();

  if (isLoading) {
    return (
      <div className="flex items-center gap-2 border-t border-border px-3 py-2 opacity-50">
        <div className="h-8 w-8 rounded-full bg-gray-300 animate-pulse" />
        <div className="flex grow flex-col gap-1">
          <div className="h-3 w-16 bg-gray-300 rounded animate-pulse" />
          <div className="h-2 w-24 bg-gray-300 rounded animate-pulse" />
        </div>
      </div>
    );
  }

  if (!member) {
    return null;
  }

  return (
    <div className="flex items-center gap-2 border-t border-border px-3 py-2">
      <div className="relative shrink-0">
        <div className="flex h-8 w-8 items-center justify-center rounded-full bg-gray-900 text-white text-sm font-bold overflow-hidden">
          {member.profileImageUrl ? (
            <img src={member.profileImageUrl} alt={member.nickname || member.name} className="h-full w-full object-cover" />
          ) : (
            (member.nickname || member.name).charAt(0).toUpperCase()
          )}
        </div>
        {/* Status Dot */}
        <div className="absolute bottom-0 right-0 h-2.5 w-2.5 rounded-full border-2 border-bg-secondary bg-success" />
      </div>

      <div className="flex grow flex-col items-start overflow-hidden">
        <span className="truncate w-full text-[12px] font-semibold text-text-primary">
          {member.nickname || member.name}
        </span>
        <span className="truncate w-full text-[10px] font-medium text-text-secondary">
          {member.email}
        </span>
      </div>

      <button className="shrink-0 rounded-md p-1.5 text-text-secondary hover:bg-bg-hover hover:text-text-primary transition-colors">
        <Settings size={18} />
      </button>
    </div>
  );
}
