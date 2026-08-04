'use client';

import { EditorContent, useEditor } from '@tiptap/react';
import { useState } from 'react';

import { Button } from '@/components/common';
import { Minutes, useUpdateMinutes } from '@/hooks/useMinutes';
import { markdownToEditorHtml, serializeDocumentMarkdown } from '@/lib/documentMarkdown';

import { documentExtensions } from '../../../documents/editorExtensions';
import { EditorToolbar } from '../../../documents/write/components/EditorToolbar';

/**
 * 회의록 편집 폼 — 제목 입력 + tiptap 본문. 문서 에디터와 같은 스키마·툴바를 쓴다.
 * 저장은 제목·본문 전체 교체(PATCH)이고, 본문은 마크다운으로 직렬화해 보낸다 (ADR 0017).
 */
export function MinutesEditor({
  meetingId,
  minutes,
  onClose,
}: {
  meetingId: string;
  minutes: Minutes;
  onClose: () => void;
}) {
  const [title, setTitle] = useState(minutes.title);
  const { mutate: update, isPending } = useUpdateMinutes(meetingId);

  const editor = useEditor({
    immediatelyRender: false,
    extensions: documentExtensions,
    content: markdownToEditorHtml(minutes.content),
  });

  const trimmed = title.trim();

  const save = () => {
    if (!editor || !trimmed) return;
    // 409(다른 사람이 먼저 수정)면 편집을 닫지 않는다 — 훅이 최신본을 다시 받아오고,
    // 사용자는 작성 중이던 내용을 보면서 다시 시도할 수 있다.
    update(
      { title: trimmed, content: serializeDocumentMarkdown(editor.state.doc) },
      { onSuccess: onClose },
    );
  };

  return (
    <section className="flex flex-col gap-3">
      <div className="flex items-center justify-between gap-3">
        <input
          value={title}
          onChange={(event) => setTitle(event.target.value)}
          aria-label="회의록 제목"
          placeholder="회의록 제목"
          className="border-border text-text-primary bg-bg-primary placeholder:text-text-muted min-w-0 flex-1 rounded-md border px-3 py-2 text-sm focus:outline-none"
        />
        <div className="flex shrink-0 gap-2">
          <Button variant="outline" size="sm" onClick={onClose}>
            취소
          </Button>
          <Button size="sm" disabled={!trimmed} isLoading={isPending} onClick={save}>
            저장
          </Button>
        </div>
      </div>

      <EditorToolbar editor={editor} />

      <div className="border-border min-h-64 rounded-md border px-4 py-3">
        <EditorContent editor={editor} />
      </div>
    </section>
  );
}
