import { describe, expect, it } from 'vitest';

import type { TimelineEntry } from '@/hooks/useTimeline';

import {
  countsLabel,
  documentIdsByTitle,
  kstWeekStart,
  weekOffsetFrom,
  weekRangeLabel,
  weekRelativeLabel,
} from './timeline';

/** 2026-08-06(목) 14:00 KST = 05:00 UTC */
const THURSDAY = Date.parse('2026-08-06T05:00:00Z');

describe('kstWeekStart', () => {
  it('그 주 월요일을 준다', () => {
    expect(kstWeekStart(THURSDAY)).toBe('2026-08-03');
  });

  it('월요일 자신도, 일요일도 같은 주로 묶는다', () => {
    expect(kstWeekStart(Date.parse('2026-08-03T00:00:00+09:00'))).toBe('2026-08-03');
    expect(kstWeekStart(Date.parse('2026-08-09T23:59:00+09:00'))).toBe('2026-08-03');
  });

  it('KST 로 판정한다 — 일요일 밤 UTC 는 아직 같은 주다', () => {
    // 2026-08-09(일) 23:00 KST = 14:00 UTC. UTC 로 계산했다면 8/3 주가 아니라 그대로지만,
    // 한 시간 뒤(월요일 00:30 KST = 일 15:30 UTC)는 다음 주여야 한다.
    expect(kstWeekStart(Date.parse('2026-08-09T14:00:00Z'))).toBe('2026-08-03');
    expect(kstWeekStart(Date.parse('2026-08-09T15:30:00Z'))).toBe('2026-08-10');
  });

  it('offset 으로 앞뒤 주를 집는다', () => {
    expect(kstWeekStart(THURSDAY, -1)).toBe('2026-07-27');
    expect(kstWeekStart(THURSDAY, 2)).toBe('2026-08-17');
  });
});

describe('weekOffsetFrom', () => {
  it('미래가 양수다', () => {
    expect(weekOffsetFrom('2026-08-03', THURSDAY)).toBe(0);
    expect(weekOffsetFrom('2026-07-27', THURSDAY)).toBe(-1);
    expect(weekOffsetFrom('2026-08-17', THURSDAY)).toBe(2);
  });
});

describe('weekRangeLabel', () => {
  it('월요일~일요일 범위로 적는다', () => {
    expect(weekRangeLabel('2026-08-03')).toBe('8/3 – 8/9');
  });

  it('달을 넘어가도 끝 날짜를 그대로 적는다', () => {
    expect(weekRangeLabel('2026-07-27')).toBe('7/27 – 8/2');
  });
});

describe('weekRelativeLabel', () => {
  it('가까운 주만 말로 적는다', () => {
    expect(weekRelativeLabel('2026-08-03', THURSDAY)).toBe('이번 주');
    expect(weekRelativeLabel('2026-07-27', THURSDAY)).toBe('지난주');
    expect(weekRelativeLabel('2026-08-10', THURSDAY)).toBe('다음 주');
    expect(weekRelativeLabel('2026-08-17', THURSDAY)).toBeNull();
  });
});

const entry = (overrides: Partial<TimelineEntry>): TimelineEntry => ({
  periodStart: '2026-08-03',
  kind: 'ACTUAL',
  headline: '아무 제목',
  meetingCount: 0,
  decisionCount: 0,
  appliedRevisionCount: 0,
  openIssueCount: 0,
  resolvedCount: 0,
  generatedAt: '2026-08-10T00:05:00Z',
  body: {},
  ...overrides,
});

describe('countsLabel', () => {
  it('0 인 항목은 지운다', () => {
    expect(
      countsLabel(entry({ decisionCount: 8, appliedRevisionCount: 4, openIssueCount: 4 })),
    ).toBe('결정 8 · 문서 4 · 미결 4');
  });

  it('FORECAST 는 숫자가 전부 0 이라 제안 건수를 센다', () => {
    expect(
      countsLabel(
        entry({
          kind: 'FORECAST',
          body: {
            forecasts: [
              { horizon: 'NEXT', statement: 'a', reason: 'r', confidence: 'HIGH' },
              { horizon: 'NEXT', statement: 'b', reason: 'r', confidence: 'LOW' },
            ],
          },
        }),
      ),
    ).toBe('제안 2건');
  });

  it('셀 것이 하나도 없으면 빈 문자열 대신 말로 적는다', () => {
    expect(countsLabel(entry({}))).toBe('기록 없음');
  });
});

describe('documentIdsByTitle', () => {
  it('제목으로 문서 id 를 찾는다', () => {
    const index = documentIdsByTitle({
      meetings: [],
      documents: [
        { id: 'uuid-a', title: '쇼핑몰 요구사항 명세서' },
        { id: 'uuid-b', title: '반품·환불 정책' },
      ],
    });

    expect(index.get('쇼핑몰 요구사항 명세서')).toBe('uuid-a');
    expect(index.get('반품·환불 정책')).toBe('uuid-b');
  });

  it('links 가 없거나 null 이면 빈 색인이다 — FORECAST 구간이 그렇다', () => {
    expect(documentIdsByTitle(null).size).toBe(0);
    expect(documentIdsByTitle(undefined).size).toBe(0);
  });

  it('색인에 없는 제목은 undefined — 그 줄은 링크 없이 평문으로 남는다', () => {
    const index = documentIdsByTitle({
      meetings: [],
      documents: [{ id: 'uuid-a', title: '쇼핑몰 요구사항 명세서' }],
    });

    expect(index.get('API 명세 - 주문')).toBeUndefined();
  });

  it('같은 제목이 둘이면 아예 뺀다 — 절반은 엉뚱한 문서로 갈 링크다', () => {
    const index = documentIdsByTitle({
      meetings: [],
      documents: [
        { id: 'uuid-a', title: '회의록' },
        { id: 'uuid-b', title: '회의록' },
        { id: 'uuid-c', title: '팀 R&R' },
      ],
    });

    expect(index.has('회의록')).toBe(false);
    expect(index.get('팀 R&R')).toBe('uuid-c');
  });
});
