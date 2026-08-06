'use client';

import { EditorContent, useEditor } from '@tiptap/react';
import { FileX, Pencil, Trash2 } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';
import type { CSSProperties } from 'react';

import { Button, dialog, Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { DOCUMENT_CATEGORY_LABELS, useDocument } from '@/hooks/useDocuments';
import { useMember } from '@/hooks/useMember';
import { markdownToEditorHtml } from '@/lib/documentMarkdown';
import { useDocScaleStore } from '@/store/useDocScaleStore';

import { DocScaleControl } from '../components/DocScaleControl';
import { PathBreadcrumb } from '../components/PathBreadcrumb';
import { documentExtensions } from '../editorExtensions';

import { DeleteDocumentDialog } from './components/DeleteDocumentDialog';

// 읽기 전용 tiptap 렌더 — 저장 포맷은 마크다운(ADR 0017)이라 로드 시 HTML 로 바꾼다.
// 스키마를 거치므로 md 에 섞인 raw HTML 태그는 스키마 밖이면 버려진다.
function DocumentViewer({ content }: { content: string }) {
  const editor = useEditor({
    immediatelyRender: false,
    editable: false,
    extensions: documentExtensions,
    content: markdownToEditorHtml(content),
  });
  return <EditorContent editor={editor} />;
}

export default function DocumentDetailPage() {
  const router = useRouter();
  const { projectId, documentId } = useParams<{ projectId: string; documentId: string }>();
  const { data: doc, isLoading, isError } = useDocument(documentId);
  const { data: author } = useMember(doc?.authorId);
  const docScale = useDocScaleStore((state) => state.scale);

  if (isLoading) {
    return (
      <div className="flex h-full items-center justify-center">
        <Loader className="h-6 w-6" />
      </div>
    );
  }

  if (isError || !doc) {
    return (
      <div className="flex h-full flex-col items-center justify-center gap-4 p-8 text-center">
        <FileX size={40} className="text-text-muted" />
        <p className="text-text-secondary text-sm">
          문서를 찾을 수 없습니다. 삭제되었을 수 있습니다.
        </p>
        <Button
          variant="outline"
          onClick={() => router.replace(`/projects/${projectId}/documents`)}
        >
          문서 목록으로
        </Button>
      </div>
    );
  }

  return (
    <div className="flex h-full flex-col">
      {/* 브레드크럼은 전역 헤더 슬롯으로: 폴더 조각 클릭 시 탐색기가 그 폴더를 연 상태로 이동 */}
      <GlobalHeaderPortal slot="left">
        <PathBreadcrumb
          root={{ href: `/projects/${projectId}/documents` }}
          items={[
            ...(doc.folderPath ?? []).map((crumb) => ({
              id: crumb.id,
              name: crumb.name,
              type: 'FOLDER' as const,
              href: `/projects/${projectId}/documents?folder=${crumb.id}`,
            })),
            { id: doc.id, name: doc.title, type: 'DOCUMENT' as const, current: true },
          ]}
        />
      </GlobalHeaderPortal>

      {/* 문서 액션 — 흰 바탕에서 안 보이던 플로팅 버튼 대신 탐색기와 같은 헤더 ghost 버튼 */}
      <GlobalHeaderPortal slot="actions">
        <DocScaleControl />
        <Button
          size="sm"
          variant="ghost"
          className="flex gap-1.5"
          onClick={() => router.push(`/projects/${projectId}/documents/write?documentId=${doc.id}`)}
        >
          <Pencil size={14} /> 수정
        </Button>
        <Button
          size="sm"
          variant="ghost"
          className="text-error hover:bg-error/10 flex gap-1.5"
          onClick={() => dialog.open(<DeleteDocumentDialog doc={doc} />)}
        >
          <Trash2 size={14} /> 삭제
        </Button>
      </GlobalHeaderPortal>

      <div className="relative flex-1 overflow-x-hidden overflow-y-auto">
        {/* 노션식 본문 컬럼 — A4 용지 대신 흰 페이지 위 고정폭 텍스트 컬럼.
            doc-surface: 문서 배율의 경계. 안쪽 문서 스타일은 모두 이 글자 크기의 em 배수다 */}
        <article
          className="doc-surface mx-auto flex w-full max-w-(--content-max-width) flex-col px-6 py-12"
          style={{ '--doc-scale': docScale } as CSSProperties}
        >
          <h1 className="text-text-primary text-doc-title mb-4 font-bold break-all">
            {doc.title}
          </h1>

          {/* 문서 정보: 카테고리 · 작성자 · 작성/수정 일시 */}
          <div className="text-text-secondary mb-2 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
            <span className="bg-bg-tertiary text-text-primary rounded-full px-2.5 py-0.5">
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
    </div>
  );
}
