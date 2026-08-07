'use client';

import { Search, X } from 'lucide-react';

import { DOCUMENT_CATEGORY_LABELS, type DocumentCategory } from '@/hooks/useDocuments';

const CATEGORIES = Object.keys(DOCUMENT_CATEGORY_LABELS) as DocumentCategory[];

/**
 * 문서 탐색기의 검색·필터 줄.
 *
 * 검색은 프로젝트 전체를 훑는다(보고 있는 폴더로 좁히지 않는다) — 폴더 안에서 못 찾아
 * "왜 안 나오지"가 되는 편이 더 나쁘고, 결과마다 경로를 보여주므로 어디 있는지는 알 수 있다.
 */
export function DocumentSearchBar({
  keyword,
  onKeywordChange,
  category,
  onCategoryChange,
  categoryCounts,
}: {
  keyword: string;
  onKeywordChange: (keyword: string) => void;
  category: DocumentCategory | null;
  onCategoryChange: (category: DocumentCategory | null) => void;
  /** 키워드까지만 적용한 개수 — 고르기 전에 몇 건인지 보여준다 */
  categoryCounts: Record<DocumentCategory, number>;
}) {
  const total = CATEGORIES.reduce((sum, key) => sum + categoryCounts[key], 0);

  return (
    // 구분선을 두지 않는다 — 아래 그리드·목록과 배경이 같은 한 장의 표면으로 이어진다
    <div className="flex shrink-0 items-center gap-2 px-4 py-2.5">
      <select
        value={category ?? ''}
        onChange={(event) =>
          onCategoryChange((event.target.value || null) as DocumentCategory | null)
        }
        aria-label="카테고리 필터"
        className="border-border bg-bg-primary text-text-primary focus:border-text-primary shrink-0 rounded-(--radius-sm) border py-1.5 pr-2 pl-2.5 text-sm focus:outline-none"
      >
        <option value="">전체 카테고리 ({total})</option>
        {CATEGORIES.map((key) => (
          <option key={key} value={key}>
            {DOCUMENT_CATEGORY_LABELS[key]} ({categoryCounts[key]})
          </option>
        ))}
      </select>

      <div className="relative min-w-0 flex-1">
        <Search
          size={14}
          aria-hidden
          className="text-text-muted pointer-events-none absolute top-1/2 left-2.5 -translate-y-1/2"
        />
        <input
          type="search"
          value={keyword}
          onChange={(event) => onKeywordChange(event.target.value)}
          // Esc 로 빠져나온다 — type=search 의 기본 지우기는 브라우저마다 다르다
          onKeyDown={(event) => {
            if (event.key === 'Escape') onKeywordChange('');
          }}
          placeholder="문서·폴더 이름 검색"
          aria-label="문서 검색"
          className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary w-full rounded-(--radius-sm) border py-1.5 pr-8 pl-8 text-sm focus:outline-none"
        />
        {keyword && (
          <button
            type="button"
            onClick={() => onKeywordChange('')}
            aria-label="검색어 지우기"
            className="text-text-muted hover:text-text-primary absolute top-1/2 right-2 -translate-y-1/2 transition-colors"
          >
            <X size={14} />
          </button>
        )}
      </div>
    </div>
  );
}
