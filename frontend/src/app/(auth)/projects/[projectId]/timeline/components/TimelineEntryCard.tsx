'use client';

import { ChevronRight } from 'lucide-react';

import { Badge } from '@/components/common';
import { TimelineCounts } from '@/components/timeline/TimelineCounts';
import { type TimelineEntry } from '@/hooks/useTimeline';
import { weekOffsetFrom, weekRangeLabel, weekRelativeLabel } from '@/lib/timeline';

/**
 * 타임라인 목록의 구간 카드 하나 — **훑기 위한 최소 정보만** 담는다.
 * 내용은 오른쪽 상세 패널이 맡으므로, 여기서는 "언제 / 무슨 일 / 몇 건" 세 줄이면 충분하다.
 *
 * 세 줄은 2px(`mt-0.5`)로 붙어 있어 위계가 없다는 지적을 받았다 — 크기를 키우는 대신
 * 줄 사이를 8px 로 벌리고, 각 줄 안에서 색·굵기로 무엇이 먼저인지를 정한다.
 *
 * `FORECAST` 는 아직 오지 않은 주의 제안이다 — 점선 테두리·빈 점·'추정' 배지로
 * "여기부터는 추측"을 세 겹으로 표시한다.
 */
export function TimelineEntryCard({
  entry,
  now,
  isLast,
  isSelected,
  onSelect,
}: {
  entry: TimelineEntry;
  now: number;
  /** 마지막 항목의 세로 레일은 점에서 끊는다 — 아래로 뻗으면 목록이 안 끝난 것처럼 보인다 */
  isLast: boolean;
  /** 오른쪽 상세 패널이 이 구간을 보여 주는 중 */
  isSelected: boolean;
  onSelect: () => void;
}) {
  const isForecast = entry.kind === 'FORECAST';
  const isCurrentWeek = weekOffsetFrom(entry.periodStart, now) === 0;
  const relative = weekRelativeLabel(entry.periodStart, now);

  return (
    <li className="flex gap-3">
      {/* 레일 — 점과 세로선이 같은 축에 놓이도록 폭을 고정한 열 */}
      <div className="flex w-3 shrink-0 flex-col items-center" aria-hidden>
        <span
          className={`mt-4 h-3 w-3 shrink-0 rounded-full ${
            isForecast
              ? // 빈 점 = 아직 안 온 주. 테두리 색은 muted 를 쓴다 — border 색은 흰 바닥에서
                // 점이 사라져 버린다(점은 읽는 정보가 아니라 표식이라 muted 가 맞는 자리다)
                'border-text-muted bg-bg-primary border-2'
              : isCurrentWeek
                ? 'bg-text-primary'
                : 'bg-text-secondary'
          }`}
        />
        {!isLast && <span className="bg-border mt-1 w-px flex-1" />}
      </div>

      <div
        className={`mb-2 min-w-0 flex-1 rounded-lg border ${
          isForecast ? 'border-border border-dashed' : 'border-transparent'
        }`}
      >
        <button
          type="button"
          onClick={onSelect}
          // 목록 안에서 지금 보고 있는 항목을 알린다 — 시각 표시(04)와 짝이다
          aria-current={isSelected ? 'true' : undefined}
          className={`flex w-full items-center gap-2 rounded-lg px-3 py-3 text-left transition-colors ${
            // 선택은 사다리 04(bg-active) — hover(02)보다 한 단 진해야 "지금 여기"가 읽힌다.
            // 선택된 카드는 hover 로 되돌아가지 않는다(더 옅어지면 선택이 풀린 것처럼 보인다)
            isSelected ? 'bg-bg-active' : 'hover:bg-msg-hover'
          }`}
        >
          <div className="min-w-0 flex-1">
            {/* 1행 — 언제. 상대 라벨이 앵커고(본문색·굵게), 날짜 범위와 '추정' 은 뒤로 눕는다 */}
            <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
              {relative && (
                <span className="text-text-primary text-xs font-semibold">{relative}</span>
              )}
              <span className="text-text-secondary text-xs tabular-nums">
                {weekRangeLabel(entry.periodStart)}
              </span>
              {isForecast && (
                <Badge variant="outline" className="border-dashed">
                  추정
                </Badge>
              )}
            </div>

            {/* 2행 — 무슨 일. 두 줄까지 펴고 그 뒤에 자른다. 한 줄 truncate 는 긴 머리말을
                통째로 삼켜 버려서, 카드만 봐서는 무슨 주인지 알 수 없었다 */}
            <p
              className={`mt-2 line-clamp-2 text-sm break-keep ${
                isForecast
                  ? 'text-text-secondary'
                  : isCurrentWeek
                    ? 'text-text-primary font-semibold'
                    : 'text-text-primary font-medium'
              }`}
              title={entry.headline || undefined}
            >
              {entry.headline || (isForecast ? '다음 구간 제안' : '요약 없음')}
            </p>

            {/* 3행 — 몇 건. 라벨과 수를 떼어 훑을 수 있게 한다 */}
            <TimelineCounts entry={entry} className="mt-2" />
          </div>

          <ChevronRight
            size={16}
            aria-hidden
            className={`shrink-0 transition-colors ${
              isSelected ? 'text-text-primary' : 'text-text-muted'
            }`}
          />
        </button>
      </div>
    </li>
  );
}
