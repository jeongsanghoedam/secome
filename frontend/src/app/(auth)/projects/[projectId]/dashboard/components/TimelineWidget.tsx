'use client';

import { History } from 'lucide-react';
import Link from 'next/link';

import { useNow } from '@/hooks/useNow';
import { useTimeline, type TimelineEntry } from '@/hooks/useTimeline';
import { countsLabel, kstWeekStart, weekRangeLabel } from '@/lib/timeline';

import { DashboardSection } from './DashboardSection';

/** 전주 · 금주 · 차주 — 금주가 가운데다 */
const SLOTS = [
  { offset: -1, label: '지난주' },
  { offset: 0, label: '이번 주' },
  { offset: 1, label: '다음 주' },
] as const;

function TimelineTile({
  label,
  periodStart,
  entry,
  href,
  isCurrent,
  isFuture,
}: {
  label: string;
  periodStart: string;
  entry?: TimelineEntry;
  href: string;
  isCurrent: boolean;
  isFuture: boolean;
}) {
  // 아직 오지 않은 주는 추정이다 — 연혁 페이지와 같은 점선 언어를 쓴다.
  // 요약이 없는 칸도 미래면 점선으로 둬야 "비었다"가 "확정됐는데 내용이 없다"로 안 읽힌다.
  const isForecast = entry ? entry.kind === 'FORECAST' : isFuture;

  return (
    <Link
      href={href}
      className={`flex min-w-0 flex-col gap-1 rounded-lg border px-4 py-3 transition-colors ${
        isCurrent
          ? 'bg-bg-tertiary hover:bg-bg-hover border-transparent'
          : isForecast
            ? 'border-border hover:bg-msg-hover border-dashed'
            : 'border-border hover:bg-msg-hover'
      }`}
    >
      <div className="flex items-baseline gap-2">
        <span
          className={`text-xs ${isCurrent ? 'text-text-primary font-medium' : 'text-text-secondary'}`}
        >
          {label}
        </span>
        <span className="text-text-secondary truncate text-xs tabular-nums">
          {weekRangeLabel(periodStart)}
        </span>
      </div>
      {entry ? (
        <>
          <p
            className={`truncate text-sm ${
              isForecast
                ? 'text-text-secondary'
                : isCurrent
                  ? 'text-text-primary font-semibold'
                  : 'text-text-primary font-medium'
            }`}
            title={entry.headline}
          >
            {entry.headline || (isForecast ? '다음 구간 제안' : '요약 없음')}
          </p>
          <p className="text-text-secondary truncate text-xs tabular-nums">{countsLabel(entry)}</p>
        </>
      ) : (
        <p className="text-text-secondary text-sm">아직 요약이 없습니다</p>
      )}
    </Link>
  );
}

/**
 * 대시보드의 연혁 위젯 — 지난주·이번 주·다음 주 세 칸.
 * 어느 칸을 눌러도 연혁 페이지로 간다(항목에 ID 가 없어 딥링크할 곳이 없다).
 */
export function TimelineWidget({ projectId }: { projectId: string }) {
  const now = useNow(5 * 60_000);
  const { data: entries = [], isLoading } = useTimeline(projectId);
  const href = `/projects/${projectId}/timeline`;

  // useTimeline 이 같은 주의 ACTUAL/FORECAST 중복을 이미 걷어냈다 — 주당 한 건만 남는다
  const byWeek = new Map(entries.map((entry) => [entry.periodStart, entry]));

  return (
    <DashboardSection
      title="프로젝트 연혁"
      icon={History}
      href={href}
      isLoading={isLoading}
      isEmpty={entries.length === 0}
      emptyText="회의록이 쌓이면 한 주씩 묶어 요약해 드려요."
    >
      {/* 좁은 화면에서는 세로로 쌓는다 — 세 칸을 우겨넣으면 headline 이 한 글자씩 잘린다 */}
      <div className="grid gap-3 sm:grid-cols-3">
        {SLOTS.map(({ offset, label }) => {
          const periodStart = kstWeekStart(now, offset);
          return (
            <TimelineTile
              key={offset}
              label={label}
              periodStart={periodStart}
              entry={byWeek.get(periodStart)}
              href={href}
              isCurrent={offset === 0}
              isFuture={offset > 0}
            />
          );
        })}
      </div>
    </DashboardSection>
  );
}
