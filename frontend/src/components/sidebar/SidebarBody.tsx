'use client';

import { ChartPie, FileText, MessageCircle, ScrollText, Video } from 'lucide-react';
import { usePathname } from 'next/navigation';

import { useChatRooms } from '@/hooks/useChatRooms';
import { useMeetings } from '@/hooks/useMeetings';
import { useChatStore } from '@/store/useChatStore';

import SidebarGroup from './SidebarGroup';
import SidebarItem from './SidebarItem';

export default function SidebarBody() {
  const pathname = usePathname();
  const projectId = pathname.match(/\/projects\/(\d+)/)?.[1];

  const { data: meetings = [] } = useMeetings(projectId);
  const { data: chatRooms = [] } = useChatRooms();
  const unread = useChatStore((state) => state.unread);
  const activeRoomId = useChatStore((state) => state.activeRoomId);

  const chatRoom = chatRooms.find((room) => String(room.projectId) === projectId);
  // 열어 보고 있는 방은 항상 0 — 스로틀된 읽음 보고보다 서버 재조회가 먼저 와도 배지가 튀지 않는다.
  // 소켓 연결 전에는 조회값(unreadCount)을, 연결 후에는 스토어(서버값 + 실시간 증가)를 쓴다.
  const chatUnread = chatRoom
    ? chatRoom.chatRoomId === activeRoomId
      ? 0
      : (unread[chatRoom.chatRoomId] ?? chatRoom.unreadCount)
    : 0;

  return (
    <div className="custom-scrollbar flex flex-1 flex-col gap-2 overflow-y-auto px-2 py-3">
      <div className="flex flex-col gap-1">
        <SidebarItem
          icon={ChartPie}
          label="대시보드"
          iconColor="text-error"
          href={projectId ? `/projects/${projectId}/dashboard` : '/'}
        />
        <SidebarItem
          icon={FileText}
          label="문서"
          iconColor="text-[var(--color-badge)]"
          href={projectId ? `/projects/${projectId}/documents` : undefined}
        />
        <SidebarItem
          icon={ScrollText}
          label="회의록"
          iconColor="text-warning"
          href={projectId ? `/projects/${projectId}/minutes` : undefined}
        />
      </div>

      <SidebarGroup label="회의">
        {meetings.length === 0 ? (
          <p className="text-text-muted py-1 pl-4 text-xs">진행 중인 회의 없음</p>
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
        {chatRoom && projectId ? (
          <SidebarItem
            icon={MessageCircle}
            label="전체 채팅"
            isSubItem
            href={`/projects/${projectId}/chats/default`}
            badge={chatUnread > 0 ? chatUnread : undefined}
          />
        ) : (
          <p className="text-text-muted py-1 pl-4 text-xs">채팅방 없음</p>
        )}
      </SidebarGroup>
    </div>
  );
}
