import type { TimelineEntry, TimelineLinks } from '@/hooks/useTimeline';

/**
 * 타임라인의 한 구간 = **한국 시각 기준 월요일~일요일**이고, 서버가 주는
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

/** 구간이 보여 주는 숫자 한 쌍. 라벨과 수를 붙이지 않고 따로 주는 이유는 아래 참고. */
export interface TimelineCount {
  label: string;
  count: number;
  /** `제안 2건` 처럼 수 뒤에 붙는 단위. 없으면 수로 끝난다 */
  unit?: string;
}

/**
 * 구간의 숫자들 — 결정 8, 문서 4, 미결 4…
 *
 * **문자열로 붙여 내보내지 않는다.** `결정 8 · 문서 4 · 미결 4` 한 덩어리는 훑어서
 * 읽히지 않는다는 지적이 있었다 — 화면이 라벨과 수를 다른 색·굵기로 세울 수 있어야
 * 눈이 "무엇이 몇 건인지"를 따로 집는다.
 *
 * 0 인 항목은 지운다. "해결 0"은 알려 주는 게 없으면서 다른 숫자를 묻히게 한다.
 * FORECAST 는 숫자가 전부 0 이라(계약) 대신 제안 건수를 세어 준다.
 */
export function timelineCounts(entry: TimelineEntry): TimelineCount[] {
  if (entry.kind === 'FORECAST') {
    const forecasts = entry.body.forecasts?.length ?? 0;
    // '제안 2' 는 무엇의 2 인지 흐리다 — 이 갈래만 단위를 붙인다
    return forecasts > 0 ? [{ label: '제안', count: forecasts, unit: '건' }] : [];
  }

  return (
    [
      ['결정', entry.decisionCount],
      ['문서', entry.appliedRevisionCount],
      ['미결', entry.openIssueCount],
      ['해결', entry.resolvedCount],
      ['회의', entry.meetingCount],
    ] as const
  )
    .filter(([, count]) => count > 0)
    .map(([label, count]) => ({ label, count }));
}

/**
 * 셀 것이 하나도 없을 때 숫자 자리를 대신하는 한 줄, 그리고 숫자들의 글자 표현.
 * 빈 자리를 비워 두면 "아직 안 만들어졌다"와 "만들었는데 아무것도 없다"가 구별되지 않는다.
 */
export function countsLabel(entry: TimelineEntry): string {
  const counts = timelineCounts(entry);
  if (counts.length === 0) return entry.kind === 'FORECAST' ? '제안 없음' : '기록 없음';
  return counts.map(({ label, count, unit }) => `${label} ${count}${unit ?? ''}`).join(' · ');
}

/**
 * 문서 제목 → 문서 id 색인. `body.changedDocs` 에는 id 가 없고 제목만 있어서,
 * `links.documents` 와 **제목으로** 맞춰야 문서로 갈 수 있다(둘의 제목이 같다는 것이 계약).
 *
 * 색인에 없는 제목은 링크를 걸지 않는다 — 문서가 지워졌거나 계약이 어긋난 경우인데,
 * 링크를 못 걸어도 그 줄의 내용은 그대로 보여야 한다.
 *
 * 같은 제목의 문서가 둘이면 그 제목은 아예 뺀다. 어느 쪽인지 고를 근거가 없는데
 * 먼저 온 것으로 보내면 절반은 엉뚱한 문서로 간다 — 그럴 바엔 평문이 낫다.
 */
export function documentIdsByTitle(links?: TimelineLinks | null): Map<string, string> {
  const byTitle = new Map<string, string>();
  const duplicated = new Set<string>();

  for (const doc of links?.documents ?? []) {
    if (byTitle.has(doc.title)) duplicated.add(doc.title);
    else byTitle.set(doc.title, doc.id);
  }
  for (const title of duplicated) byTitle.delete(title);

  return byTitle;
}
