import type { TimelineEntry } from '@/hooks/useTimeline';
import { countsLabel, timelineCounts } from '@/lib/timeline';

/**
 * 구간의 숫자 줄 — 결정 8 · 문서 4 · 미결 4.
 *
 * 한 덩어리 문자열이던 것을 쌍으로 끊었다. "훑어서 안 읽힌다"는 지적의 원인은 크기가
 * 아니라 **라벨과 수가 같은 색·같은 굵기로 붙어 있던 것**이라, 라벨은 보조색으로 눕히고
 * 수만 본문색·굵게 세운다. 쌍 사이는 gap 으로 벌려 눈이 단위를 나눌 지점을 갖는다.
 *
 * 타임라인 페이지의 목록 카드와 대시보드 위젯이 같은 것을 봐야 해서 공용으로 둔다.
 */
export function TimelineCounts({
  entry,
  className = '',
}: {
  entry: TimelineEntry;
  className?: string;
}) {
  const counts = timelineCounts(entry);

  // 셀 것이 없어도 자리는 지킨다 — 숫자 줄이 통째로 사라지면 카드마다 높이가 달라지고,
  // "기록이 없다"는 사실 자체도 전달되지 않는다
  if (counts.length === 0) {
    return <div className={`text-text-secondary text-xs ${className}`}>{countsLabel(entry)}</div>;
  }

  // ul/li 가 아니라 div/span 이다 — 이 줄은 카드 버튼과 링크 **안**에 들어가고,
  // 그 안의 목록 시맨틱은 스크린리더에서 "목록, 항목 3개"라는 잡음만 만든다
  return (
    <div className={`flex flex-wrap items-baseline gap-x-3 gap-y-1 ${className}`}>
      {counts.map(({ label, count, unit }) => (
        <span key={label} className="flex items-baseline gap-1">
          <span className="text-text-secondary text-xs">{label}</span>
          <span className="text-text-primary text-xs font-semibold tabular-nums">
            {count}
            {unit}
          </span>
        </span>
      ))}
    </div>
  );
}
