'use client';

import { EditorContent, useEditor } from '@tiptap/react';
import { ArrowLeft, Check } from 'lucide-react';
import { useParams, useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useEffect, useRef, useState, type CSSProperties } from 'react';

import { Button, dialog, Loader, toast, Tooltip } from '@/components/common';
import { DOCUMENT_TITLE_MAX_LENGTH, DocumentDetail, useDocument } from '@/hooks/useDocuments';
import { markdownToEditorHtml, serializeDocumentMarkdown } from '@/lib/documentMarkdown';
import { useDocScaleStore } from '@/store/useDocScaleStore';

import { documentExtensions } from '../editorExtensions';

import { EditorToolbar } from './components/EditorToolbar';
import { LeaveWriteDialog } from './components/LeaveWriteDialog';
import { SaveDocumentDialog } from './components/SaveDocumentDialog';

function WriteEditor({ initial }: { initial?: DocumentDetail }) {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();
  const isEdit = !!initial;

  const [title, setTitle] = useState(initial?.title ?? '');
  // 저장하지 않은 변경이 있는지. 저장이 끝나면 풀린다.
  const [dirty, setDirty] = useState(false);
  const scrollRef = useRef<HTMLDivElement>(null);
  const docScale = useDocScaleStore((state) => state.scale);

  const editor = useEditor({
    immediatelyRender: false,
    extensions: documentExtensions,
    // 저장 포맷은 마크다운(ADR 0017) — 에디터에 넣기 전에 HTML 로 바꾼다
    content: initial ? markdownToEditorHtml(initial.content) : '',
    onUpdate: () => setDirty(true),
    editorProps: {
      attributes: {
        class: 'h-full focus:outline-none',
      },
    },
  });

  // 새로고침·탭 닫기·주소창 이동을 막는다. 앱 안에서의 이동은 아래 handleBack 이 맡는다.
  useEffect(() => {
    if (!dirty) return;

    const warn = (event: BeforeUnloadEvent) => {
      event.preventDefault();
      // 구형 브라우저는 preventDefault 만으로는 확인창을 띄우지 않는다.
      event.returnValue = '';
    };
    window.addEventListener('beforeunload', warn);
    return () => window.removeEventListener('beforeunload', warn);
  }, [dirty]);

  const leaveToList = () => router.push(`/projects/${projectId}/documents`);

  const handleBack = () => {
    if (!dirty) {
      leaveToList();
      return;
    }
    dialog.open(<LeaveWriteDialog onLeave={leaveToList} />);
  };

  const handleComplete = () => {
    if (!title.trim()) {
      toast.error('제목을 입력해주세요.');
      return;
    }
    if (!editor || editor.isEmpty) {
      toast.error('내용을 입력해주세요.');
      return;
    }

    dialog.open(
      <SaveDocumentDialog
        projectId={projectId}
        initial={initial}
        title={title.trim()}
        content={serializeDocumentMarkdown(editor.state.doc)}
        onSaved={() => setDirty(false)}
      />,
    );
  };

  return (
    <div
      ref={scrollRef}
      className="bg-bg-primary relative h-screen overflow-x-hidden overflow-y-auto p-6"
    >
      <div className="relative mx-auto max-w-4xl">
        <div className="fixed top-6 left-6 z-50">
          <Tooltip content="문서 목록으로" position="right">
            <button
              type="button"
              onClick={handleBack}
              className="bg-bg-primary text-text-secondary border-border hover:bg-msg-hover hover:text-text-primary flex h-10 w-10 items-center justify-center rounded-full border transition-colors"
              aria-label="문서 목록으로"
            >
              <ArrowLeft size={20} />
            </button>
          </Tooltip>
        </div>

        <div className="fixed right-6 bottom-6 z-50">
          <Button className="flex gap-1.5" onClick={handleComplete}>
            <Check size={16} /> {isEdit ? '수정 완료' : '작성 완료'}
          </Button>
        </div>

        <div className="relative mt-4 flex items-start gap-6">
          {/* 노션식 플랫 에디터 — A4 용지 대신 흰 페이지 위 고정폭 컬럼.
              읽기 화면과 같은 문서 배율을 쓴다 — 다르면 저장하고 나갈 때 크기가 튄다 */}
          <div
            className="doc-surface mx-auto flex min-h-full w-full max-w-(--content-max-width) shrink-0 cursor-text flex-col px-6 py-12"
            style={{ '--doc-scale': docScale } as CSSProperties}
            onClick={() => {
              if (editor && !editor.isFocused) {
                editor.commands.focus('end');
              }
            }}
          >
            <input
              type="text"
              placeholder="제목 없는 문서"
              maxLength={DOCUMENT_TITLE_MAX_LENGTH}
              value={title}
              onChange={(e) => {
                setTitle(e.target.value);
                setDirty(true);
              }}
              className="text-text-primary placeholder:text-text-muted text-doc-title mb-8 w-full cursor-text bg-transparent font-bold outline-none"
              onClick={(e) => e.stopPropagation()}
            />
            <EditorContent editor={editor} className="flex-1" />
          </div>

          {/* 툴바 영역 (lg 미만: 하단 플로팅, lg 이상: 우측 플로팅) */}
          <div className="fixed bottom-6 left-1/2 z-50 -translate-x-1/2 lg:absolute lg:top-0 lg:bottom-auto lg:left-full lg:ml-6 lg:h-full lg:translate-x-0">
            <EditorToolbar editor={editor} scrollContainerRef={scrollRef} />
          </div>
        </div>
      </div>
    </div>
  );
}

function WritePageInner() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();
  const documentId = useSearchParams().get('documentId');
  const { data: doc, isLoading, isError } = useDocument(documentId ?? undefined);

  if (documentId && isLoading) {
    return (
      <div className="flex h-screen items-center justify-center">
        <Loader className="h-6 w-6" />
      </div>
    );
  }

  if (documentId && (isError || !doc)) {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-4">
        <p className="text-text-secondary text-sm">수정할 문서를 불러오지 못했습니다.</p>
        <Button
          variant="outline"
          onClick={() => router.replace(`/projects/${projectId}/documents`)}
        >
          문서 목록으로
        </Button>
      </div>
    );
  }

  // key 로 생성/수정 전환 시 에디터 상태를 새로 마운트한다
  return <WriteEditor key={documentId ?? 'new'} initial={doc} />;
}

export default function DocumentWritePage() {
  return (
    <Suspense
      fallback={
        <div className="flex h-screen items-center justify-center">
          <Loader className="h-6 w-6" />
        </div>
      }
    >
      <WritePageInner />
    </Suspense>
  );
}
