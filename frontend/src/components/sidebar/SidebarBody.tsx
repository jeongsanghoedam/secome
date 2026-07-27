'use client';

import { ChartPie, FileText, Megaphone, MessageCircle, Volume2 } from 'lucide-react';
import { usePathname } from 'next/navigation';
import { useEffect, useState } from 'react';

import { API_BASE_PATH } from '@/lib/api';

import SidebarGroup from './SidebarGroup';
import SidebarItem from './SidebarItem';

interface Meeting {
  id: number;
  title: string;
}

export default function SidebarBody() {
  const pathname = usePathname();
  const projectId = pathname.match(/\/projects\/(\d+)/)?.[1];
  const [meetings, setMeetings] = useState<Meeting[]>([]);

  useEffect(() => {
    if (!projectId) return;
    const token = document.cookie.split('accessToken=')[1]?.split(';')[0];
    
    fetch(`${API_BASE_PATH}/api/projects/${projectId}/meetings`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    })
      .then((r) => r.json())
      .then((data) => {
        if (Array.isArray(data)) {
          setMeetings(data);
        } else {
          setMeetings([]);
        }
      })
      .catch(() => setMeetings([]));
  }, [projectId]);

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
        <SidebarItem icon={FileText} label="Documents" iconColor="text-warning" />
      </div>

      <SidebarGroup label="MEETINGS">
        {meetings.length === 0 ? (
          <p className="pl-4 py-1 text-[11px] text-text-muted">진행 중인 회의 없음</p>
        ) : (
          meetings.map((m) => (
            <SidebarItem
              key={m.id}
              icon={Volume2}
              label={m.title}
              isSubItem
              href={`/meetings/${m.id}`}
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
