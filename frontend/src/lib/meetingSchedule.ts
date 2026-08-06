/**
 * 회의 시작 5분 전부터 입장이 열린다.
 *
 * 같은 값이 두 곳의 기준이다 — 입장 허용 시점(useCanJoin)과 **회의를 만들 수 있는 하한**
 * (시작이 5분보다 가까운 회의는 만든 즉시 입장 상태가 되어 준비할 시간이 없다).
 */
export const JOIN_WINDOW_MS = 5 * 60_000;

/** 시작 시각을 기준으로 본 회의의 지금 상태 */
export type MeetingPhase =
  /** 오늘이 아닌 예정 회의 */
  | 'UPCOMING'
  /** 오늘 시작하지만 아직 입장 전 */
  | 'TODAY'
  /** 5분 안에 시작 — 입장할 수 있다 */
  | 'JOINABLE'
  /** 시작 시각이 지났다 */
  | 'LIVE';

function isSameDay(a: Date, b: Date): boolean {
  return (
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate()
  );
}

/**
 * `now` 를 인자로 받는다 — 컴포넌트가 일정 간격으로 갱신한 시각(useNow)을 넘겨야
 * 시간이 흐르는 동안 배지가 바뀐다. 함수 안에서 Date.now() 를 부르면 리렌더가 없어 멈춘다.
 */
export function meetingPhase(startAt: string, now: number): MeetingPhase {
  const start = Date.parse(startAt);
  if (now >= start) return 'LIVE';
  if (start - now <= JOIN_WINDOW_MS) return 'JOINABLE';
  return isSameDay(new Date(start), new Date(now)) ? 'TODAY' : 'UPCOMING';
}

const timeFormat = new Intl.DateTimeFormat('ko-KR', {
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
});
const dateFormat = new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric' });

/**
 * 사이드바 한 줄에 들어가는 시작 시각. 오늘·내일은 날짜 대신 말로 적는다 —
 * "8월 6일 14:30" 보다 "오늘 14:30" 이 좁은 폭에서 더 빨리 읽힌다.
 */
export function formatMeetingStart(startAt: string, now: number): string {
  const start = new Date(startAt);
  const today = new Date(now);
  const tomorrow = new Date(now);
  tomorrow.setDate(tomorrow.getDate() + 1);

  const time = timeFormat.format(start);
  if (isSameDay(start, today)) return `오늘 ${time}`;
  if (isSameDay(start, tomorrow)) return `내일 ${time}`;
  return `${dateFormat.format(start)} ${time}`;
}

/** `datetime-local` 대신 쓰는 date/time 두 입력의 값 */
export interface StartInput {
  /** YYYY-MM-DD (로컬) */
  date: string;
  /** HH:mm (로컬) */
  time: string;
}

function pad(value: number): string {
  return String(value).padStart(2, '0');
}

export function toStartInput(at: Date): StartInput {
  return {
    date: `${at.getFullYear()}-${pad(at.getMonth() + 1)}-${pad(at.getDate())}`,
    time: `${pad(at.getHours())}:${pad(at.getMinutes())}`,
  };
}

/** 두 입력을 로컬 시각으로 합친다. 비었거나 형식이 깨지면 NaN */
export function startInputToMs({ date, time }: StartInput): number {
  if (!date || !time) return NaN;
  return new Date(`${date}T${time}`).getTime();
}

/**
 * 만들 수 있는 가장 이른 시작 시각 = 다음 분 + 5분.
 *
 * 초를 버리지 않고 그대로 5분을 더하면 남은 시간이 4분 59초로 계산돼, 기본값을 그대로 두고
 * 만들기를 눌렀을 때 하한에 걸린다. 다음 분으로 올려 5~6분 사이를 확보한다.
 */
export function earliestStart(now: number): Date {
  const at = new Date(now);
  at.setSeconds(0, 0);
  at.setMinutes(at.getMinutes() + 1);
  return new Date(at.getTime() + JOIN_WINDOW_MS);
}
