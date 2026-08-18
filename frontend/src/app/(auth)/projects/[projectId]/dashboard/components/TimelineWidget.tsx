'use client';

import { History } from 'lucide-react';
import Link from 'next/link';

import { Badge } from '@/components/common';
import { TimelineCounts } from '@/components/timeline/TimelineCounts';
import { useNow } from '@/hooks/useNow';
import { useTimeline, type TimelineEntry } from '@/hooks/useTimeline';
import { kstWeekStart, weekRangeLabel } from '@/lib/timeline';

import { DashboardSection } from './DashboardSection';

/**
 * 차주 · 금주 · 전주 — **미래가 위**다. 타임라인 페이지가 미래를 위에 두므로
 * 두 화면의 시간 방향이 어긋나면 같은 세 주가 다른 순서로 읽힌다.
 *
 * `emptyText` 는 그 칸에 요약이 없을 때의 이유다. 칸을 지우지 않는 이유는 세 주가 모두
 * 있어야 흐름이 보이기 때문이고, 비운 채로 두지 않는 이유는 "아직 안 만들어졌다"와
 * "만들었는데 아무것도 없다"가 구별되어야 하기 때문이다.
 */
const SLOTS = [
  {
    offset: 1,
    label: '다음 주',
    emptyText: '다음 주 제안은 이번 주 회의록이 정리되면 만들어져요.',
  },
  { offset: 0, label: '이번 주', emptyText: '이번 주는 아직 정리된 기록이 없어요.' },
  { offset: -1, label: '지난주', emptyText: '지난주에는 정리된 기록이 없어요.' },
] as const;

function TimelineTile({
  label,
  periodStart,
  entry,
  href,
  isCurrent,
  isFuture,
  emptyText,
}: {
  label: string;
  periodStart: string;
  entry?: TimelineEntry;
  href: string;
  isCurrent: boolean;
  isFuture: boolean;
  emptyText: string;
}) {
  // 아직 오지 않은 주는 추정이다 — 타임라인 페이지와 같은 점선 언어를 쓴다.
  // 요약이 없는 칸도 미래면 점선으로 둬야 "비었다"가 "확정됐는데 내용이 없다"로 안 읽힌다.
  const isForecast = entry ? entry.kind === 'FORECAST' : isFuture;

  return (
    <Link
      href={href}
      // 이번 주 칸만 02 로 채워 나머지 둘(테두리만)보다 앞으로 나온다.
      // 채운 칸의 hover 는 03, 빈 칸은 00→02 — 어느 쪽이든 rest 보다 한 단 진하다.
      className={`flex min-w-0 flex-col rounded-lg border px-4 py-3 transition-colors ${
        isCurrent
          ? 'bg-bg-tertiary hover:bg-bg-hover border-transparent'
          : isForecast
            ? 'border-border hover:bg-msg-hover border-dashed'
            : 'border-border hover:bg-msg-hover'
      }`}
    >
      <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
        {/* 어느 주인지가 앵커다 — 이번 주만 굵기를 한 단 더 올린다 */}
        <span
          className={`text-xs ${
            isCurrent ? 'text-text-primary font-semibold' : 'text-text-secondary font-medium'
          }`}
        >
          {label}
        </span>
        <span className="text-text-secondary text-xs tabular-nums">
          {weekRangeLabel(periodStart)}
        </span>
        {isForecast && (
          <Badge variant="outline" className="border-dashed">
            추정
          </Badge>
        )}
      </div>
      {entry ? (
        <>
          {/* 두 줄까지 편다 — 한 줄 truncate 는 긴 머리말을 통째로 삼킨다 */}
          <p
            className={`mt-2 line-clamp-2 text-sm break-keep ${
              isForecast
                ? 'text-text-secondary'
                : isCurrent
                  ? 'text-text-primary font-semibold'
                  : 'text-text-primary font-medium'
            }`}
            title={entry.headline || undefined}
          >
            {entry.headline || (isForecast ? '다음 구간 제안' : '요약 없음')}
          </p>
          <TimelineCounts entry={entry} className="mt-2" />
        </>
      ) : (
        // muted 가 아니라 secondary — 왜 비었는지는 읽어야 하는 정보다
        <p className="text-text-secondary mt-2 text-sm break-keep">{emptyText}</p>
      )}
    </Link>
  );
}

/**
 * 대시보드의 타임라인 위젯 — 다음 주·이번 주·지난주 세 칸을 세로로 쌓는다.
 * 칸을 누르면 타임라인 페이지가 그 구간이 선택된 채로 열린다(`?week=`).
 */
export function TimelineWidget({ projectId }: { projectId: string }) {
  const now = useNow(5 * 60_000);
  const { data: entries = [], isLoading } = useTimeline(projectId);
  const href = `/projects/${projectId}/timeline`;

  // useTimeline 이 같은 주의 ACTUAL/FORECAST 중복을 이미 걷어냈다 — 주당 한 건만 남는다
  const byWeek = new Map(entries.map((entry) => [entry.periodStart, entry]));

  return (
    <DashboardSection
      title="프로젝트 타임라인"
      icon={History}
      href={href}
      isLoading={isLoading}
      isEmpty={entries.length === 0}
      emptyText="회의록이 쌓이면 한 주씩 묶어 요약해 드려요."
    >
      {/* 세로로 쌓는다 — 가로 3열은 칸마다 폭이 1/3 이라 머리말이 한 글자씩 잘렸다 */}
      <div className="flex flex-col gap-2">
        {SLOTS.map(({ offset, label, emptyText }) => {
          const periodStart = kstWeekStart(now, offset);
          return (
            <TimelineTile
              key={offset}
              label={label}
              periodStart={periodStart}
              entry={byWeek.get(periodStart)}
              // 누른 칸이 곧바로 선택돼 열리도록 주를 넘긴다
              href={`${href}?week=${periodStart}`}
              isCurrent={offset === 0}
              isFuture={offset > 0}
              emptyText={emptyText}
            />
          );
        })}
      </div>
    </DashboardSection>
  );
}
