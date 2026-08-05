'use client';

import { AlertCircle, Bell, CheckCircle, MessageSquare, X } from 'lucide-react';
import { usePathname, useRouter } from 'next/navigation';
import { useEffect, useMemo, useRef, useState } from 'react';

import { Tooltip } from '@/components/common';
import { useProjects } from '@/hooks/useProjects';
import { formatRelativeTime } from '@/lib/utils';
import { useChatStore } from '@/store/useChatStore';
import { useNotificationStore } from '@/store/useNotificationStore';

/**
 * 전역 헤더 우측의 알림 센터. 두 소스를 시간순으로 합친다:
 *
 * 1. **채팅** — "다른 프로젝트 방의 안 읽은 수 > 0" 에서 파생된다. 별도 저장이 없어
 *    새로고침해도 유지되고, 그 방을 읽으면 자동으로 사라진다.
 * 2. **긴 작업 결과** — 회의록 생성·문서 갱신·대화 로그처럼 오래 걸리는 일의 완료 알림.
 *    토스트는 3초면 사라지므로 여기에 쌓아 두고 나중에 확인할 수 있게 한다(localStorage).
 */
export default function NotificationBell() {
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const pathname = usePathname();
  const router = useRouter();
  const currentProjectId = pathname.match(/\/projects\/(\d+)/)?.[1];

  const { data: projects = [] } = useProjects();
  const rooms = useChatStore((state) => state.rooms);
  const unread = useChatStore((state) => state.unread);
  const lastMessage = useChatStore((state) => state.lastMessage);

  const jobItems = useNotificationStore((state) => state.items);
  const markAllRead = useNotificationStore((state) => state.markAllRead);
  const removeJobItem = useNotificationStore((state) => state.remove);

  const chatItems = useMemo(
    () =>
      rooms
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
        })),
    [rooms, unread, lastMessage, projects, currentProjectId],
  );

  const chatUnread = chatItems.reduce((sum, item) => sum + item.count, 0);
  const jobUnread = jobItems.filter((item) => !item.read).length;
  const total = chatUnread + jobUnread;

  // 최신 작업 알림이 위로 — 채팅은 항상 위에 모아 둔다(읽으면 사라지는 성격이라)
  const sortedJobs = useMemo(
    () => [...jobItems].sort((a, b) => b.createdAt - a.createdAt),
    [jobItems],
  );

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

  const toggle = () => {
    // 열 때 작업 알림은 읽음 처리 — 채팅은 방을 실제로 읽어야 사라진다(서버가 진실)
    setOpen((prev) => {
      if (!prev && jobUnread > 0) markAllRead();
      return !prev;
    });
  };

  const goTo = (href: string) => {
    setOpen(false);
    router.push(href);
  };

  const isEmpty = chatItems.length === 0 && sortedJobs.length === 0;

  return (
    <div ref={containerRef} className="relative">
      {open && (
        <div className="bg-bg-primary border-border shadow-dropdown absolute top-full right-0 z-50 mt-2 max-h-96 w-80 overflow-y-auto rounded-[var(--radius-md)] border py-2">
          <p className="text-text-secondary px-4 pb-1 text-xs font-semibold">알림</p>

          {isEmpty ? (
            <p className="text-text-muted px-4 py-4 text-center text-xs">새 알림이 없습니다.</p>
          ) : (
            <>
              {chatItems.map((item) => (
                <button
                  key={item.roomId}
                  type="button"
                  onClick={() => goTo(`/projects/${item.projectId}/chats/default`)}
                  className="hover:bg-msg-hover flex w-full flex-col gap-0.5 px-4 py-2 text-left"
                >
                  <span className="flex w-full items-center justify-between gap-2">
                    <span className="text-text-primary flex min-w-0 items-center gap-1.5 text-sm">
                      <MessageSquare size={13} className="text-text-secondary shrink-0" />
                      <span className="truncate">{item.name}에서의 새 채팅</span>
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
              ))}

              {sortedJobs.map((item) => (
                <div
                  key={item.id}
                  className="hover:bg-msg-hover group flex items-start gap-2 px-4 py-2"
                >
                  <button
                    type="button"
                    onClick={() => item.href && goTo(item.href)}
                    disabled={!item.href}
                    className="flex min-w-0 flex-1 flex-col gap-0.5 text-left"
                  >
                    <span className="text-text-primary flex min-w-0 items-center gap-1.5 text-sm">
                      {item.tone === 'success' ? (
                        <CheckCircle size={13} className="text-success shrink-0" />
                      ) : (
                        <AlertCircle size={13} className="text-error shrink-0" />
                      )}
                      <span className="truncate">{item.title}</span>
                    </span>
                    {item.body && (
                      <span className="text-text-secondary line-clamp-2 w-full text-xs">
                        {item.body}
                      </span>
                    )}
                    <span className="text-text-muted text-xs">
                      {formatRelativeTime(new Date(item.createdAt).toISOString())}
                    </span>
                  </button>
                  <button
                    type="button"
                    onClick={() => removeJobItem(item.id)}
                    aria-label="알림 지우기"
                    className="text-text-muted hover:text-text-primary mt-0.5 shrink-0 opacity-0 transition-opacity group-hover:opacity-100"
                  >
                    <X size={13} />
                  </button>
                </div>
              ))}
            </>
          )}
        </div>
      )}

      <Tooltip content="알림" position="bottom">
        <button
          type="button"
          onClick={toggle}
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
