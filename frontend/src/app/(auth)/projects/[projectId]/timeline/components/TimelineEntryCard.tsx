'use client';

import {
  Check,
  ChevronRight,
  CircleAlert,
  CircleCheck,
  CircleHelp,
  FileText,
  Folder,
  Gavel,
  ListChecks,
  Sparkles,
  X,
} from 'lucide-react';
import Link from 'next/link';
import { useState } from 'react';

import { Badge } from '@/components/common';
import {
  type ForecastVerdict,
  type TimelineEntry,
  type TimelineMeetingLink,
} from '@/hooks/useTimeline';
import {
  countsLabel,
  documentIdsByTitle,
  weekOffsetFrom,
  weekRangeLabel,
  weekRelativeLabel,
} from '@/lib/timeline';
import { formatRelativeTime } from '@/lib/utils';

import { FACT_LINK_CLASS, TimelineFactList, type TimelineFact } from './TimelineFactList';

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
 * 그 구간의 회의록 — 카드에 적힌 거의 모든 줄의 출처다.
 *
 * 결정·미결·해결에는 **개별 회의 링크가 없다**(계약). 구간에 회의가 둘 이상이면 어느 회의에서
 * 나왔는지 알 수 없어서라, 근거를 줄마다 흩지 않고 카드 한 곳에 모은다.
 * 접힌 카드에는 두지 않는다 — 접힌 상태는 훑는 용도고, 숫자 줄이 이미 '회의 N' 을 말한다.
 */
function TimelineMeetingLinks({
  projectId,
  meetings,
}: {
  projectId: string;
  meetings: TimelineMeetingLink[];
}) {
  // 회의록이 있는 회의만 온다 — 회의를 했어도 회의록이 없으면 갈 곳이 없어 아무것도 안 보인다
  if (meetings.length === 0) return null;

  const href = (meetingId: number) => `/projects/${projectId}/minutes/${meetingId}`;

  if (meetings.length === 1) {
    const [meeting] = meetings;
    // 한 건을 목록으로 세우면 목록 형식이 내용보다 커진다 — 제목 자체가 링크인 한 줄로 둔다
    return (
      <section className="flex min-w-0 items-center gap-1.5">
        <FileText size={12} className="text-text-secondary shrink-0" aria-hidden />
        <span className="text-text-secondary shrink-0 text-xs font-medium">회의록</span>
        <Link
          href={href(meeting.id)}
          title={meeting.title}
          className={`text-text-primary truncate text-sm ${FACT_LINK_CLASS}`}
        >
          {meeting.title}
        </Link>
      </section>
    );
  }

  return (
    <TimelineFactList
      title="회의록"
      icon={FileText}
      facts={meetings.map((meeting) => ({ primary: meeting.title, href: href(meeting.id) }))}
    />
  );
}

/**
 * 연혁 구간 하나. 기본은 접혀 있고(headline + 숫자 한 줄), 펼치면 갈래별로 한 줄씩 나온다.
 *
 * `FORECAST` 는 아직 오지 않은 주의 제안이다 — 점선 테두리·빈 점·'추정' 배지로
 * "여기부터는 추측"을 세 겹으로 표시한다.
 */
export function TimelineEntryCard({
  entry,
  projectId,
  now,
  isLast,
}: {
  entry: TimelineEntry;
  /** 근거 링크가 프로젝트 안의 경로라 필요하다 */
  projectId: string;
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
  // 변경 항목에는 id 가 없다 — links.documents 와 제목이 같다는 계약을 이용해 맞춘다.
  // 못 찾은 제목은 href 없이 남겨 평문 줄이 된다(정보를 지우지는 않는다).
  const documentIds = documentIdsByTitle(entry.links);
  const changedDocs: TimelineFact[] = (body.changedDocs ?? []).map((item) => {
    const documentId = documentIds.get(item.title);
    return {
      primary: item.title,
      secondary: item.summary,
      href: documentId ? `/projects/${projectId}/documents/${documentId}` : undefined,
    };
  });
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
                {/* 문서는 사이드바와 같은 Folder 로 부른다 — 아래 회의록이 FileText 라, 한 카드
                    안에서 두 갈래가 같은 그림을 쓰면 어디로 가는 링크인지 구별되지 않는다 */}
                <TimelineFactList title="문서 변경" icon={Folder} facts={changedDocs} />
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
            {/* 근거는 갈래들 아래에 둔다 — 위 내용이 "어디서 나왔는지"를 뒤에서 받쳐 준다.
                FORECAST 는 links 가 null 이라(아직 일어나지 않은 일) 이 줄 자체가 없다 */}
            <TimelineMeetingLinks projectId={projectId} meetings={entry.links?.meetings ?? []} />
            <p className="text-text-secondary text-xs">
              {formatRelativeTime(entry.generatedAt)} 생성
            </p>
          </div>
        )}
      </div>
    </li>
  );
}
