'use client';

import { useMemo } from 'react';

import { Tooltip } from '@/components/common';
import {
  DOCUMENT_CATEGORY_LABELS,
  type DocumentCategory,
  type DocumentSummary,
} from '@/hooks/useDocuments';

/**
 * 카테고리 → 태그 팔레트 색. 태그 팔레트가 "사용자 콘텐츠 라벨" 전용이라 정확히 이 용도다.
 *
 * dataviz 검증기(validate_palette.js) 기준: 노션 태그 팔레트는 의도적으로 저채도라
 * 엄격한 categorical 기준을 다 통과하진 못한다(특히 회색 계열 인접쌍). 그래서
 * ① 대비 3:1 에 미달하는 yellow 대신 orange 를 쓰고, ② 색은 정체성을 나르지 않는다 —
 * 행마다 라벨·개수를 직접 표기하고 색 도트·바는 보조 표식이다.
 */
export const CATEGORY_COLORS: Record<DocumentCategory, { dot: string; bar: string }> = {
  PLANNING: { dot: 'bg-tag-blue', bar: 'bg-tag-blue' },
  MEETING_NOTE: { dot: 'bg-tag-orange', bar: 'bg-tag-orange' },
  SPECIFICATION: { dot: 'bg-tag-purple', bar: 'bg-tag-purple' },
  RETROSPECTIVE: { dot: 'bg-tag-green', bar: 'bg-tag-green' },
  OTHER: { dot: 'bg-tag-gray', bar: 'bg-tag-gray' },
};

/** 문서 카테고리 분포 — 행마다 라벨+개수+비율 바. 0건 카테고리는 그리지 않는다. */
export function CategoryChart({ documents }: { documents: DocumentSummary[] }) {
  const rows = useMemo(() => {
    const counts = new Map<DocumentCategory, number>();
    for (const document of documents) {
      counts.set(document.category, (counts.get(document.category) ?? 0) + 1);
    }
    return [...counts.entries()]
      .map(([category, count]) => ({ category, count }))
      .sort((a, b) => b.count - a.count);
  }, [documents]);

  const total = documents.length;

  return (
    <div className="flex flex-col gap-1 pt-2">
      {rows.map(({ category, count }) => {
        const percent = Math.round((count / total) * 100);
        const color = CATEGORY_COLORS[category] ?? CATEGORY_COLORS.OTHER;
        const label = DOCUMENT_CATEGORY_LABELS[category] ?? '기타';
        return (
          <Tooltip
            key={category}
            content={`${label} ${count}건 · ${percent}%`}
            position="top"
            className="block"
          >
            <div className="flex items-center gap-3 py-1.5">
              <span className={`h-2.5 w-2.5 shrink-0 rounded-full ${color.dot}`} />
              <span className="text-text-primary w-20 shrink-0 truncate text-sm">{label}</span>
              <div className="bg-bg-tertiary h-2 min-w-0 flex-1 overflow-hidden rounded-full">
                <div
                  className={`h-full rounded-full ${color.bar}`}
                  style={{ width: `${percent}%` }}
                />
              </div>
              <span className="text-text-secondary w-8 shrink-0 text-right text-xs tabular-nums">
                {count}
              </span>
            </div>
          </Tooltip>
        );
      })}
    </div>
  );
}
