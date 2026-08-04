'use client';

import { useParams } from 'next/navigation';

import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { useEndedMeetings } from '@/hooks/useEndedMeetings';
import { useMinutes } from '@/hooks/useMinutes';

import { MinutesSection } from './components/MinutesSection';
import { TranscriptSection } from './components/TranscriptSection';

/** 종료된 회의 하나의 회의록 페이지 — 대화 로그를 보여주고, 이를 바탕으로 AI 회의록을 만든다. */
export default function MeetingMinutesPage() {
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();
  const { data: endedMeetings = [] } = useEndedMeetings(projectId);
  const { data: minutes } = useMinutes(meetingId);

  // 회의 상세 API 는 참가자 전용(403)이라 쓰지 않는다 — 회의록은 프로젝트 멤버 전체가 본다.
  // 제목은 종료 목록 캐시에서, 없으면 회의록 응답에서 얻는다.
  const title =
    endedMeetings.find((meeting) => String(meeting.id) === meetingId)?.title ??
    minutes?.title ??
    '회의록';

  return (
    <div className="flex h-full flex-col">
      <GlobalHeaderPortal slot="left">
        <h1 className="text-h3 min-w-0 truncate font-semibold">{title}</h1>
      </GlobalHeaderPortal>

      <div className="min-h-0 flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-(--content-max-width) px-6 py-8">
          <MinutesSection meetingId={meetingId} />
          <TranscriptSection meetingId={meetingId} />
        </div>
      </div>
    </div>
  );
}
