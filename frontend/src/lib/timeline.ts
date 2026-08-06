import type { TimelineEntry } from '@/hooks/useTimeline';

/**
 * 연혁(timeline)의 한 구간 = **한국 시각 기준 월요일~일요일**이고, 서버가 주는
 * `periodStart` 는 그 주 월요일의 날짜(`YYYY-MM-DD`)다.
 *
 * 계산을 전부 KST 로 고정하는 이유: 로컬 `Date` 로 주를 구하면 브라우저 타임존에 따라
 * 일요일 밤/월요일 새벽에 한 주가 통째로 밀려, 서버가 "이번 주"라고 보낸 구간을 화면은
 * "지난주"로 읽는다. 날짜만 있는 문자열도 같은 이유로 UTC 자정으로 파싱하고
 * UTC 게터로만 다룬다(로컬 파싱은 타임존에 따라 하루 어긋난다).
 */
const KST_OFFSET_MS = 9 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;
const WEEK_MS = 7 * DAY_MS;

/** `YYYY-MM-DD` → UTC 자정 Date. 반드시 `getUTC*` 로만 읽는다. */
function parseDateOnly(date: string): Date {
  return new Date(`${date}T00:00:00Z`);
}

/**
 * 그 시각이 속한 주의 월요일(KST). `weekOffset` 으로 앞뒤 주를 집는다
 * (-1 = 지난주, +1 = 다음 주).
 */
export function kstWeekStart(at: number, weekOffset = 0): string {
  // UTC 게터로 KST 달력 필드를 읽기 위해 9시간 시프트한 Date
  const kst = new Date(at + KST_OFFSET_MS);
  const sinceMonday = (kst.getUTCDay() + 6) % 7; // 월=0 … 일=6
  kst.setUTCDate(kst.getUTCDate() - sinceMonday + weekOffset * 7);
  return kst.toISOString().slice(0, 10);
}

/** 지금 주를 0 으로 본 구간의 위치. 미래가 양수다(다음 주 = 1). */
export function weekOffsetFrom(periodStart: string, now: number): number {
  const current = parseDateOnly(kstWeekStart(now)).getTime();
  return Math.round((parseDateOnly(periodStart).getTime() - current) / WEEK_MS);
}

/** 구간 라벨 `8/3 – 8/9`. 연도는 넣지 않는다 — 목록 자체가 시간순이라 중복 정보다. */
export function weekRangeLabel(periodStart: string): string {
  const start = parseDateOnly(periodStart);
  const end = new Date(start.getTime() + 6 * DAY_MS);
  const label = (date: Date) => `${date.getUTCMonth() + 1}/${date.getUTCDate()}`;
  return `${label(start)} – ${label(end)}`;
}

/**
 * 지금과 가까운 주에만 붙는 말 라벨. 두 주 넘게 떨어지면 `null` —
 * "5주 전"은 날짜 범위보다 알려 주는 게 없으면서 줄만 길어진다.
 */
export function weekRelativeLabel(periodStart: string, now: number): string | null {
  switch (weekOffsetFrom(periodStart, now)) {
    case -1:
      return '지난주';
    case 0:
      return '이번 주';
    case 1:
      return '다음 주';
    default:
      return null;
  }
}

/**
 * 접힌 구간이 보여 주는 숫자 한 줄 — `결정 8 · 문서 4 · 미결 4`.
 *
 * 0 인 항목은 지운다. "해결 0"은 알려 주는 게 없으면서 다른 숫자를 묻히게 한다.
 * FORECAST 는 숫자가 전부 0 이라(계약) 대신 제안 건수를 세어 준다.
 */
export function countsLabel(entry: TimelineEntry): string {
  if (entry.kind === 'FORECAST') {
    const forecasts = entry.body.forecasts?.length ?? 0;
    return forecasts > 0 ? `제안 ${forecasts}건` : '제안 없음';
  }

  const parts = [
    ['결정', entry.decisionCount],
    ['문서', entry.appliedRevisionCount],
    ['미결', entry.openIssueCount],
    ['해결', entry.resolvedCount],
    ['회의', entry.meetingCount],
  ] as const;

  return (
    parts
      .filter(([, count]) => count > 0)
      .map(([label, count]) => `${label} ${count}`)
      .join(' · ') || '기록 없음'
  );
}
