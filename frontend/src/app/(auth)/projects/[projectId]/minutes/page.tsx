'use client';

import { Users } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { useEndedMeetings } from '@/hooks/useEndedMeetings';

const endedAtFormat = new Intl.DateTimeFormat('ko-KR', {
  dateStyle: 'long',
  timeStyle: 'short',
});

/** 회의록 아카이브 — 종료된 회의 목록. 행을 누르면 그 회의의 회의록 페이지로 간다. */
export default function MinutesListPage() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();
  const { data: meetings = [], isLoading } = useEndedMeetings(projectId);

  return (
    <div className="flex h-full flex-col">
      <GlobalHeaderPortal slot="left">
        <h1 className="text-h3 truncate font-semibold">회의록</h1>
      </GlobalHeaderPortal>

      {isLoading ? (
        <div className="flex flex-1 items-center justify-center">
          <Loader label="종료된 회의를 불러오는 중..." />
        </div>
      ) : meetings.length === 0 ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-text-muted text-sm">종료된 회의가 없습니다.</p>
        </div>
      ) : (
        <div className="min-h-0 flex-1 overflow-y-auto">
          <ul className="mx-auto w-full max-w-(--content-max-width) px-6 py-6">
            {meetings.map((meeting) => (
              <li key={meeting.id}>
                <button
                  type="button"
                  onClick={() => router.push(`/projects/${projectId}/minutes/${meeting.id}`)}
                  className="hover:bg-msg-hover border-border flex w-full items-center justify-between gap-4 rounded-md border-b px-2 py-4 text-left"
                >
                  <div className="min-w-0">
                    <p className="text-text-primary truncate text-sm font-semibold">
                      {meeting.title}
                    </p>
                    <p className="text-text-secondary mt-0.5 text-xs">
                      {endedAtFormat.format(new Date(meeting.endedAt))} 종료
                      {meeting.hostName ? ` · ${meeting.hostName}` : ''}
                    </p>
                  </div>
                  <span className="text-text-secondary flex shrink-0 items-center gap-1 text-xs">
                    <Users size={14} /> {meeting.participantCount}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
