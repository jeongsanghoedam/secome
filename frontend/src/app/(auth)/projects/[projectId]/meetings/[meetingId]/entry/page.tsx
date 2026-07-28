'use client';

import { useParams, useRouter } from 'next/navigation';
import { useMemo } from 'react';

import { useMeetings } from '@/hooks/useMeetings';
import { useMeetingSessions } from '@/hooks/useMeetingSessions';

import { ConnectedMembersPanel } from './components/ConnectedMembersPanel';
import { EntrySettingsPanel } from './components/EntrySettingsPanel';
import { SessionPlanPanel } from './components/SessionPlanPanel';

export default function MeetingEntryPage() {
  const router = useRouter();
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();

  // 회의 목록 캐시에서 현재 회의 정보 추출
  const { data: meetings = [] } = useMeetings(projectId);
  const meeting = useMemo(
    () => meetings.find((m) => String(m.id) === meetingId),
    [meetings, meetingId],
  );

  // SessionPlanPanel도 같은 쿼리 키로 세션을 불러오므로 캐시를 공유한다.
  // 여기서는 상단 헤더의 시작 시각(startAt) fallback 용도로만 쓴다.
  const { data: sessionsData } = useMeetingSessions(meetingId);
  const startAt = meeting?.startAt ?? sessionsData?.startAt;

  const handleJoin = () => {
    router.push(`/projects/${projectId}/meetings/${meetingId}`);
  };

  return (
    <div className="bg-bg-tertiary min-h-full p-6">
      {/* 상단 제목 */}
      <div className="mb-6">
        <h1 className="text-text-primary text-xl font-bold">{meeting?.title ?? '회의 준비'}</h1>
        {startAt && (
          <p className="text-text-secondary mt-1 text-sm">
            시작:{' '}
            {new Date(startAt).toLocaleString('ko-KR', {
              year: 'numeric',
              month: 'long',
              day: 'numeric',
              hour: '2-digit',
              minute: '2-digit',
            })}
          </p>
        )}
      </div>

      <div className="flex flex-col gap-6 lg:flex-row">
        {/* ── 좌측: 접속자 목록 + 입장 전 설정 ── */}
        <div className="flex flex-col gap-4 lg:w-72 lg:shrink-0">
          <ConnectedMembersPanel meetingId={meetingId} />
          <EntrySettingsPanel startAt={startAt} onJoin={handleJoin} />
        </div>

        {/* ── 우측: 세션 설계 ── */}
        <SessionPlanPanel meetingId={meetingId} />
      </div>
    </div>
  );
}
