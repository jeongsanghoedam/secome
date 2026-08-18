'use client';

import { Clock, Target } from 'lucide-react';

import { Badge, Dialog, Loader } from '@/components/common';
import { SessionStatus, useMeetingSessions } from '@/hooks/useMeetingSessions';

const STATUS_BADGE: Record<SessionStatus, { label: string; variant: 'outline' | 'success' | 'default' }> = {
  NOT_STARTED: { label: '대기', variant: 'outline' },
  IN_PROGRESS: { label: '진행 중', variant: 'success' },
  ENDED: { label: '종료', variant: 'default' },
};

/** 회의 중 아젠다 전체를 훑어보는 읽기 전용 목록. 편집은 entry 페이지의 몫이다. */
export function SessionListDialog({ meetingId }: { meetingId: string }) {
  const { data, isLoading } = useMeetingSessions(meetingId);

  return (
    <Dialog>
      <Dialog.Header>세션 목록</Dialog.Header>
      <Dialog.Body className="pt-0">
        {isLoading ? (
          <div className="flex justify-center py-8">
            <Loader label="세션을 불러오는 중" />
          </div>
        ) : !data || data.sessions.length === 0 ? (
          <p className="text-text-muted py-8 text-center text-sm">등록된 세션이 없습니다.</p>
        ) : (
          <ul className="flex flex-col gap-3">
            {data.sessions.map((session, idx) => (
              <li key={session.id} className="border-border rounded-lg border p-4">
                <div className="mb-2 flex items-center justify-between gap-2">
                  <div className="flex min-w-0 items-center gap-2">
                    <span className="text-text-muted shrink-0 text-xs">세션 {idx + 1}</span>
                    <h4 className="text-text-primary truncate text-sm font-semibold">
                      {session.topic}
                    </h4>
                  </div>
                  <div className="flex shrink-0 items-center gap-2">
                    <span className="text-text-secondary flex items-center gap-1 text-xs">
                      <Clock size={11} /> {session.durationMinutes}분
                    </span>
                    <Badge variant={STATUS_BADGE[session.status].variant}>
                      {STATUS_BADGE[session.status].label}
                    </Badge>
                  </div>
                </div>
                {session.goals.length > 0 && (
                  <ul className="flex flex-col gap-1">
                    {session.goals.map((goal, i) => (
                      <li key={i} className="text-text-secondary flex items-start gap-1.5 text-xs">
                        <Target size={10} className="mt-0.5 shrink-0" />
                        {goal}
                      </li>
                    ))}
                  </ul>
                )}
              </li>
            ))}
          </ul>
        )}
      </Dialog.Body>
    </Dialog>
  );
}
