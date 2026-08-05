'use client';

import { FileText, Plus, Users } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { Button, dialog, Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { CreateMeetingDialog } from '@/components/meeting/CreateMeetingDialog';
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
        {/* 아이콘은 사이드바 항목과 같은 것을 쓰고, 색은 옆 텍스트를 따라간다(색을 지정하지 않는다) */}
        <h1 className="text-h3 flex min-w-0 items-center gap-2 font-semibold">
          <FileText size={16} className="shrink-0" />
          <span className="truncate">회의록</span>
        </h1>
      </GlobalHeaderPortal>

      {isLoading ? (
        <div className="flex flex-1 items-center justify-center">
          <Loader label="종료된 회의를 불러오는 중..." />
        </div>
      ) : meetings.length === 0 ? (
        // 회의록은 종료된 회의에서만 나온다 — 다음 행동은 "회의를 연다"
        <div className="flex flex-1 flex-col items-center justify-center gap-4">
          <p className="text-text-secondary text-sm">
            종료된 회의가 없습니다. 회의를 열면 첫 회의록을 만들 수 있어요.
          </p>
          <Button
            className="flex gap-1.5"
            onClick={() => dialog.open(<CreateMeetingDialog projectId={projectId} />)}
          >
            <Plus size={16} /> 회의 만들기
          </Button>
        </div>
      ) : (
        <div className="min-h-0 flex-1 overflow-y-auto">
          <ul className="mx-auto w-full max-w-(--content-max-width) px-6 py-6">
            {meetings.map((meeting) => (
              <li key={meeting.id}>
                <button
                  type="button"
                  onClick={() => router.push(`/projects/${projectId}/minutes/${meeting.id}`)}
                  className="hover:bg-msg-hover border-border flex w-full items-center justify-between gap-4 border-b px-2 py-4 text-left"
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
