'use client';

import { ChartPie, FileText, Folder, History, MessageCircle, Plus, Video } from 'lucide-react';
import { usePathname } from 'next/navigation';

import { Badge, dialog } from '@/components/common';
import { CreateMeetingDialog } from '@/components/meeting/CreateMeetingDialog';
import { useChatRooms } from '@/hooks/useChatRooms';
import { useMeetings } from '@/hooks/useMeetings';
import { useNow } from '@/hooks/useNow';
import { formatMeetingStart, meetingPhase, type MeetingPhase } from '@/lib/meetingSchedule';
import { useChatStore } from '@/store/useChatStore';

import SidebarGroup from './SidebarGroup';
import SidebarItem from './SidebarItem';

/**
 * 회의 상태 — 진행 중과 입장 가능은 "지금 눌러야 하는" 것이라 배지로 세우고,
 * 오늘·예정은 정보라 글자만 둔다. 사이드바 폭이 좁아 배지 넷을 다 세우면 제목이 잘려 나간다.
 */
function MeetingPhaseTag({ phase }: { phase: MeetingPhase }) {
  if (phase === 'LIVE') return <Badge variant="success">진행중</Badge>;
  if (phase === 'JOINABLE') return <Badge variant="warning">입장</Badge>;
  return (
    <span className={phase === 'TODAY' ? 'text-text-secondary text-xs' : 'text-text-muted text-xs'}>
      {phase === 'TODAY' ? '오늘' : '시작전'}
    </span>
  );
}

export default function SidebarBody() {
  const pathname = usePathname();
  const projectId = pathname.match(/\/projects\/(\d+)/)?.[1];
  // 상태 배지는 시간이 흐르면 바뀐다 — 회의 목록이 그대로여도(폴링이 같은 데이터를 주면
  // 리렌더가 없다) 스스로 갱신되게 시계를 둔다. 30초면 입장 창(5분)·시작 시점을 놓치지 않는다.
  const now = useNow();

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

  // 하위 경로(문서 상세, 회의록 상세 등)에서도 상위 메뉴가 켜져 보이도록 prefix 로 판정한다.
  const isActive = (href: string | undefined) => !!href && pathname.startsWith(href);
  // 회의 항목의 href 는 /entry 지만 회의방(/meetings/{id})에 있을 때도 같은 회의가 켜져야 한다.
  const isMeetingActive = (meetingId: number) =>
    pathname.startsWith(`/projects/${projectId}/meetings/${meetingId}`);

  return (
    <div className="custom-scrollbar flex flex-1 flex-col gap-2 overflow-y-auto px-2 py-3">
      <div className="flex flex-col gap-1">
        <SidebarItem
          icon={ChartPie}
          label="대시보드"
          iconColor="text-error"
          href={projectId ? `/projects/${projectId}/dashboard` : '/'}
          isActive={isActive(projectId ? `/projects/${projectId}/dashboard` : undefined)}
        />
        <SidebarItem
          icon={Folder}
          label="문서"
          iconColor="text-[var(--color-badge)]"
          href={projectId ? `/projects/${projectId}/documents` : undefined}
          isActive={isActive(projectId ? `/projects/${projectId}/documents` : undefined)}
        />
        <SidebarItem
          icon={FileText}
          label="회의록"
          iconColor="text-warning"
          href={projectId ? `/projects/${projectId}/minutes` : undefined}
          isActive={isActive(projectId ? `/projects/${projectId}/minutes` : undefined)}
        />
        {/* 타임라인은 대시보드와 같은 프로젝트 전체 뷰라 이 그룹에 둔다.
            아이콘 색을 지정하지 않는다(기본값 text-secondary) — 태그 팔레트는 사용자 콘텐츠
            라벨 전용이라 크롬 아이콘에 쓸 수 없고, 무채색 크롬 위에서 색은 곧 신호다 */}
        <SidebarItem
          icon={History}
          label="타임라인"
          href={projectId ? `/projects/${projectId}/timeline` : undefined}
          isActive={isActive(projectId ? `/projects/${projectId}/timeline` : undefined)}
        />
      </div>

      <SidebarGroup
        label="회의"
        action={
          projectId ? (
            // 공용 Tooltip(absolute)은 여기서 못 쓴다 — 사이드바 스크롤 컨테이너가
            // 잘라내 보이지 않고, 오른쪽으로 삐져나가 가로 스크롤까지 만든다.
            // 네이티브 title 은 오버플로에 걸리지 않는다 (설정 톱니와 같은 방식).
            <button
              type="button"
              title="회의 만들기"
              aria-label="회의 만들기"
              onClick={() => dialog.open(<CreateMeetingDialog projectId={projectId} />)}
              className="text-text-muted hover:bg-bg-hover hover:text-text-primary flex h-6 w-6 shrink-0 items-center justify-center rounded transition-colors"
            >
              <Plus size={14} />
            </button>
          ) : undefined
        }
      >
        {meetings.length === 0 ? (
          <p className="text-text-muted py-1 pl-4 text-xs">진행 중인 회의 없음</p>
        ) : (
          meetings.map((m) => (
            <SidebarItem
              key={m.id}
              icon={Video}
              label={m.title}
              sublabel={formatMeetingStart(m.startAt, now)}
              trailing={<MeetingPhaseTag phase={meetingPhase(m.startAt, now)} />}
              isSubItem
              href={projectId ? `/projects/${projectId}/meetings/${m.id}/entry` : undefined}
              isActive={isMeetingActive(m.id)}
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
            isActive={isActive(`/projects/${projectId}/chats`)}
          />
        ) : (
          <p className="text-text-muted py-1 pl-4 text-xs">채팅방 없음</p>
        )}
      </SidebarGroup>
    </div>
  );
}
