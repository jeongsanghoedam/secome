'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { EditorContent, useEditor } from '@tiptap/react';
import { ArrowLeft, Check } from 'lucide-react';
import { useParams, useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useState } from 'react';

import { Button, Loader, toast, Tooltip } from '@/components/common';
import {
  DOC_ERROR_MESSAGES,
  DOCUMENT_QUERY_KEY,
  DocumentCategory,
  DocumentDetail,
  TREE_QUERY_KEY,
  useDocument,
} from '@/hooks/useDocuments';
import { api, ApiError } from '@/lib/api';

import { documentExtensions } from '../editorExtensions';

import { EditorToolbar } from './components/EditorToolbar';
import { SaveDocumentDialog } from './components/SaveDocumentDialog';

interface DocumentSaveResponse {
  id: string;
}

function WriteEditor({ initial }: { initial?: DocumentDetail }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { projectId } = useParams<{ projectId: string }>();
  const isEdit = !!initial;

  const [title, setTitle] = useState(initial?.title ?? '');
  const [saveOpen, setSaveOpen] = useState(false);

  const editor = useEditor({
    immediatelyRender: false,
    extensions: documentExtensions,
    content: initial?.content ?? '<p></p>',
    editorProps: {
      attributes: {
        class: 'h-full focus:outline-none',
      },
    },
  });

  const { mutate: saveDocument, isPending: saving } = useMutation({
    mutationFn: ({ category, folderId }: { category: DocumentCategory; folderId?: string }) => {
      const body = { category, title: title.trim(), content: editor?.getHTML() ?? '' };
      return isEdit
        ? api.put<DocumentSaveResponse>(`/api/projects/${projectId}/documents/${initial.id}`, body)
        : api.post<DocumentSaveResponse>(`/api/projects/${projectId}/documents`, {
            ...body,
            folderId,
          });
    },
    onSuccess: (saved) => {
      queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
      if (isEdit) {
        queryClient.invalidateQueries({ queryKey: DOCUMENT_QUERY_KEY(initial.id) });
      }
      toast.success(isEdit ? '문서를 수정했습니다.' : '문서를 저장했습니다.');
      router.replace(`/projects/${projectId}/documents/${isEdit ? initial.id : saved.id}`);
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(DOC_ERROR_MESSAGES[code] ?? '문서 저장에 실패했습니다.');
    },
  });

  const handleComplete = () => {
    if (!title.trim()) {
      toast.error('제목을 입력해주세요.');
      return;
    }
    setSaveOpen(true);
  };

  return (
    <div
      id="document-scroll-container"
      className="bg-bg-tertiary relative h-screen overflow-x-hidden overflow-y-auto p-6"
    >
      <div className="relative mx-auto max-w-4xl">
        <div className="fixed top-6 left-6 z-50">
          <Tooltip content="문서 목록으로" position="right">
            <button
              type="button"
              onClick={() => router.push(`/projects/${projectId}/documents`)}
              className="bg-bg-primary text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-10 w-10 items-center justify-center rounded-full shadow-md transition-colors"
              aria-label="문서 목록으로"
            >
              <ArrowLeft size={20} />
            </button>
          </Tooltip>
        </div>

        <div className="fixed right-6 bottom-6 z-50">
          <Button className="flex gap-1.5 shadow-md" onClick={handleComplete}>
            <Check size={16} /> {isEdit ? '수정 완료' : '작성 완료'}
          </Button>
        </div>

        <div className="relative mt-4 flex items-start gap-6">
          {/* A4 용지 스타일 에디터 컨텐츠 */}
          <div
            className="bg-bg-primary border-border relative z-10 mx-auto flex min-h-[1123px] w-[794px] shrink-0 cursor-text flex-col rounded-none border px-16 py-20 shadow-[0_12px_48px_rgba(0,0,0,0.12)]"
            onClick={() => {
              if (editor && !editor.isFocused) {
                editor.commands.focus('end');
              }
            }}
          >
            <input
              type="text"
              placeholder="제목 없는 문서"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="text-text-primary placeholder:text-text-muted mb-8 w-full cursor-text bg-transparent text-center text-[40px] leading-tight font-bold outline-none"
              onClick={(e) => e.stopPropagation()}
            />
            <EditorContent editor={editor} className="flex-1" />
          </div>

          {/* 툴바 영역 (lg 미만: 하단 플로팅, lg 이상: 우측 플로팅) */}
          <div className="fixed bottom-6 left-1/2 z-50 -translate-x-1/2 lg:absolute lg:top-0 lg:bottom-auto lg:left-full lg:ml-6 lg:h-full lg:translate-x-0">
            <EditorToolbar editor={editor} />
          </div>
        </div>
      </div>

      {saveOpen && (
        <SaveDocumentDialog
          projectId={projectId}
          isEdit={isEdit}
          initialCategory={initial?.category ?? 'PLANNING'}
          saving={saving}
          onSave={(category, folderId) => saveDocument({ category, folderId })}
          onClose={() => setSaveOpen(false)}
        />
      )}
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
