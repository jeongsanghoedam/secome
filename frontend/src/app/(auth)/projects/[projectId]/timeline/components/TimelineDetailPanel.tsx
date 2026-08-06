'use client';

import {
  Check,
  CircleAlert,
  CircleCheck,
  CircleHelp,
  FileText,
  Folder,
  Gavel,
  ListChecks,
  RefreshCw,
  Sparkles,
  X,
} from 'lucide-react';

import { Badge, Button } from '@/components/common';
import {
  type ForecastVerdict,
  type TimelineEntry,
  type TimelineMeetingLink,
} from '@/hooks/useTimeline';
import { useTimelineRegeneration } from '@/hooks/useTimelineRegeneration';
import {
  documentIdsByTitle,
  weekOffsetFrom,
  weekRangeLabel,
  weekRelativeLabel,
} from '@/lib/timeline';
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
 * 그 구간의 회의록 — 상세에 적힌 거의 모든 줄의 출처다.
 *
 * 결정·미결·해결에는 **개별 회의 링크가 없다**(계약). 구간에 회의가 둘 이상이면 어느 회의에서
 * 나왔는지 알 수 없어서라, 근거를 줄마다 흩지 않고 상세 한 곳에 모은다.
 * 목록 카드에는 두지 않는다 — 카드는 훑는 용도고, 숫자 줄이 이미 '회의 N' 을 말한다.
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

  return (
    <TimelineFactList
      title="회의록"
      icon={FileText}
      facts={meetings.map((meeting) => ({
        primary: meeting.title,
        href: `/projects/${projectId}/minutes/${meeting.id}`,
      }))}
    />
  );
}

/**
 * 선택한 구간의 상세 — 목록 오른쪽에 나란히 놓이는 패널(오버레이 모달이 아니다).
 *
 * 목록 카드가 훑기 위한 최소 정보만 갖는 대신, 여기는 자기 공간이 있다:
 * 제목은 자르지 않고, 갈래는 구분선으로 가르고, 근거는 본문 아래 줄에 그대로 편다.
 */
