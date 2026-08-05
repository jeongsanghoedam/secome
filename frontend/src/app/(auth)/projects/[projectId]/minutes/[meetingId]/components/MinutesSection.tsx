'use client';

import { EditorContent, useEditor } from '@tiptap/react';
import { Pencil, Sparkles } from 'lucide-react';
import { useState } from 'react';

import { Button, Loader } from '@/components/common';
import { Minutes, useGenerateMinutes, useMinutes } from '@/hooks/useMinutes';
import { useTranscript } from '@/hooks/useTranscript';
import { markdownToEditorHtml } from '@/lib/documentMarkdown';

import { documentExtensions } from '../../../documents/editorExtensions';

import { MinutesEditor } from './MinutesEditor';

const updatedAtFormat = new Intl.DateTimeFormat('ko-KR', {
  dateStyle: 'long',
  timeStyle: 'short',
});

/** 읽기 전용 tiptap 렌더 — 문서 상세와 같은 방식. 저장 포맷은 마크다운(ADR 0017)이라 로드 시 변환한다 */
function MinutesViewer({ minutes, onEdit }: { minutes: Minutes; onEdit: () => void }) {
  const editor = useEditor(
    {
      immediatelyRender: false,
      editable: false,
      extensions: documentExtensions,
      content: markdownToEditorHtml(minutes.content),
    },
    // 수정 저장·충돌 재조회로 내용이 바뀌면 에디터를 다시 만든다
    [minutes.updatedAt],
  );

  return (
    <section>
      <div className="mb-4 flex items-center justify-between gap-4">
        <span className="text-text-muted text-xs">
          {updatedAtFormat.format(new Date(minutes.updatedAt))} 갱신
        </span>
        <Button variant="secondary" size="sm" className="gap-1.5" onClick={onEdit}>
          <Pencil size={14} /> 수정
        </Button>
      </div>
      <EditorContent editor={editor} />
    </section>
  );
}

/** 회의록 본문(tiptap 보기/편집) 또는 생성 CTA. 생성은 서버 AI 호출이라 최대 3분 걸린다. */
export function MinutesSection({
  meetingId,
  projectId,
  meetingTitle,
}: {
  meetingId: string;
  /** 완료 알림이 결과 화면으로 링크를 걸 때 쓴다 */
  projectId: string;
  meetingTitle?: string;
}) {
  const { data: minutes, isLoading, isError, refetch } = useMinutes(meetingId);
  const { data: transcript } = useTranscript(meetingId);
  const { mutate: generate, isPending } = useGenerateMinutes(meetingId, {
    projectId,
    meetingTitle,
  });
  const [isEditing, setIsEditing] = useState(false);

  // 로딩 중에도 자리를 잡아 둔다 — 늦게 끼어들면 화면이 덜컹인다(layout shift)
  if (isLoading) {
    return (
      <section>
        <div className="bg-bg-active h-24 animate-pulse rounded-lg" />
      </section>
    );
  }

  // 404(아직 없음)가 아닌 실패 — 없음으로 위장하고 생성 버튼을 보여주면 안 된다
  if (isError) {
    return (
      <section className="bg-bg-tertiary flex items-center justify-between gap-3 rounded-lg px-4 py-3">
        <p className="text-text-secondary text-sm">회의록을 불러오지 못했습니다.</p>
        <Button variant="secondary" size="sm" className="shrink-0" onClick={() => refetch()}>
          다시 시도
        </Button>
      </section>
    );
  }

  if (minutes) {
    return isEditing ? (
      <MinutesEditor meetingId={meetingId} minutes={minutes} onClose={() => setIsEditing(false)} />
    ) : (
      <MinutesViewer minutes={minutes} onEdit={() => setIsEditing(true)} />
    );
  }

  // 안내 문구용일 뿐 버튼을 막지 않는다 — 대화 기록이 아직 없으면 서버가
  // MINUTES_004 로 거절하고 토스트가 안내한다 (판정은 서버가 진실).
  const firstPage = transcript?.pages[0];
  const transcriptReady =
    firstPage !== undefined &&
    (firstPage.status === 'READY' || firstPage.status === 'PARTIAL') &&
    firstPage.utterances.length > 0;

  return (
    <section>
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
