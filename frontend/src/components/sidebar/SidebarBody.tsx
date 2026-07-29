'use client';

import { ChartPie, FileText, Megaphone, MessageCircle, Video } from 'lucide-react';
import { usePathname } from 'next/navigation';

import { useMeetings } from '@/hooks/useMeetings';

import SidebarGroup from './SidebarGroup';
import SidebarItem from './SidebarItem';

export default function SidebarBody() {
  const pathname = usePathname();
  const projectId = pathname.match(/\/projects\/(\d+)/)?.[1];

  const { data: meetings = [] } = useMeetings(projectId);

  return (
    <div className="flex-1 flex flex-col gap-2 overflow-y-auto px-2 py-3 custom-scrollbar">
      <div className="flex flex-col gap-1">
        <SidebarItem icon={Megaphone} label="Notice" iconColor="text-error" />
        <SidebarItem
          icon={ChartPie}
          label="Dashboard"
          iconColor="text-[var(--color-badge)]"
          href={projectId ? `/projects/${projectId}/dashboard` : '/'}
        />
        <SidebarItem
          icon={FileText}
          label="Documents"
          iconColor="text-warning"
          href={projectId ? `/projects/${projectId}/documents` : undefined}
        />
      </div>

      <SidebarGroup label="MEETINGS">
        {meetings.length === 0 ? (
          <p className="pl-4 py-1 text-[11px] text-text-muted">진행 중인 회의 없음</p>
        ) : (
          meetings.map((m) => (
            <SidebarItem
              key={m.id}
              icon={Video}
              label={m.title}
              isSubItem
              href={projectId ? `/projects/${projectId}/meetings/${m.id}/entry` : undefined}
            />
          ))
        )}
      </SidebarGroup>

      <SidebarGroup label="CHATS">
        <SidebarItem icon={MessageCircle} label="Backend" badge={9} isSubItem />
        <SidebarItem icon={MessageCircle} label="Frontend" badge={9} isSubItem />
        <SidebarItem icon={MessageCircle} label="AI" isSubItem />
        <SidebarItem icon={MessageCircle} label="Design" badge={9} isSubItem />
      </SidebarGroup>
    </div>
  );
}
