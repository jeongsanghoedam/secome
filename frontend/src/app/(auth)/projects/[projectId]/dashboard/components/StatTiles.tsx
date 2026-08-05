'use client';

import { CalendarClock, FileText, Users, Video } from 'lucide-react';
import { ReactNode } from 'react';

import { useProjectMembers } from '@/hooks/useProjectMembers';

function StatTile({
  icon,
  label,
  value,
  isLoading,
}: {
  icon: ReactNode;
  label: string;
  value: ReactNode;
  isLoading?: boolean;
}) {
  return (
    // 카드 테두리 없이 02 fill — 콜아웃·칩과 같은 "콘텐츠 안 fill" 용법
    <div className="bg-bg-tertiary flex items-center gap-3 rounded-lg px-4 py-3">
      <span className="text-text-secondary shrink-0">{icon}</span>
      <div className="min-w-0">
        {isLoading ? (
          <div className="bg-bg-active my-1 h-6 w-10 animate-pulse rounded" />
        ) : (
          <p className="text-text-primary text-2xl leading-tight font-bold tabular-nums">{value}</p>
        )}
        <p className="text-text-secondary truncate text-xs">{label}</p>
      </div>
    </div>
  );
}

/** 대시보드 최상단 숫자 요약. 회의·문서 수치는 페이지가 이미 받은 데이터를 그대로 쓴다. */
export function StatTiles({
  projectId,
  todayMeetingCount,
  upcomingMeetingCount,
  documentCount,
  meetingsLoading,
  documentsLoading,
}: {
  projectId: string;
  todayMeetingCount: number;
  upcomingMeetingCount: number;
  documentCount: number;
  meetingsLoading: boolean;
  documentsLoading: boolean;
}) {
  // 전역 헤더의 멤버 스택이 이미 같은 쿼리를 물고 있어 추가 요청은 나가지 않는다
  // 온라인 인원을 숫자로 보여주므로 프레즌스가 살아 있어야 한다
  const { data: members = [], isLoading: membersLoading } = useProjectMembers(projectId, {
    live: true,
  });
  const onlineCount = members.filter((member) => member.online).length;

  return (
    <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
      <StatTile
        icon={<Video size={18} />}
        label="오늘 회의"
        value={todayMeetingCount}
        isLoading={meetingsLoading}
      />
      <StatTile
        icon={<CalendarClock size={18} />}
        label="예정된 회의"
        value={upcomingMeetingCount}
        isLoading={meetingsLoading}
      />
      <StatTile
        icon={<FileText size={18} />}
        label="문서"
        value={documentCount}
        isLoading={documentsLoading}
      />
      <StatTile
        icon={
          <span className="relative">
            <Users size={18} />
            {/* 초록 점 = 프레즌스 시맨틱 — 온라인 수치임을 말한다 */}
            <span className="bg-success absolute -top-0.5 -right-0.5 h-2 w-2 rounded-full" />
          </span>
        }
        label="온라인 멤버"
        value={`${onlineCount}/${members.length}`}
        isLoading={membersLoading}
      />
    </div>
  );
}
