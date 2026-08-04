'use client';

import { Fragment, useMemo } from 'react';

import { Loader } from '@/components/common';
import { useMeetingSessions } from '@/hooks/useMeetingSessions';
import { useTranscript } from '@/hooks/useTranscript';

const timeFormat = new Intl.DateTimeFormat('ko-KR', {
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
});

/** 대화 로그 — 발언자 없음(방 전체를 한 트랙으로 녹음). 안건이 바뀌는 지점에 세션 제목을 단다. */
export function TranscriptSection({ meetingId }: { meetingId: string }) {
  const { data: transcript, isLoading } = useTranscript(meetingId);
  // 세션 조회는 회의 참가자 전용이라 비참가 팀원에게는 403 — 그때는 안건 제목 없이 로그만 보여준다.
  const { data: sessionsData } = useMeetingSessions(meetingId);

  const topicById = useMemo(() => {
    const sessions = sessionsData?.sessions ?? [];
    return new Map(sessions.map((session, index) => [session.id, `${index + 1}. ${session.topic}`]));
  }, [sessionsData]);

  if (isLoading) {
    return (
      <div className="flex justify-center py-12">
        <Loader label="대화 로그를 불러오는 중..." />
      </div>
    );
  }

  if (!transcript) {
    return (
      <p className="text-text-secondary py-12 text-center text-sm">
        대화 로그를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.
      </p>
    );
  }

  const { status, utterances } = transcript;

  return (
    <section>
      <h2 className="mb-4 text-lg font-semibold">대화 로그</h2>

      {(status === 'PENDING' || status === 'PROCESSING') && (
        <div className="bg-bg-tertiary text-text-secondary mb-4 flex items-center gap-2 rounded-lg px-4 py-3 text-sm">
          <Loader size={14} />
          대화 로그를 처리하고 있습니다 — 회의 종료 후 녹음 변환에 시간이 걸려요.
        </div>
      )}
      {status === 'PARTIAL' && (
        <div className="bg-warning/10 text-warning mb-4 rounded-lg px-4 py-3 text-sm">
          일부 세션의 대화 로그가 유실되어 복구할 수 없습니다. 남은 기록만 표시합니다.
        </div>
      )}
      {status === 'FAILED' && (
        <div className="bg-error/10 text-error rounded-lg px-4 py-3 text-sm">
          대화 로그를 복구할 수 없습니다 — 녹음 변환이 모두 실패했습니다.
        </div>
      )}

      {status === 'READY' && utterances.length === 0 && (
        <p className="text-text-secondary py-8 text-center text-sm">기록된 발언이 없습니다.</p>
      )}

      <div>
        {utterances.map((utterance, index) => {
          const previous = utterances[index - 1];
          const isNewAgenda = !previous || previous.agendaItemId !== utterance.agendaItemId;
          const topic = topicById.get(utterance.agendaItemId);
          return (
            <Fragment key={utterance.utteranceId}>
              {isNewAgenda && topic && (
                <h3 className="text-text-secondary border-border mt-6 mb-2 border-b pb-1 text-sm font-semibold first:mt-0">
                  {topic}
                </h3>
              )}
              <div className="flex gap-3 py-1">
                <span className="text-text-muted shrink-0 pt-0.5 text-xs">
                  {timeFormat.format(new Date(utterance.startedAt))}
                </span>
                <p className="text-text-primary text-sm leading-relaxed break-words">
                  {utterance.text}
                </p>
              </div>
            </Fragment>
          );
        })}
      </div>
    </section>
  );
}
