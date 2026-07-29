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
        <SidebarItem icon={Megaphone} label="공지사항" iconColor="text-error" />
        <SidebarItem
          icon={ChartPie}
          label="대시보드"
          iconColor="text-[var(--color-badge)]"
          href={projectId ? `/projects/${projectId}/dashboard` : '/'}
        />
        <SidebarItem
          icon={FileText}
          label="문서"
          iconColor="text-warning"
          href={projectId ? `/projects/${projectId}/documents` : undefined}
        />
      </div>

      <SidebarGroup label="회의">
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

      <SidebarGroup label="채팅">
        <SidebarItem icon={MessageCircle} label="백엔드" badge={9} isSubItem />
        <SidebarItem icon={MessageCircle} label="프론트엔드" badge={9} isSubItem />
        <SidebarItem icon={MessageCircle} label="AI" isSubItem />
        <SidebarItem icon={MessageCircle} label="디자인" badge={9} isSubItem />
      </SidebarGroup>
    </div>
  );
}
