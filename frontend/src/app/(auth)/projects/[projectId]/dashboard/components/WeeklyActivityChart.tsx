'use client';

import { useMemo } from 'react';

import { Tooltip } from '@/components/common';
import type { DocumentSummary } from '@/hooks/useDocuments';

const WEEKDAY = ['일', '월', '화', '수', '목', '금', '토'];

interface DayBucket {
  key: string;
  weekday: string;
  created: number;
  updated: number;
  total: number;
}

function dayKey(date: Date): string {
  return `${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`;
}

/**
 * 최근 7일 문서 활동 미니 스택 바 차트 — 작성(파랑)과 갱신(주황)을 나눠 쌓는다.
 *
 * 색은 카테고리 차트와 같은 태그 팔레트에서 고른 파랑↔주황 쌍이다 — 팔레트 안에서
 * 색각 이상 분리가 가장 좋다(validate_palette.js: CVD ΔE 19.6, 대비 3:1 PASS).
 * 정체성은 색만이 아니라 아래 범례와 hover 툴팁이 함께 나른다.
 */
export function WeeklyActivityChart({ documents }: { documents: DocumentSummary[] }) {
  const buckets = useMemo<DayBucket[]>(() => {
    const days: DayBucket[] = [];
    for (let offset = 6; offset >= 0; offset--) {
      const date = new Date();
      date.setDate(date.getDate() - offset);
      days.push({
        key: dayKey(date),
        weekday: WEEKDAY[date.getDay()],
        created: 0,
        updated: 0,
        total: 0,
      });
    }
    const byKey = new Map(days.map((day) => [day.key, day]));
    for (const document of documents) {
      const created = byKey.get(dayKey(new Date(document.createdAt)));
      if (created) {
        created.created += 1;
        created.total += 1;
      }
      // 작성 직후의 updatedAt 은 createdAt 과 같다 — 같은 날이면 갱신으로 겹쳐 세지 않는다
      const updated = byKey.get(dayKey(new Date(document.updatedAt)));
      if (updated && document.updatedAt !== document.createdAt) {
        updated.updated += 1;
        updated.total += 1;
      }
    }
    return days;
  }, [documents]);

  const max = Math.max(...buckets.map((bucket) => bucket.total), 1);
  const heightOf = (count: number) => `${(count / max) * 100}%`;

  return (
    <div className="pt-2">
      <div className="flex h-28 items-end gap-2">
        {buckets.map((bucket) => (
          <Tooltip
            key={bucket.key}
            content={`${bucket.weekday} · 작성 ${bucket.created} · 갱신 ${bucket.updated}`}
            position="top"
            className="h-full flex-1"
          >
            <div className="flex h-full w-full flex-col justify-end">
              {/* 위에서부터: 갱신(주황) → 2px 표면 간격 → 작성(파랑). 맨 위 조각만 둥근 끝 */}
              {bucket.updated > 0 && (
                <div
                  className="bg-tag-orange w-full rounded-t"
                  style={{ height: heightOf(bucket.updated) }}
                />
              )}
              {bucket.updated > 0 && bucket.created > 0 && <div className="h-0.5 w-full" />}
              {bucket.created > 0 && (
                <div
                  className={`bg-tag-blue w-full ${bucket.updated > 0 ? '' : 'rounded-t'}`}
                  style={{ height: heightOf(bucket.created) }}
                />
              )}
              {bucket.total === 0 && <div className="bg-bg-active h-0.5 w-full" />}
            </div>
          </Tooltip>
        ))}
      </div>
      <div className="flex gap-2 pt-1.5">
        {buckets.map((bucket) => (
          <span key={bucket.key} className="text-text-muted flex-1 text-center text-xs">
            {bucket.weekday}
          </span>
        ))}
      </div>

      {/* 2계열이므로 범례는 항상 붙인다 — 색만으로 정체성을 말하지 않는다 */}
      <div className="text-text-secondary flex items-center gap-4 pt-2 text-xs">
        <span className="flex items-center gap-1.5">
          <span className="bg-tag-blue h-2 w-2 rounded-full" /> 작성
        </span>
        <span className="flex items-center gap-1.5">
          <span className="bg-tag-orange h-2 w-2 rounded-full" /> 갱신
        </span>
      </div>
    </div>
  );
}
