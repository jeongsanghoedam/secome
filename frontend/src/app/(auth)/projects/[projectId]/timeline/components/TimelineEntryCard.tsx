'use client';

import {
  Check,
  ChevronRight,
  CircleAlert,
  CircleCheck,
  CircleHelp,
  FileText,
  Gavel,
  ListChecks,
  Sparkles,
  X,
} from 'lucide-react';
import { useState } from 'react';

import { Badge } from '@/components/common';
import { type ForecastVerdict, type TimelineEntry } from '@/hooks/useTimeline';
import { countsLabel, weekOffsetFrom, weekRangeLabel, weekRelativeLabel } from '@/lib/timeline';
import { formatRelativeTime } from '@/lib/utils';

import { TimelineFactList, type TimelineFact } from './TimelineFactList';

/**
 * 지난 제안의 채점 표식.
 *
 * 세 값이 눈에 다르게 보여야 한다. 특히 `NOT_MENTIONED` 는 **"안 했다"가 아니라
 * "회의록에 언급이 없어 판정할 수 없다"** 라, 빨간 ✘ 옆에 두면 실패로 읽힌다 —
 * 시맨틱 색을 빼고 중립 물음표로 둔다.
 */
function VerdictMark({ verdict }: { verdict: ForecastVerdict }) {
  if (verdict === 'DONE') {
    return <Check size={13} role="img" aria-label="이행됨" className="text-success shrink-0" />;
  }
  if (verdict === 'NOT_DONE') {
    return <X size={13} role="img" aria-label="이행되지 않음" className="text-error shrink-0" />;
  }
  return (
    <CircleHelp
      size={13}
      role="img"
      aria-label="판정할 수 없음"
      className="text-text-secondary shrink-0"
    />
  );
}

const VERDICT_TAG: Record<ForecastVerdict, string | undefined> = {
  DONE: undefined,
  NOT_DONE: undefined,
  // 물음표만으로는 "왜 회색인지"가 전달되지 않는다 — 이 값만 글자로 못 박는다
  NOT_MENTIONED: '언급 없음',
};

/**
 * 연혁 구간 하나. 기본은 접혀 있고(headline + 숫자 한 줄), 펼치면 갈래별로 한 줄씩 나온다.
 *
 * `FORECAST` 는 아직 오지 않은 주의 제안이다 — 점선 테두리·빈 점·'추정' 배지로
 * "여기부터는 추측"을 세 겹으로 표시한다.
 */
export function TimelineEntryCard({
  entry,
  now,
  isLast,
}: {
  entry: TimelineEntry;
  now: number;
  /** 마지막 항목의 세로 레일은 점에서 끊는다 — 아래로 뻗으면 목록이 안 끝난 것처럼 보인다 */
  isLast: boolean;
}) {
  const [open, setOpen] = useState(false);

  const isForecast = entry.kind === 'FORECAST';
  const isCurrentWeek = weekOffsetFrom(entry.periodStart, now) === 0;
  const relative = weekRelativeLabel(entry.periodStart, now);

  const body = entry.body;
  const decisions: TimelineFact[] = (body.decisions ?? []).map((item) => ({
    primary: item.statement,
    secondary: item.rationale,
  }));
  const changedDocs: TimelineFact[] = (body.changedDocs ?? []).map((item) => ({
    primary: item.title,
    secondary: item.summary,
  }));
  const openIssues: TimelineFact[] = (body.openIssues ?? []).map((item) => ({
    primary: item.statement,
    secondary: item.reason,
  }));
  const resolved: TimelineFact[] = (body.resolved ?? []).map((item) => ({
    primary: item.statement,
    secondary: item.evidence,
  }));
  const forecasts: TimelineFact[] = (body.forecasts ?? []).map((item) => ({
    primary: item.statement,
    secondary: item.reason,
    // 확신이 낮은 제안은 한 단 흐리게 + 글자로도 알린다(색만으로 구분하지 않는다)
    dim: item.confidence === 'LOW',
    tag: item.confidence === 'LOW' ? '가능성 낮음' : undefined,
  }));
  const review: TimelineFact[] = (body.forecastReview ?? []).map((item) => ({
    primary: item.statement,
    secondary: item.evidence,
    marker: <VerdictMark verdict={item.verdict} />,
    tag: VERDICT_TAG[item.verdict],
    dim: item.verdict === 'NOT_MENTIONED',
  }));

  const hasDetail =
    decisions.length +
      changedDocs.length +
      openIssues.length +
      resolved.length +
      forecasts.length +
      review.length >
    0;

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
          onClick={() => setOpen((prev) => !prev)}
          aria-expanded={open}
          className="hover:bg-msg-hover flex w-full items-start gap-2 rounded-lg px-3 py-3 text-left transition-colors"
        >
          <ChevronRight
            size={14}
            aria-hidden
            className={`text-text-secondary mt-0.5 shrink-0 transition-transform ${open ? 'rotate-90' : ''}`}
          />
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
              <span className="text-text-secondary text-xs tabular-nums">
                {weekRangeLabel(entry.periodStart)}
              </span>
              {relative && <span className="text-text-secondary text-xs">{relative}</span>}
              {isForecast && (
                <Badge variant="outline" className="border-dashed">
                  추정
                </Badge>
              )}
            </div>
            {/* 접힌 상태의 전부 — 제목 한 줄 + 숫자 한 줄 */}
            <p
              className={`mt-0.5 truncate text-sm ${
                isForecast
                  ? 'text-text-secondary'
                  : isCurrentWeek
                    ? 'text-text-primary font-semibold'
                    : 'text-text-primary font-medium'
              }`}
              title={entry.headline}
            >
              {entry.headline || (isForecast ? '다음 구간 제안' : '요약 없음')}
            </p>
            <p className="text-text-secondary mt-0.5 text-xs tabular-nums">{countsLabel(entry)}</p>
          </div>
        </button>

        {open && (
          // 왼쪽 여백은 접기 화살표 폭만큼 — 펼친 내용이 제목 아래로 정렬된다
          <div className="flex flex-col gap-3 pt-1 pr-3 pb-3 pl-8">
            {hasDetail ? (
              <>
                <TimelineFactList title="결정" icon={Gavel} facts={decisions} />
                <TimelineFactList title="문서 변경" icon={FileText} facts={changedDocs} />
                <TimelineFactList title="미결" icon={CircleAlert} facts={openIssues} />
                <TimelineFactList title="해결" icon={CircleCheck} facts={resolved} />
                <TimelineFactList title="제안" icon={Sparkles} facts={forecasts} />
                <TimelineFactList title="지난 제안 점검" icon={ListChecks} facts={review} />
              </>
            ) : (
              <p className="text-text-secondary text-sm break-keep">
                이 구간에는 정리된 내용이 없습니다.
              </p>
            )}
            <p className="text-text-secondary text-xs">
              {formatRelativeTime(entry.generatedAt)} 생성
            </p>
          </div>
        )}
      </div>
    </li>
  );
}
