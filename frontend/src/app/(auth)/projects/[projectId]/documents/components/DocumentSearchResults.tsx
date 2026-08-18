'use client';

import { FileText, Folder } from 'lucide-react';
import { useRouter } from 'next/navigation';

import { Badge } from '@/components/common';
import { DOCUMENT_CATEGORY_LABELS } from '@/hooks/useDocuments';
import { splitHighlight, tokenize, type SearchResult } from '@/lib/documentSearch';
import { formatRelativeTime } from '@/lib/utils';

/** 맞은 구간만 강조한다. 배경을 칠하는 대신 굵게 — 목록 여러 줄에 형광펜이 깔리면 시끄럽다 */
export function Highlighted({ text, keyword }: { text: string; keyword: string }) {
  return (
    <>
      {splitHighlight(text, tokenize(keyword)).map((part, index) =>
        part.hit ? (
          <mark key={index} className="bg-transparent font-semibold text-(--color-badge)">
            {part.text}
          </mark>
        ) : (
          <span key={index}>{part.text}</span>
        ),
      )}
    </>
  );
}

/**
 * 검색·필터가 걸린 동안 아이콘 그리드를 대신하는 결과 목록.
 *
 * 타일이 아니라 행이다 — 같은 제목이 여러 폴더에 있을 수 있어 **경로**를 함께 보여줘야 하고,
 * 카테고리·수정 시각까지 한 줄에 담으려면 세로 목록이 맞다.
 */
export function DocumentSearchResults({
  result,
  keyword,
  basePath,
  hrefOfFolder,
}: {
  result: SearchResult;
  keyword: string;
  basePath: string;
  hrefOfFolder: (id: string) => string;
}) {
  const router = useRouter();
  const { folders, documents } = result;

  if (folders.length === 0 && documents.length === 0) {
    return (
      <div className="flex flex-1 flex-col items-center justify-center gap-2 p-8 text-center">
        <p className="text-text-secondary text-sm break-keep">검색 결과가 없습니다.</p>
        <p className="text-text-muted text-xs break-keep">
          이름의 일부만 넣어 보거나 카테고리를 전체로 되돌려 보세요.
        </p>
      </div>
    );
  }

  return (
    <div className="min-h-0 flex-1 overflow-y-auto py-1">
      {folders.map((folder) => (
        <button
          key={folder.id}
          type="button"
          onClick={() => router.push(hrefOfFolder(folder.id))}
          className="hover:bg-msg-hover flex w-full items-center gap-3 px-4 py-2 text-left transition-colors"
        >
          <Folder size={16} className="text-warning fill-warning/20 shrink-0" />
          <span className="min-w-0 flex-1">
            <span className="text-text-primary block truncate text-sm">
              <Highlighted text={folder.name} keyword={keyword} />
            </span>
            <span className="text-text-muted block truncate text-xs">
              {folder.path || '문서'} · 폴더
            </span>
          </span>
        </button>
      ))}

      {documents.map((document) => (
        <button
          key={document.id}
          type="button"
          onClick={() => router.push(`${basePath}/${document.id}`)}
          className="hover:bg-msg-hover flex w-full items-center gap-3 px-4 py-2 text-left transition-colors"
        >
          <FileText size={16} className="text-badge shrink-0" />
          <span className="min-w-0 flex-1">
            <span className="text-text-primary block truncate text-sm">
              <Highlighted text={document.title} keyword={keyword} />
            </span>
            <span className="text-text-muted block truncate text-xs">
              {document.path || '문서'} · {formatRelativeTime(document.updatedAt)} 수정
            </span>
          </span>
          <Badge variant="outline" className="shrink-0">
            {DOCUMENT_CATEGORY_LABELS[document.category] ?? '기타'}
          </Badge>
        </button>
      ))}
    </div>
  );
}
