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
import { getMemberIdFromToken } from '@/hooks/useMember';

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

  const participants = meeting?.participants ?? [];
  // 초대받지 않은 팀원도 이 페이지를 볼 수 있다 — 조회는 프로젝트 멤버 전체에 열려 있고,
  // 입장·수정만 초대받은 참가자로 제한된다. 그 경계를 서버가 403 으로 알려 주기 전에
  // 화면에서 먼저 알려 준다.
  // 내 memberId 는 토큰에서 바로 읽는다 — 프로필 조회(useCurrentMember)를 기다리면 그
  // 사이 참가자인 사람도 "초대받지 않음"으로 잠깐 잘못 보인다.
  const myMemberId = getMemberIdFromToken();
  const isInvited = participants.some((p) => p.memberId === myMemberId);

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
            <div className="h-100 lg:h-auto lg:min-h-0 lg:flex-1">
              <ParticipantsPanel
                participants={participants}
                connectedMembers={connectedMembers}
              />
            </div>
          </div>

          <div className="relative flex min-h-112.5 flex-1 flex-col">
            {/* items-end(하단 정렬) — session-action-portal 에 꽂히는 내용이 탭마다 높이가
                다르다(세션 설계: 변경 없으면 텍스트만, 참고 문서: 저장하기 버튼이 항상 렌더링돼
                더 크다). items-center 였을 때는 더 짧은 쪽이 행 높이 안에서 위아래로 똑같이
                남는 공간과 함께 가운데 정렬돼, 짧은 쪽 탭 버튼과 하단 구분선 사이에 틈이 생겼다. */}
            <div className="border-border flex items-end justify-between border-b px-6 pt-4">
              <div className="flex">
                {/* focus-visible 링은 공용 Button 과 같은 값을 쓴다 — 이 둘만 그 리셋이
                    없어서 브라우저 기본 포커스 사각형이 border-b-2 밑줄과 다른 자리에
                    떠 보였다(탭마다 위치가 달라 보이는 원인). */}
                <button
                  className={`border-b-2 px-2 pb-3 text-sm font-medium transition-colors focus-visible:ring-[var(--color-border)] ring-offset-[var(--color-bg-primary)] focus-visible:ring-2 focus-visible:ring-offset-2 focus-visible:outline-none ${
                    activeTab === 'SESSION'
                      ? 'border-text-primary text-text-primary'
                      : 'text-text-muted hover:text-text-secondary border-transparent'
                  }`}
                  onClick={() => setActiveTab('SESSION')}
                >
                  세션 설계
                </button>
                <button
                  className={`ml-4 border-b-2 px-2 pb-3 text-sm font-medium transition-colors focus-visible:ring-[var(--color-border)] ring-offset-[var(--color-bg-primary)] focus-visible:ring-2 focus-visible:ring-offset-2 focus-visible:outline-none ${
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

            {/* lg 이상(가로 배치, ParticipantsPanel 과 나란히)에서는 이 열이 h-full 을 타고
                내려오는 정해진 높이를 flex-1 로 나눠 받으므로 min-h-0 이 필요하다 — 없으면
                flex 자식의 최소 크기가 콘텐츠 높이가 되어 overflow 가 안 걸리고, 탭마다
                콘텐츠 높이만큼 패널이 늘었다 줄었다 한다.
                lg 미만(세로 스택)에서는 위 열에 그런 정해진 높이가 없어 이 트릭이 무력하다 —
                두 탭의 바디 최소 높이를 min-h-96 으로 맞춰, 내용이 짧은 탭으로 바꿔도
                레이아웃이 그만큼 줄어들지 않게 한다. */}
            <div className="flex min-h-96 flex-1 flex-col overflow-y-auto p-6 lg:min-h-0">
              {activeTab === 'SESSION' ? (
                <SessionPlanPanel
                  meetingId={meetingId}
                  projectId={projectId}
                  readOnly={hasStarted || !isInvited}
                />
              ) : (
                <ReferenceDocumentsPanel meetingId={meetingId} readOnly={!isInvited} />
              )}
            </div>
          </div>
        </div>
      </div>

      {/* ── 푸터: 메인 섹션 하단에 고정된 액션 바 ── */}
      <EntryActionBar
        canJoin={canJoin}
        minutesLeft={minutesLeft}
        isInvited={isInvited}
        participants={participants}
        meetingStatus={meeting?.status}
        onJoin={handleJoin}
      />
    </div>
  );
}
