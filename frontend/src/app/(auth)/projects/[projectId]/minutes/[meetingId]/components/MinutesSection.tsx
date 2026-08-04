'use client';

import { Sparkles } from 'lucide-react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';

import { Button, Loader } from '@/components/common';
import { useGenerateMinutes, useMinutes } from '@/hooks/useMinutes';
import { useTranscript } from '@/hooks/useTranscript';

const updatedAtFormat = new Intl.DateTimeFormat('ko-KR', {
  dateStyle: 'long',
  timeStyle: 'short',
});

/** 회의록 본문 또는 생성 CTA. 생성은 서버 AI 호출이라 최대 3분 걸린다. */
export function MinutesSection({ meetingId }: { meetingId: string }) {
  const { data: minutes, isLoading } = useMinutes(meetingId);
  const { data: transcript } = useTranscript(meetingId);
  const { mutate: generate, isPending } = useGenerateMinutes(meetingId);

  // 아래 대화 로그 섹션의 로더가 화면을 채우므로 여기선 이중 로더를 만들지 않는다.
  if (isLoading) return null;

  if (minutes) {
    return (
      <section className="border-border mb-8 border-b pb-8">
        <div className="mb-4 flex items-baseline justify-between gap-4">
          <h2 className="text-lg font-semibold">회의록</h2>
          <span className="text-text-muted shrink-0 text-xs">
            {updatedAtFormat.format(new Date(minutes.updatedAt))} 갱신
          </span>
        </div>
        <div className="chat-markdown text-text-primary text-sm leading-relaxed break-words">
          <ReactMarkdown remarkPlugins={[remarkGfm]}>{minutes.content}</ReactMarkdown>
        </div>
      </section>
    );
  }

  // 안내 문구용일 뿐 버튼을 막지 않는다 — 대화 기록이 아직 없으면 서버가
  // MINUTES_004 로 거절하고 토스트가 안내한다 (판정은 서버가 진실).
  const transcriptReady =
    transcript !== undefined &&
    (transcript.status === 'READY' || transcript.status === 'PARTIAL') &&
    transcript.utterances.length > 0;

  return (
    <section className="border-border mb-8 border-b pb-8">
      <h2 className="mb-4 text-lg font-semibold">회의록</h2>
      {isPending ? (
        <div className="bg-bg-tertiary flex items-center gap-3 rounded-lg px-4 py-3">
          <Loader size={16} />
          <p className="text-text-secondary text-sm">
            AI가 회의록을 작성하고 있습니다 — 최대 3분 정도 걸릴 수 있어요.
          </p>
        </div>
      ) : (
        <div className="bg-bg-tertiary flex flex-col items-start gap-3 rounded-lg px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
          <p className="text-text-secondary text-sm">
            {transcriptReady
              ? '아직 회의록이 없습니다. 대화 로그를 바탕으로 AI 회의록을 만들 수 있어요.'
              : '대화 로그 처리가 끝나면 AI 회의록을 만들 수 있어요.'}
          </p>
          <Button size="sm" className="flex shrink-0 gap-1.5" onClick={() => generate()}>
            <Sparkles size={14} /> 회의록 생성
          </Button>
        </div>
      )}
    </section>
  );
}
