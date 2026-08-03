'use client';

import { Clock } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';
import { useState } from 'react';

import { Loader } from '@/components/common';
import { useCanJoin } from '@/hooks/useCanJoin';
import { useConnectedMembers } from '@/hooks/useConnectedMembers';
import { useMeetingDetail } from '@/hooks/useMeetings';
import { useMeetingSessions } from '@/hooks/useMeetingSessions';

import { EntryActionBar } from './components/EntryActionBar';
import { ParticipantsPanel } from './components/ParticipantsPanel';
import { ReferenceDocumentsPanel } from './components/ReferenceDocumentsPanel';
import { SessionPlanPanel } from './components/SessionPlanPanel';

export default function MeetingEntryPage() {
  const router = useRouter();
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();

  const { data: meeting, isLoading: meetingLoading } = useMeetingDetail(meetingId);
  const { data: connectedData } = useConnectedMembers(meetingId);
  const connectedMembers = connectedData?.connectedMembers ?? [];

  // SessionPlanPanel도 같은 쿼리 키로 세션을 불러오므로 캐시를 공유한다.
  // 여기서는 상단 헤더의 시작 시각(startAt) fallback 용도로만 쓴다.
  const { data: sessionsData } = useMeetingSessions(meetingId);
  const startAt = meeting?.startAt ?? sessionsData?.startAt;
  const { canJoin, minutesLeft } = useCanJoin(startAt);
  // 시작 시각이 지난(진행 중인) 회의는 세션을 고치지 못한다 — 저장하면 세션이
  // 전부 재생성되어 진행 이력이 초기화되기 때문. useCanJoin 이 10초마다 갱신한다.
  const hasStarted = !!startAt && minutesLeft <= 0;

  const [activeTab, setActiveTab] = useState<'SESSION' | 'REFERENCES'>('SESSION');

  const handleJoin = () => {
    router.push(`/projects/${projectId}/meetings/${meetingId}`);
  };

  // 상세가 오기 전에는 로딩을 로딩으로 보여준다 — '회의 준비' 같은 대체 제목으로
  // 채워 두면 데이터가 소리 없이 갈아끼워지면서 화면이 굳은 것처럼 보인다
  if (meetingLoading) {
    return (
      <div className="bg-bg-tertiary flex min-h-full items-center justify-center p-6">
        <Loader label="회의 정보를 불러오는 중" />
      </div>
    );
  }

  return (
    <div className="bg-bg-tertiary flex min-h-full items-start justify-center p-6 lg:items-center">
      <div className="bg-bg-primary shadow-card border-border flex w-full max-w-5xl flex-col rounded-xl border">
        {/* 상단 제목 */}
        <div className="border-border bg-bg-secondary/30 rounded-t-xl border-b p-6">
          <div className="flex items-center gap-4">
            <h1 className="text-text-primary text-2xl font-bold">
              {meeting?.title ?? '회의 준비'}
            </h1>
            {meeting?.status === 'CANCELED' && (
              <span className="bg-error/10 text-error rounded-full px-2.5 py-1 text-xs font-medium">
                취소됨
              </span>
            )}
          </div>

          <div className="mt-2 flex items-center justify-between">
            {startAt && (
              <p className="text-text-secondary text-sm">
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

            {!canJoin && minutesLeft > 5 && meeting?.status !== 'CANCELED' && (
              <div className="bg-warning/10 text-warning rounded-lg px-3 py-1.5 text-xs font-medium">
                <Clock size={12} className="mr-1 mb-0.5 inline" />
                시작 {minutesLeft}분 전 (시작 5분 전부터 입장 가능)
              </div>
            )}
          </div>
        </div>

        <div className="flex min-h-[450px] flex-col lg:flex-row">
          {/* ── 좌측: 참가자 ── */}
          <div className="border-border bg-bg-secondary/10 flex flex-col border-b lg:w-72 lg:shrink-0 lg:border-r lg:border-b-0">
            <div className="h-[400px] flex-1 p-6">
              <ParticipantsPanel
                participants={meeting?.participants ?? []}
                connectedMembers={connectedMembers}
              />
            </div>
          </div>

          {/* ── 우측: 회의 준비 ── */}
          <div className="bg-bg-primary relative flex flex-1 flex-col">
            <div className="border-border flex items-center justify-between border-b px-6 pt-4">
              <div className="flex">
                <button
                  className={`border-b-2 px-2 pb-3 text-sm font-medium transition-colors ${
                    activeTab === 'SESSION'
                      ? 'border-text-primary text-text-primary'
                      : 'text-text-muted hover:text-text-secondary border-transparent'
                  }`}
                  onClick={() => setActiveTab('SESSION')}
                >
                  세션 설계
                </button>
                <button
                  className={`ml-4 border-b-2 px-2 pb-3 text-sm font-medium transition-colors ${
                    activeTab === 'REFERENCES'
                      ? 'border-text-primary text-text-primary'
                      : 'text-text-muted hover:text-text-secondary border-transparent'
                  }`}
                  onClick={() => setActiveTab('REFERENCES')}
                >
                  참고 문서
                </button>
              </div>
              <div id="session-action-portal" className="pb-3"></div>
            </div>

            <div className="flex flex-1 flex-col overflow-y-auto p-6">
              {activeTab === 'SESSION' ? (
                <SessionPlanPanel meetingId={meetingId} readOnly={hasStarted} />
              ) : (
                <ReferenceDocumentsPanel meetingId={meetingId} />
              )}
            </div>
          </div>
        </div>

        {/* ── 하단: 액션 바 ── */}
        <EntryActionBar
          canJoin={canJoin}
          participants={meeting?.participants ?? []}
          meetingStatus={meeting?.status}
          onJoin={handleJoin}
        />
      </div>
    </div>
  );
}
