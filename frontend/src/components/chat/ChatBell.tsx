'use client';

import { Bell } from 'lucide-react';
import { usePathname, useRouter } from 'next/navigation';
import { useEffect, useRef, useState } from 'react';

import { Tooltip } from '@/components/common';
import { useProjects } from '@/hooks/useProjects';
import { useChatStore } from '@/store/useChatStore';

/**
 * 전역 헤더 우측의 알림 벨. 알림은 "다른 프로젝트 방의 안 읽은 수 > 0" 에서 파생된다 —
 * 별도 이벤트 저장이 없어 새로고침해도 유지되고, 그 방을 읽으면 자동으로 사라진다.
 * 클릭하면 해당 방으로 이동하고, 방은 마지막으로 읽은 위치(구분선)에서 열린다.
 */
export default function ChatBell() {
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const pathname = usePathname();
  const router = useRouter();
  const currentProjectId = pathname.match(/\/projects\/(\d+)/)?.[1];

  const { data: projects = [] } = useProjects();
  const rooms = useChatStore((state) => state.rooms);
  const unread = useChatStore((state) => state.unread);
  const lastMessage = useChatStore((state) => state.lastMessage);

  const items = rooms
    .filter(
      (room) =>
        String(room.projectId) !== currentProjectId && (unread[room.chatRoomId] ?? 0) > 0,
    )
    .map((room) => ({
      roomId: room.chatRoomId,
      projectId: room.projectId,
      count: unread[room.chatRoomId] ?? 0,
      // 방 이름 = 프로젝트 이름. 서버는 이름을 내려주지 않는다 (계약).
      name:
        projects.find((project) => project.projectId === room.projectId)?.projectName ??
        '이름 없는 프로젝트',
      preview: lastMessage[room.chatRoomId]?.content,
    }));
  const total = items.reduce((sum, item) => sum + item.count, 0);

  useEffect(() => {
    if (!open) return;
    const onPointerDown = (event: PointerEvent) => {
      if (!containerRef.current?.contains(event.target as Node)) setOpen(false);
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setOpen(false);
    };
    document.addEventListener('pointerdown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('pointerdown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [open]);

  const goTo = (projectId: number) => {
    setOpen(false);
    router.push(`/projects/${projectId}/chats/default`);
  };

  return (
    <div ref={containerRef} className="relative">
      {open && (
        <div className="bg-bg-primary border-border shadow-dropdown absolute top-full right-0 z-50 mt-2 w-80 rounded-[var(--radius-md)] border py-2">
          <p className="text-text-secondary px-4 pb-1 text-xs font-semibold">알림</p>
          {items.length === 0 ? (
            <p className="text-text-muted px-4 py-4 text-center text-xs">새 메시지가 없습니다.</p>
          ) : (
            items.map((item) => (
              <button
                key={item.roomId}
                type="button"
                onClick={() => goTo(item.projectId)}
                className="hover:bg-msg-hover flex w-full flex-col gap-0.5 px-4 py-2 text-left"
              >
                <span className="flex w-full items-center justify-between gap-2">
                  <span className="text-text-primary truncate text-sm">
                    {item.name}에서의 새 채팅
                  </span>
                  <span className="bg-badge text-badge-text flex h-5 min-w-5 shrink-0 items-center justify-center rounded-full px-1.5 text-xs font-semibold">
                    {item.count > 99 ? '99+' : item.count}
                  </span>
                </span>
                {item.preview && (
                  <span className="text-text-secondary line-clamp-2 w-full text-xs">
                    {item.preview}
                  </span>
                )}
              </button>
            ))
          )}
        </div>
      )}

      <Tooltip content="알림" position="bottom">
        <button
          type="button"
          onClick={() => setOpen((prev) => !prev)}
          aria-label="알림"
          aria-expanded={open}
          aria-haspopup="true"
          className="text-text-secondary hover:bg-bg-hover hover:text-text-primary relative flex h-8 w-8 items-center justify-center rounded-[var(--radius-sm)] transition-colors"
        >
          <Bell size={18} />
          {total > 0 && (
            <span className="bg-badge text-badge-text absolute -top-1 -right-1 flex h-5 min-w-5 items-center justify-center rounded-full px-1.5 text-xs font-semibold">
              {total > 99 ? '99+' : total}
            </span>
          )}
        </button>
      </Tooltip>
    </div>
  );
}
