'use client';

import { EditorContent, useEditor } from '@tiptap/react';
import { FileX, Pencil, Trash2 } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { Button, dialog, Loader, Tooltip } from '@/components/common';
import {
  DOCUMENT_CATEGORY_LABELS,
  folderChain,
  useDocument,
  useProjectTree,
} from '@/hooks/useDocuments';
import { useMember } from '@/hooks/useMember';

import { PathBreadcrumb } from '../components/PathBreadcrumb';
import { documentExtensions } from '../editorExtensions';

import { DeleteDocumentDialog } from './components/DeleteDocumentDialog';

// 읽기 전용 tiptap 렌더 — 스키마를 거치므로 저장된 HTML 을 그대로 주입하지 않는다
function DocumentViewer({ content }: { content: string }) {
  const editor = useEditor({
    immediatelyRender: false,
    editable: false,
    extensions: documentExtensions,
    content,
  });
  return <EditorContent editor={editor} />;
}

export default function DocumentDetailPage() {
  const router = useRouter();
  const { projectId, documentId } = useParams<{ projectId: string; documentId: string }>();
  const { data: doc, isLoading, isError } = useDocument(documentId);
  const { data: author } = useMember(doc?.authorId);
  const { data: tree = [] } = useProjectTree(projectId);

  const crumbs = doc?.folderId ? (folderChain(tree, doc.folderId) ?? []) : [];

  if (isLoading) {
    return (
      <div className="bg-bg-tertiary flex h-screen items-center justify-center">
        <Loader className="h-6 w-6" />
      </div>
    );
  }

  if (isError || !doc) {
    return (
      <div className="bg-bg-tertiary flex h-screen flex-col items-center justify-center gap-4 p-8 text-center">
        <FileX size={40} className="text-text-muted" />
        <p className="text-text-secondary text-sm">
          문서를 찾을 수 없습니다. 삭제되었을 수 있습니다.
        </p>
        <Button variant="outline" onClick={() => router.replace(`/projects/${projectId}/documents`)}>
          문서 목록으로
        </Button>
      </div>
    );
  }

  return (
    <div className="bg-bg-tertiary flex h-screen flex-col">
      {/* 탐색기와 동일한 헤더 바(높이 고정): 폴더 조각 클릭 시 탐색기가 그 폴더를 연 상태로 이동 */}
      <div className="border-border flex h-14 shrink-0 items-center justify-between gap-4 border-b px-6">
        <PathBreadcrumb
          root={{ href: `/projects/${projectId}/documents` }}
          items={[
            ...crumbs.map((crumb) => ({
              id: crumb.id,
              name: crumb.name,
              type: 'FOLDER' as const,
              href: `/projects/${projectId}/documents?folder=${crumb.id}`,
            })),
            { id: doc.id, name: doc.title, type: 'DOCUMENT' as const, current: true },
          ]}
        />
      </div>

      <div className="relative flex-1 overflow-x-hidden overflow-y-auto p-6">
        {/* 작성 페이지와 같은 A4 용지 */}
        <article className="bg-bg-primary border-border relative z-10 mx-auto flex min-h-[1123px] w-[794px] flex-col rounded-none border px-16 py-20 shadow-[0_12px_48px_rgba(0,0,0,0.12)]">
        <h1 className="text-text-primary mb-4 text-center text-[40px] leading-tight font-bold break-all">
          {doc.title}
        </h1>

        {/* 문서 정보: 카테고리 · 작성자 · 작성/수정 일시 */}
        <div className="text-text-secondary mb-2 flex flex-wrap items-center justify-center gap-x-3 gap-y-1 text-xs">
          <span className="bg-bg-secondary text-text-primary rounded-full px-2.5 py-0.5">
            {DOCUMENT_CATEGORY_LABELS[doc.category] ?? doc.category}
          </span>
          <span>{author?.name || `작성자 #${doc.authorId}`}</span>
          <span>작성 {new Date(doc.createdAt).toLocaleString('ko-KR')}</span>
          {doc.updatedAt !== doc.createdAt && (
            <span>수정 {new Date(doc.updatedAt).toLocaleString('ko-KR')}</span>
          )}
        </div>

        <hr className="border-border mb-8" />

          <DocumentViewer content={doc.content} />
        </article>
      </div>

      {/* 우측 하단 플로팅 액션 (세로 정렬) */}
      <div className="fixed right-6 bottom-6 z-50 flex flex-col gap-3">
        <Tooltip content="문서 수정" position="left">
          <button
            type="button"
            onClick={() =>
              router.push(`/projects/${projectId}/documents/write?documentId=${doc.id}`)
            }
            aria-label="문서 수정"
            className="bg-bg-primary text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-12 w-12 items-center justify-center rounded-full shadow-md transition-colors"
          >
            <Pencil size={18} />
          </button>
        </Tooltip>
        <Tooltip content="문서 삭제" position="left">
          <button
            type="button"
            onClick={() => dialog.open(<DeleteDocumentDialog document={doc} />)}
            aria-label="문서 삭제"
            className="bg-bg-primary text-error hover:bg-error/10 flex h-12 w-12 items-center justify-center rounded-full shadow-md transition-colors"
          >
            <Trash2 size={18} />
          </button>
        </Tooltip>
      </div>
    </div>
  );
}
