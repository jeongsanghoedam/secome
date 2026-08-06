'use client';

import { History } from 'lucide-react';
import { useParams, useSearchParams } from 'next/navigation';
import { Fragment, Suspense, useEffect, useState } from 'react';

import { Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { useNow } from '@/hooks/useNow';
import { useTimeline, type TimelineEntry } from '@/hooks/useTimeline';

import { TimelineDetailPanel } from './components/TimelineDetailPanel';
import { TimelineEntryCard } from './components/TimelineEntryCard';

/**
 * 프로젝트 타임라인 — 주 단위로 흐르는 세로 목록. **미래가 위, 과거가 아래**다
 * (서버가 periodStart 내림차순으로 준다).
 *
 * 훑는 목록(왼쪽)과 읽는 상세(오른쪽)가 나란히 놓인 master-detail 이다. 예전처럼 카드
 * 아래로 펼치면 목록의 흐름이 내용에 밀려 끊기고, 스크롤 위치도 매번 튀었다.
 * 오버레이 모달을 쓰지 않는 이유도 같다 — 어느 주를 보고 있는지가 목록에 남아야 한다.
 */
function TimelineContent() {
  const { projectId } = useParams<{ projectId: string }>();
  // 주가 바뀌면 '이번 주' 라벨도 따라가야 한다. 구간은 주 단위라 5분이면 충분히 촘촘하다.
  const now = useNow(5 * 60_000);
  const { data: entries = [], isLoading } = useTimeline(projectId);

  // 대시보드 위젯이 누른 칸의 주를 넘겨 준다 — 열자마자 그 구간이 선택돼 있어야
  // "이 칸을 눌렀는데 목록만 나온다"가 되지 않는다. 첫 렌더의 초기값으로만 쓴다.
  const initialWeek = useSearchParams().get('week');
  const [selectedWeek, setSelectedWeek] = useState<string | null>(initialWeek);

  // 항목에 ID 가 없다(계약) — preferActual 이 주당 한 건만 남기므로 periodStart 가 곧 키다.
  // 링크로 들어온 주에 요약이 없으면 선택되지 않는다(패널은 닫힌 채로 목록만 보인다).
  const selected = entries.find((entry) => entry.periodStart === selectedWeek) ?? null;

  // 닫는 동안에도 마지막으로 보던 구간을 그려 둔다 — 내용이 먼저 사라지면 패널이
  // 빈 껍데기로 접히는 게 보인다
  const [shown, setShown] = useState<TimelineEntry | null>(null);
  useEffect(() => {
    if (selected) setShown(selected);
  }, [selected]);

  useEffect(() => {
    if (!selected) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setSelectedWeek(null);
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [selected]);

  const header = (
    <GlobalHeaderPortal slot="left">
      {/* 아이콘은 사이드바 항목과 같은 것을 쓰고, 색은 옆 텍스트를 따라간다(색을 지정하지 않는다) */}
      <h1 className="text-h3 flex min-w-0 items-center gap-2 font-semibold">
        <History size={16} className="shrink-0" />
        <span className="truncate">타임라인</span>
      </h1>
    </GlobalHeaderPortal>
  );

  if (isLoading) {
    return (
      <>
        {header}
        <div className="flex h-full items-center justify-center">
          <Loader label="타임라인을 불러오는 중..." />
        </div>
      </>
    );
  }

  if (entries.length === 0) {
    return (
      <>
        {header}
        <div className="flex h-full flex-col items-center justify-center gap-4 p-8 text-center">
          <History size={40} className="text-text-muted" />
          <p className="text-text-secondary max-w-sm text-sm break-keep">
            아직 정리된 타임라인이 없습니다. 회의가 끝나고 회의록이 쌓이면 한 주씩 묶어 요약해
            드려요.
          </p>
        </div>
      </>
    );
  }

  return (
    <div className="flex h-full flex-col">
      {header}
      {/* relative: 좁은 화면에서 상세 패널이 목록 위를 덮는 기준면이다 */}
      <div className="relative flex min-h-0 flex-1 overflow-hidden">
        {/* 목록 — 패널이 열리면 flex 형제의 너비만큼 밀리며 좁아진다. 자기 스크롤을 갖는다 */}
        <div className="min-w-0 flex-1 overflow-y-auto">
          <ol className="mx-auto flex w-full max-w-(--content-max-width) flex-col px-6 py-6">
            {entries.map((entry, index) => {
              // 추정(FORECAST)과 기록(ACTUAL)이 갈리는 지점 — 어디까지가 추측인지 한 번 못 박는다
              const startsHistory =
                entry.kind === 'ACTUAL' && entries[index - 1]?.kind === 'FORECAST';

              return (
                <Fragment key={`${entry.periodStart}-${entry.kind}`}>
                  {startsHistory && (
                    <li className="flex gap-3">
                      {/* 레일은 끊기지 않게 이어 두고, 오른쪽에만 구분선을 얹는다 */}
                      <div className="flex w-3 shrink-0 flex-col items-center" aria-hidden>
                        <span className="bg-border w-px flex-1" />
                      </div>
                      <div className="flex min-w-0 flex-1 items-center gap-2 pb-2">
                        <span className="text-text-secondary shrink-0 text-xs">
                          여기부터 지나간 주
                        </span>
                        <span className="bg-border h-px flex-1" aria-hidden />
                      </div>
                    </li>
                  )}
                  <TimelineEntryCard
                    entry={entry}
                    now={now}
                    isLast={index === entries.length - 1}
                    isSelected={selected?.periodStart === entry.periodStart}
                    // 같은 카드를 다시 누르면 닫힌다 — 닫기 버튼까지 가지 않아도 되게
                    onSelect={() =>
                      setSelectedWeek((prev) =>
                        prev === entry.periodStart ? null : entry.periodStart,
                      )
                    }
                  />
                </Fragment>
              );
            })}
          </ol>
        </div>

        {/* 상세 — 오버레이 모달이 아니라 목록 옆에 놓인 형제다(스크림 없음, 목록은 계속 보인다).
            lg 아래에서는 좌우로 나누면 둘 다 못 읽으므로 목록 위를 전체 폭으로 덮는다.
            그때도 목록은 언마운트하지 않아 닫으면 보던 스크롤 위치로 그대로 돌아온다. */}
        <aside
          inert={!selected}
          aria-hidden={!selected}
          aria-label="구간 상세"
          className={`bg-bg-primary z-10 flex shrink-0 overflow-hidden transition-[width,transform,opacity] duration-200 ease-out max-lg:absolute max-lg:inset-0 motion-reduce:transition-none ${
            selected
              ? 'max-lg:translate-x-0 max-lg:opacity-100 lg:w-(--thread-panel-width) xl:w-(--timeline-detail-width)'
              : 'max-lg:pointer-events-none max-lg:translate-x-full max-lg:opacity-0 lg:w-0'
          }`}
        >
          {/* 안쪽은 너비를 고정한다 — 바깥이 줄어드는 동안 글이 다시 흐르면(리플로) 접히는
              모습이 요동친다. 고정해 두면 잘려 나가기만 한다 */}
          <div className="border-border flex h-full w-full shrink-0 flex-col lg:w-(--thread-panel-width) lg:border-l xl:w-(--timeline-detail-width)">
            {shown && (
              <TimelineDetailPanel
                // 다른 구간을 고르면 '외 N건' 펼침 같은 패널 안 상태를 처음부터 다시 시작한다
                key={shown.periodStart}
                entry={shown}
                projectId={projectId}
                now={now}
                onClose={() => setSelectedWeek(null)}
              />
            )}
          </div>
        </aside>
      </div>
    </div>
  );
}

export default function TimelinePage() {
  // useSearchParams 는 Suspense 경계가 필요하다 (대시보드와 같은 패턴).
  // fallback 을 비워 두면 서버가 보낸 HTML 이 하이드레이션 전까지 빈 화면이라
  // 목록과 같은 로딩 표시를 그대로 둔다 — 기다림은 기다림으로 보여준다.
  return (
    <Suspense
      fallback={
        <div className="flex h-full items-center justify-center">
          <Loader label="타임라인을 불러오는 중..." />
        </div>
      }
    >
      <TimelineContent />
    </Suspense>
  );
}
