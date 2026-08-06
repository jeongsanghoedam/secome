import { describe, expect, it } from 'vitest';

import {
  earliestStart,
  formatMeetingStart,
  JOIN_WINDOW_MS,
  meetingPhase,
  startInputToMs,
  toStartInput,
} from './meetingSchedule';

/** 2026-08-06(목) 14:00 로컬 */
const NOW = new Date(2026, 7, 6, 14, 0, 0).getTime();
const at = (...args: [number, number, number, number, number]) =>
  new Date(args[0], args[1], args[2], args[3], args[4]).toISOString();

describe('meetingPhase', () => {
  it('시작 시각이 지나면 진행중', () => {
    expect(meetingPhase(at(2026, 7, 6, 13, 59), NOW)).toBe('LIVE');
    expect(meetingPhase(at(2026, 7, 6, 14, 0), NOW)).toBe('LIVE');
  });

  it('5분 안에 시작하면 입장 — 경계(정확히 5분)도 포함한다', () => {
    expect(meetingPhase(new Date(NOW + JOIN_WINDOW_MS).toISOString(), NOW)).toBe('JOINABLE');
    expect(meetingPhase(new Date(NOW + JOIN_WINDOW_MS + 1).toISOString(), NOW)).toBe('TODAY');
  });

  it('같은 날이면 오늘, 다른 날이면 예정', () => {
    expect(meetingPhase(at(2026, 7, 6, 23, 59), NOW)).toBe('TODAY');
    expect(meetingPhase(at(2026, 7, 7, 0, 1), NOW)).toBe('UPCOMING');
  });
});

describe('formatMeetingStart', () => {
  it('오늘·내일은 날짜 대신 말로 적는다', () => {
    expect(formatMeetingStart(at(2026, 7, 6, 9, 5), NOW)).toBe('오늘 09:05');
    expect(formatMeetingStart(at(2026, 7, 7, 14, 30), NOW)).toBe('내일 14:30');
  });

  it('그 밖에는 날짜를 붙인다', () => {
    expect(formatMeetingStart(at(2026, 7, 8, 14, 30), NOW)).toBe('8월 8일 14:30');
  });
});

describe('earliestStart', () => {
  it('초를 버리고 다음 분으로 올려 5분 이상을 확보한다', () => {
    // 14:00:30 에서 만들면 14:06 — 그대로 제출해도 남은 시간이 5분을 넘는다
    const now = new Date(2026, 7, 6, 14, 0, 30).getTime();
    const start = earliestStart(now);
    expect(toStartInput(start).time).toBe('14:06');
    expect(start.getTime() - now).toBeGreaterThan(JOIN_WINDOW_MS);
  });
});

describe('startInputToMs', () => {
  it('date + time 을 로컬 시각으로 합친다', () => {
    expect(startInputToMs({ date: '2026-08-06', time: '14:30' })).toBe(
      new Date(2026, 7, 6, 14, 30).getTime(),
    );
  });

  it('비었으면 NaN — 호출부가 제출을 막는다', () => {
    expect(startInputToMs({ date: '', time: '14:30' })).toBeNaN();
    expect(startInputToMs({ date: '2026-08-06', time: '' })).toBeNaN();
  });
});
