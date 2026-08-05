import { beforeEach, describe, expect, it } from 'vitest';

import { jobId, useJobWatchStore, type WatchedJob } from './useJobWatchStore';

const HOUR_MS = 60 * 60_000;

function put(job: Partial<WatchedJob> & Pick<WatchedJob, 'id' | 'since'>) {
  useJobWatchStore.setState({
    watched: {
      [job.id]: { type: 'minutes', projectId: '1', meetingId: '9', ...job },
    },
  });
}

beforeEach(() => useJobWatchStore.setState({ watched: {} }));

describe('useJobWatchStore', () => {
  it('감시는 종류+회의로 키가 정해지고 시작 시각이 찍힌다', () => {
    const before = Date.now();
    useJobWatchStore.getState().watch({ type: 'minutes', projectId: '1', meetingId: '9' });

    const job = useJobWatchStore.getState().watched[jobId('minutes', '9')];
    expect(job.id).toBe('minutes:9');
    // 워처가 "등록 이후에 받은 응답"만 믿으려면 since 가 반드시 있어야 한다
    expect(job.since).toBeGreaterThanOrEqual(before);
  });

  it('같은 회의의 같은 종류는 쌓이지 않고 교체된다', () => {
    const watch = useJobWatchStore.getState().watch;
    watch({ type: 'revision', projectId: '1', meetingId: '9' });
    watch({ type: 'revision', projectId: '1', meetingId: '9' });
    watch({ type: 'minutes', projectId: '1', meetingId: '9' });

    expect(Object.keys(useJobWatchStore.getState().watched).sort()).toEqual([
      'minutes:9',
      'revision:9',
    ]);
  });

  it('오래된 감시는 prune 이 걷어내고 최근 것은 남긴다', () => {
    put({ id: 'transcript:9', since: Date.now() - 7 * HOUR_MS });
    useJobWatchStore.getState().prune();
    expect(useJobWatchStore.getState().watched).toEqual({});

    put({ id: 'transcript:9', since: Date.now() - HOUR_MS });
    useJobWatchStore.getState().prune();
    expect(Object.keys(useJobWatchStore.getState().watched)).toEqual(['transcript:9']);
  });
});
