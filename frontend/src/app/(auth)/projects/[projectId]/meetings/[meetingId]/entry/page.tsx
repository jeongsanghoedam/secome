'use client';

import { Video } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';
import { useState } from 'react';

import { Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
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
  // 입장 전 대기 화면 — 누가 먼저 들어왔는지 지켜보는 곳이라 폴링을 켠다
  const { data: connectedData } = useConnectedMembers(meetingId, { live: true });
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
      <div className="flex h-full items-center justify-center p-6">
        <Loader label="회의 정보를 불러오는 중" />
      </div>
    );
  }

  return (
    <div className="flex h-full flex-col">
      {/* 회의 제목·시작 시각은 전역 헤더로 올린다 */}
      <GlobalHeaderPortal slot="left">
        {/* 사이드바 회의 목록과 같은 아이콘 — 지금 보는 페이지가 회의임을 알린다 */}
        <Video size={16} className="text-text-secondary shrink-0" />
        <h1 className="text-h3 min-w-0 truncate font-semibold">{meeting?.title ?? '회의 준비'}</h1>
        {meeting?.status === 'CANCELED' && (
          <span className="bg-error/10 text-error shrink-0 rounded-full px-2.5 py-0.5 text-xs font-medium">
            취소됨
          </span>
        )}
        {startAt && (
          <span className="text-text-secondary shrink-0 text-xs">
            시작:{' '}
            {new Date(startAt).toLocaleString('ko-KR', {
              year: 'numeric',
              month: 'long',
              day: 'numeric',
              hour: '2-digit',
              minute: '2-digit',
            })}
          </span>
        )}
      </GlobalHeaderPortal>

      {/* ── 바디: 참가자 / 회의 준비 — 카드 없이 구분선으로 나눈 두 컬럼 (플랫) ── */}
      <div className="min-h-0 flex-1 overflow-y-auto p-6">
        <div className="mx-auto flex h-full w-full max-w-5xl flex-col gap-6 lg:flex-row">
          <div className="border-border flex flex-col border-b pb-6 lg:w-72 lg:shrink-0 lg:border-r lg:border-b-0 lg:pr-6 lg:pb-0">
            <div className="h-[400px] lg:h-auto lg:min-h-0 lg:flex-1">
              <ParticipantsPanel
                participants={meeting?.participants ?? []}
                connectedMembers={connectedMembers}
              />
            </div>
          </div>

          <div className="relative flex min-h-[450px] flex-1 flex-col">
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

            {/* min-h-0 이 없으면 flex 자식의 최소 크기가 콘텐츠 높이가 되어 overflow 가
                안 걸리고, 탭마다 콘텐츠 높이만큼 패널이 늘었다 줄었다 한다 */}
            <div className="flex min-h-0 flex-1 flex-col overflow-y-auto p-6">
              {activeTab === 'SESSION' ? (
                <SessionPlanPanel
                  meetingId={meetingId}
                  projectId={projectId}
                  readOnly={hasStarted}
                />
              ) : (
                <ReferenceDocumentsPanel meetingId={meetingId} />
              )}
            </div>
          </div>
        </div>
      </div>

      {/* ── 푸터: 메인 섹션 하단에 고정된 액션 바 ── */}
      <EntryActionBar
        canJoin={canJoin}
        minutesLeft={minutesLeft}
        participants={meeting?.participants ?? []}
        meetingStatus={meeting?.status}
        onJoin={handleJoin}
      />
    </div>
  );
}
