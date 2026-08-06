'use client';

import { History } from 'lucide-react';
import { useParams } from 'next/navigation';
import { Fragment } from 'react';

import { Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { useNow } from '@/hooks/useNow';
import { useTimeline } from '@/hooks/useTimeline';

import { TimelineEntryCard } from './components/TimelineEntryCard';

/**
 * 프로젝트 연혁 — 주 단위로 흐르는 세로 목록. **미래가 위, 과거가 아래**다
 * (서버가 periodStart 내림차순으로 준다).
 *
 * 읽는 글이 아니라 훑는 뷰다: 기본은 전부 접힌 상태고, 궁금한 주만 펼친다.
 */
export default function TimelinePage() {
  const { projectId } = useParams<{ projectId: string }>();
  // 주가 바뀌면 '이번 주' 라벨도 따라가야 한다. 구간은 주 단위라 5분이면 충분히 촘촘하다.
  const now = useNow(5 * 60_000);
  const { data: entries = [], isLoading } = useTimeline(projectId);

  const header = (
    <GlobalHeaderPortal slot="left">
      {/* 아이콘은 사이드바 항목과 같은 것을 쓰고, 색은 옆 텍스트를 따라간다(색을 지정하지 않는다) */}
      <h1 className="text-h3 flex min-w-0 items-center gap-2 font-semibold">
        <History size={16} className="shrink-0" />
        <span className="truncate">연혁</span>
      </h1>
    </GlobalHeaderPortal>
  );

  if (isLoading) {
    return (
      <>
        {header}
        <div className="flex h-full items-center justify-center">
          <Loader label="연혁을 불러오는 중..." />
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
            아직 정리된 연혁이 없습니다. 회의가 끝나고 회의록이 쌓이면 한 주씩 묶어 요약해 드려요.
          </p>
        </div>
      </>
    );
  }

  return (
    <div className="flex h-full flex-col">
      {header}
      <div className="min-h-0 flex-1 overflow-y-auto">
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
                  projectId={projectId}
                  now={now}
                  isLast={index === entries.length - 1}
                />
              </Fragment>
            );
          })}
        </ol>
      </div>
    </div>
  );
}
