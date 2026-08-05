'use client';

import { useParams, usePathname, useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useRef } from 'react';

import { Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { useEndedMeetings } from '@/hooks/useEndedMeetings';
import { useMinutes } from '@/hooks/useMinutes';

import { MinutesSection } from './components/MinutesSection';
import { RevisionTab } from './components/RevisionTab';
import { TranscriptSection } from './components/TranscriptSection';

type Tab = 'MINUTES' | 'TRANSCRIPT' | 'REVISION';

const TAB_PARAM: Record<string, Tab> = { transcript: 'TRANSCRIPT', revision: 'REVISION' };

/**
 * 종료된 회의 하나의 회의록 페이지 — 회의록/대화 로그/문서 갱신을 탭으로 나눈다.
 *
 * 시작 탭은 URL 이 정한다: 회의 종료 직후 라우팅은 `?tab=transcript` 를 붙여
 * 대화 로그부터(회의록은 아직 없을 때가 많다), 회의록 목록에서 들어오면
 * 파라미터 없이 회의록부터 보여준다.
 */
function MinutesDetail() {
  const router = useRouter();
  const pathname = usePathname();
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();
  const tab: Tab = TAB_PARAM[useSearchParams().get('tab') ?? ''] ?? 'MINUTES';

  const { data: endedMeetings = [], isLoading: meetingsLoading } = useEndedMeetings(projectId);
  const { data: minutes, isLoading: minutesLoading } = useMinutes(meetingId);

  const scrollRef = useRef<HTMLDivElement>(null);

  const setTab = (next: Tab) => {
    const param =
      next === 'TRANSCRIPT' ? '?tab=transcript' : next === 'REVISION' ? '?tab=revision' : '';
    // replace — 탭 전환이 뒤로가기 히스토리를 쌓지 않게 한다
    router.replace(`${pathname}${param}`, { scroll: false });
    // 탭들이 스크롤 컨테이너를 공유한다 — 긴 로그를 내려본 채 전환하면 빈 화면이 보인다
    scrollRef.current?.scrollTo(0, 0);
  };

  // 회의 상세 API 는 참가자 전용(403)이라 쓰지 않는다 — 회의록은 프로젝트 멤버 전체가 본다.
  // 제목은 종료 목록 캐시에서, 없으면 회의록 응답에서 얻는다.
  const title =
    endedMeetings.find((meeting) => String(meeting.id) === meetingId)?.title ?? minutes?.title;

  const tabClass = (active: boolean) =>
    `border-b-2 px-2 pb-3 text-sm font-medium transition-colors ${
      active
        ? 'border-text-primary text-text-primary'
        : 'text-text-muted hover:text-text-secondary border-transparent'
    }`;

  return (
    <div className="flex h-full flex-col">
      <GlobalHeaderPortal slot="left">
        {title ? (
          <h1 className="text-h3 min-w-0 truncate font-semibold">{title}</h1>
        ) : meetingsLoading || minutesLoading ? (
          // '회의록' 같은 대체 제목을 먼저 보여주면 진짜 제목이 소리 없이 갈아끼워진다
          <div className="bg-bg-active h-5 w-40 animate-pulse rounded" />
        ) : (
          <h1 className="text-h3 min-w-0 truncate font-semibold">회의록</h1>
        )}
      </GlobalHeaderPortal>

      <div ref={scrollRef} className="min-h-0 flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-(--content-max-width) px-6 py-8">
          <div className="border-border mb-6 flex border-b">
            <button className={tabClass(tab === 'MINUTES')} onClick={() => setTab('MINUTES')}>
              회의록
            </button>
            <button
              className={`ml-4 ${tabClass(tab === 'TRANSCRIPT')}`}
              onClick={() => setTab('TRANSCRIPT')}
            >
              대화 로그
            </button>
            {/* 문서 갱신은 회의록이 근거다 — 회의록이 생성된 뒤에만 탭이 열린다 */}
            {minutes && (
              <button
                className={`ml-4 ${tabClass(tab === 'REVISION')}`}
                onClick={() => setTab('REVISION')}
              >
                문서 갱신
              </button>
            )}
          </div>

          {/* 탭 모두 마운트 유지 — 전환할 때 transcript 전량 재조회(느림)를 피하고 갱신 폴링도 이어진다 */}
          <div className={tab === 'MINUTES' ? '' : 'hidden'}>
            <MinutesSection meetingId={meetingId} projectId={projectId} meetingTitle={title} />
          </div>
          <div className={tab === 'TRANSCRIPT' ? '' : 'hidden'}>
            <TranscriptSection meetingId={meetingId} />
          </div>
          <div className={tab === 'REVISION' ? '' : 'hidden'}>
            <RevisionTab projectId={projectId} meetingId={meetingId} />
          </div>
        </div>
      </div>
    </div>
  );
}

export default function MeetingMinutesPage() {
  // useSearchParams 는 Suspense 경계가 필요하다 (문서 탐색기와 같은 패턴)
  return (
    <Suspense
      fallback={
        <div className="flex h-full items-center justify-center">
          <Loader className="h-6 w-6" />
        </div>
      }
    >
      <MinutesDetail />
    </Suspense>
  );
}