export function TimelineDetailPanel({
  entry,
  projectId,
  now,
  onClose,
}: {
  entry: TimelineEntry;
  /** 근거 링크가 프로젝트 안의 경로라 필요하다 */
  projectId: string;
  now: number;
  onClose: () => void;
}) {
  const isForecast = entry.kind === 'FORECAST';
  const weekOffset = weekOffsetFrom(entry.periodStart, now);
  const isCurrentWeek = weekOffset === 0;
  // 도래한 주의 제안 칸은 "아직 안 온 주"가 아니라 "아직 요약되지 않은 주"다 — 그 구간의
  // 요약(ACTUAL)이 만들어지면 preferActual 이 이 칸을 가린다
  const hasArrived = weekOffset <= 0;
  const relative = weekRelativeLabel(entry.periodStart, now);
  // 제안 칸이 보인다는 건 이 주의 요약이 아직 없다는 뜻이라(preferActual), 만드는 일이지
  // 다시 만드는 일이 아니다
  const regeneration = useTimelineRegeneration(
    projectId,
    entry.periodStart,
    isForecast ? 'create' : 'recreate',
  );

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
    <div className="flex min-h-0 flex-1 flex-col">
      {/* 헤더는 스크롤과 함께 흘러가지 않는다 — 무엇을 읽고 있는지, 닫는 버튼이 어디인지 고정.
          재생성 안내 줄도 여기 있어야 한다: 70초 동안 본문을 훑어 내려도 진행 중인 게 보인다 */}
      <header className="border-border flex shrink-0 flex-col gap-2 border-b px-5 py-4">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
              {/* 언제인지가 먼저다. 상대 라벨을 본문색·굵게 세우고 날짜 범위는 뒤로 눕힌다 —
                  예전에는 셋이 모두 같은 xs·보조색이라 무엇부터 읽을지가 없었다 */}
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
            {/* 상세에서는 머리말을 자르지 않는다 — 목록에서 두 줄로 잘린 제목의 전문을 보는 곳이다 */}
            <h2
              className={`text-h3 mt-2 break-keep ${
                isForecast ? 'text-text-secondary' : 'text-text-primary'
              } ${isCurrentWeek ? 'font-semibold' : 'font-medium'}`}
            >
              {entry.headline || (isForecast ? '다음 구간 제안' : '요약 없음')}
            </h2>
          </div>
          <div className="flex shrink-0 items-center gap-1">
            {/* 요약을 걸 수 있는 건 **이번 주**뿐이다. 지나간 주는 회의록이 더 늘지 않아
                다시 불러 봐야 같은 재료로 같은 요약이 나온다 — gpt-5 호출만 나가고 화면은
                그대로다. 이번 주는 회의가 계속 붙는 구간이라 다시 부를 이유가 매번 다르다.

                칸의 종류는 따지지 않는다. 배치가 이번 주의 요약을 만드는 것은 다음 주
                월요일이라, 한 주 내내 이 자리에 있는 건 제안(FORECAST) 칸이다 — 거기서
                버튼을 닫으면 이번 주를 만들 입구가 화면에서 사라진다. 서버 재생성은 어느
                칸에서 불러도 그 구간의 회의록을 읽어 요약을 만들고, 돌아오면 preferActual
                이 그 요약으로 칸을 바꿔 준다. 얼려 둔 제안은 채점 기준선으로 남는다. */}
            {isCurrentWeek && (
              <Button
                variant="ghost"
                size="sm"
                isLoading={regeneration.button.busy}
                onClick={regeneration.regenerate}
                title={
                  isForecast
                    ? '이번 주 회의록으로 요약을 만듭니다'
                    : '이번 주를 회의록부터 다시 요약합니다'
                }
              >
                {/* 진행 중에는 Button 이 스피너를 대신 그린다 — 아이콘 둘이 겹치지 않게 비운다 */}
                {!regeneration.button.busy && <RefreshCw size={14} className="mr-1.5" />}
                {regeneration.button.label}
              </Button>
            )}
            <button
              type="button"
              onClick={onClose}
              title="상세 닫기 (Esc)"
              aria-label="상세 닫기"
              className="text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-7 w-7 shrink-0 items-center justify-center rounded-sm transition-colors"
            >
              <X size={16} />
            </button>
          </div>
        </div>
        {/* 실패 이유는 서버 문장을 그대로 옮긴다 — 요약하다 무엇이 걸렸는지는 우리가 고쳐 쓸 수 없다.
            지나간 주를 보고 있으면 버튼이 없어 이 줄도 뜰 일이 없다 */}
        {isCurrentWeek && regeneration.button.note && (
          <p
            role="status"
            className={`text-xs break-keep ${
              regeneration.button.note.tone === 'error' ? 'text-error' : 'text-text-secondary'
            }`}
          >
            {regeneration.button.note.text}
          </p>
        )}
      </header>

      {/* 목록과 얽히지 않는 자기 스크롤 */}
      <div className="min-h-0 flex-1 overflow-y-auto px-5 py-4">
        {/* "여기부터는 추측" 을 글자로도 못 박는다 — 점선·배지에 더해 세 번째 겹이다.
            대비를 깎는 opacity 는 쓰지 않는다(읽을 수 있어야 판단할 수 있다) */}
        {isForecast && (
          <p className="bg-bg-tertiary text-text-secondary mb-4 rounded-md px-3 py-2 text-xs break-keep">
            {hasArrived
              ? '아직 요약되지 않은 주입니다. 아래는 지난 회의 기록에서 미리 추정한 제안이에요.'
              : '아직 오지 않은 주입니다. 아래는 지난 회의 기록에서 추정한 제안이에요.'}
          </p>
        )}

        {/* Fragment 는 DOM 노드를 만들지 않으므로, 그려진 갈래들이 이 flex 열의 직계 자식이
            그대로다 — TimelineFactList 의 first/last 규칙(첫 갈래 위 선 없음)이 유지된다 */}
        <div className="flex flex-col">
          {hasDetail ? (
            <>
              <TimelineFactList title="결정" icon={Gavel} facts={decisions} />
              {/* 문서는 사이드바와 같은 Folder 로 부른다 — 아래 회의록이 FileText 라, 한 패널
                  안에서 두 갈래가 같은 그림을 쓰면 어디로 가는 링크인지 구별되지 않는다 */}
              <TimelineFactList title="문서 변경" icon={Folder} facts={changedDocs} />
              <TimelineFactList title="미결" icon={CircleAlert} facts={openIssues} />
              <TimelineFactList title="해결" icon={CircleCheck} facts={resolved} />
              <TimelineFactList title="제안" icon={Sparkles} facts={forecasts} />
              <TimelineFactList title="지난 제안 점검" icon={ListChecks} facts={review} />
            </>
          ) : (
            <p className="text-text-secondary pb-4 text-sm break-keep">
              이 구간에는 정리된 내용이 없습니다.
            </p>
          )}
          {/* 근거는 갈래들 아래에 둔다 — 위 내용이 "어디서 나왔는지"를 뒤에서 받쳐 준다.
              정리된 내용이 없는 구간에도 회의록은 있을 수 있어 조건 밖에 둔다.
              FORECAST 는 links 가 null 이라(아직 일어나지 않은 일) 이 갈래 자체가 없다 */}
          <TimelineMeetingLinks projectId={projectId} meetings={entry.links?.meetings ?? []} />
        </div>

        <p className="text-text-secondary border-border mt-4 border-t pt-4 text-xs">
          {formatRelativeTime(entry.generatedAt)} 생성
        </p>
      </div>
    </div>
  );
}
