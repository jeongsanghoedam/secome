'use client';

import { Room } from 'livekit-client';
import { PhoneForwarded, Play, Square } from 'lucide-react';

import { Button, Dialog, dialog } from '@/components/common';
import { Session } from '@/hooks/useMeetingSessions';
import { useSessionProgress } from '@/hooks/useSessionProgress';

import { SessionListDialog } from './SessionListDialog';
import { BreakTimer, SessionTimer } from './SessionTimer';

export function MeetingHeader({
  meetingId,
  title,
  isHost,
  room,
  connected,
  onEndMeeting,
}: {
  meetingId: string;
  title: string | undefined;
  isHost: boolean;
  room: Room | null;
  connected: boolean;
  onEndMeeting: () => void;
}) {
  const {
    data: progress,
    isLoading: progressLoading,
    startSession,
    endSession,
    isMutating,
  } = useSessionProgress(meetingId, room, connected);

  const current = progress?.current ?? null;
  const next = progress?.next ?? null;

  const confirmEndMeeting = () => {
    dialog.open(
      <Dialog>
        <Dialog.Header>회의 종료</Dialog.Header>
        <Dialog.Body>정말 회의를 종료하시겠습니까? 참여 중인 모든 인원이 퇴장됩니다.</Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={() => dialog.close()}>
            취소
          </Button>
          <Button
            variant="danger"
            onClick={() => {
              dialog.close();
              onEndMeeting();
            }}
          >
            종료하기
          </Button>
        </Dialog.Footer>
      </Dialog>,
    );
  };

  const confirmStartSession = (target: Session) => {
    dialog.open(
      <Dialog>
        <Dialog.Header>세션 시작</Dialog.Header>
        <Dialog.Body>
          &lsquo;{target.topic}&rsquo; 세션을 시작하시겠습니까? ({target.durationMinutes}분)
        </Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={() => dialog.close()}>
            취소
          </Button>
          <Button
            onClick={() => {
              dialog.close();
              startSession(target.id);
            }}
          >
            시작하기
          </Button>
        </Dialog.Footer>
      </Dialog>,
    );
  };

  const confirmEndSession = (target: Session) => {
    dialog.open(
      <Dialog>
        <Dialog.Header>세션 종료</Dialog.Header>
        <Dialog.Body>
          &lsquo;{target.topic}&rsquo; 세션을 종료하시겠습니까? 종료하면 브레이크 타임이
          시작됩니다.
        </Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={() => dialog.close()}>
            취소
          </Button>
          <Button
            onClick={() => {
              dialog.close();
              endSession(target.id);
            }}
          >
            종료하기
          </Button>
        </Dialog.Footer>
      </Dialog>,
    );
  };

  const openSessionList = () => dialog.open(<SessionListDialog meetingId={meetingId} />);

  return (
    <div className="bg-bg-primary border-border z-20 flex h-16 shrink-0 items-center justify-between gap-4 border-b px-6">
      {/* 왼쪽: 회의 제목 */}
      <span className="text-text-primary shrink-0 text-sm font-semibold">{title ?? '회의'}</span>

      {/* 가운데: 세션 진행 상태. 클릭하면 세션 목록 다이얼로그 */}
      <div className="flex min-w-0 flex-1 justify-center">
        {progressLoading ? (
          <div className="bg-bg-active h-4 w-48 animate-pulse rounded" />
        ) : !progress || progress.total === 0 ? (
          <span className="text-text-secondary text-xs">진행할 세션이 없습니다</span>
        ) : (
          <button
            type="button"
            onClick={openSessionList}
            className="hover:bg-bg-hover flex min-w-0 flex-col items-center rounded-md px-3 py-1 transition-colors"
          >
            {current ? (
              <>
                <div className="flex min-w-0 max-w-full items-center gap-3">
                  <span className="text-text-secondary shrink-0 text-xs">
                    세션 {progress.currentOrder}/{progress.total}
                  </span>
                  <span className="text-text-primary truncate text-sm font-medium">
                    {current.topic}
                  </span>
                  {current.startedAt && (
                    <SessionTimer
                      startedAt={current.startedAt}
                      durationMinutes={current.durationMinutes}
                      serverOffsetMs={progress.serverOffsetMs}
                    />
                  )}
                </div>
                {current.goals.length > 0 && (
                  <span className="text-text-secondary max-w-full truncate text-xs">
                    {current.goals.join(' · ')}
                  </span>
                )}
              </>
            ) : next ? (
              <div className="flex min-w-0 max-w-full items-center gap-3">
                <span className="text-text-secondary shrink-0 text-xs">브레이크 타임</span>
                <BreakTimer />
                <span className="text-text-muted truncate text-xs">다음: {next.topic}</span>
              </div>
            ) : (
              <span className="text-text-secondary text-xs">모든 세션 종료</span>
            )}
          </button>
        )}
      </div>

      {/* 오른쪽(호스트 전용): 진행 상태에 따라 하나의 버튼이 역할을 바꾼다 —
          세션 진행 중엔 종료, 브레이크엔 다음 세션 시작, 남은 세션이 없으면 회의 종료 */}
      <div className="flex shrink-0 items-center gap-3">
        {isHost &&
          !progressLoading &&
          (current ? (
            <Button
              variant="outline"
              size="sm"
              onClick={() => confirmEndSession(current)}
              isLoading={isMutating}
              className="gap-1.5"
            >
              <Square size={14} />
              세션 종료
            </Button>
          ) : next ? (
            <Button
              size="sm"
              onClick={() => confirmStartSession(next)}
              isLoading={isMutating}
              className="gap-1.5"
            >
              <Play size={14} />
              세션 시작
            </Button>
          ) : (
            <Button variant="danger" size="sm" onClick={confirmEndMeeting} className="gap-1.5">
              <PhoneForwarded size={14} />
              회의 종료
            </Button>
          ))}
      </div>
    </div>
  );
}
