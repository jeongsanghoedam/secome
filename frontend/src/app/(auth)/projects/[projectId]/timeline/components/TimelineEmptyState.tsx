'use client';

import { History, Sparkles } from 'lucide-react';

import { Button } from '@/components/common';
import { useTimelineRegeneration } from '@/hooks/useTimelineRegeneration';
import { kstWeekStart } from '@/lib/timeline';

/**
 * 항목이 한 건도 없을 때. **여기가 첫 구간을 만드는 유일한 입구다.**
 *
 * 주간 배치는 월요일 아침에 **지난** 구간만 돈다. 그래서 기능이 켜진 주에는 회의록이 아무리
 * 쌓여 있어도 다음 월요일까지 화면이 비어 있고, 그동안 사용자가 할 수 있는 일이 없으면
 * "아직 안 만들어졌다"와 "기능이 없다"가 구별되지 않는다 — 이번 주를 지금 만들 수 있게 연다.
 *
 * 만들 수 있는 구간을 이번 주 하나로 둔다. 주를 고르게 하면 회의록이 없는 주를 골라 실패를
 * 받는 길이 함께 열리는데, 사용자가 그 결과를 미리 알 방법이 화면에 없다.
 */
export function TimelineEmptyState({ projectId, now }: { projectId: string; now: number }) {
  // 서버가 구간을 KST 로 가르므로 '이번 주' 도 KST 로 구한다 — 브라우저 로컬 요일로 구하면
  // 일요일 밤에 서버가 400 으로 돌려보내는 다음 주 월요일을 보내게 된다
  const generation = useTimelineRegeneration(projectId, kstWeekStart(now), 'create');

  return (
    <div className="flex h-full flex-col items-center justify-center gap-4 p-8 text-center">
      <History size={40} className="text-text-muted" />
      <p className="text-text-secondary max-w-sm text-sm break-keep">
        아직 정리된 타임라인이 없습니다. 회의록이 쌓이면 매주 월요일 아침에 지난 한 주를 묶어 요약해
        드려요. 이번 주 회의록으로 지금 만들어 볼 수도 있습니다.
      </p>
      <Button isLoading={generation.button.busy} onClick={generation.regenerate}>
        {/* 진행 중에는 Button 이 스피너를 대신 그린다 — 아이콘 둘이 겹치지 않게 비운다 */}
        {!generation.button.busy && <Sparkles size={14} className="mr-1.5" />}
        {generation.button.label}
      </Button>
      {/* 실패 이유는 서버 문장을 그대로 옮긴다 — 무엇이 걸렸는지는 우리가 고쳐 쓸 수 없다.
          진행 중 안내도 이 자리다: 1분 넘게 걸리는 작업이라 침묵하면 멈춘 화면으로 읽힌다 */}
      {generation.button.note && (
        <p
          role="status"
          className={`max-w-sm text-xs break-keep ${
            generation.button.note.tone === 'error' ? 'text-error' : 'text-text-secondary'
          }`}
        >
          {generation.button.note.text}
        </p>
      )}
    </div>
  );
}
