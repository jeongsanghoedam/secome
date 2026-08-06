import { describe, expect, it } from 'vitest';

import { isRegenerationRunning, regenerateButtonState } from './timelineRegeneration';

describe('isRegenerationRunning', () => {
  it('서버가 아직 일하는 두 상태만 참이다', () => {
    expect(isRegenerationRunning('PENDING')).toBe(true);
    expect(isRegenerationRunning('PROCESSING')).toBe(true);
  });

  it('끝난 상태와 잡이 없는 경우는 거짓이다 — 폴링이 멈추는 지점이다', () => {
    expect(isRegenerationRunning('COMPLETED')).toBe(false);
    expect(isRegenerationRunning('FAILED')).toBe(false);
    expect(isRegenerationRunning(undefined)).toBe(false);
  });
});

const idle = { mode: 'create', requesting: false } as const;

describe('regenerateButtonState', () => {
  it('아직 아무것도 안 눌렀으면 그냥 누를 수 있다', () => {
    expect(regenerateButtonState(idle)).toEqual({
      label: '지금 만들기',
      busy: false,
      note: null,
    });
  });

  it('모드가 문구를 가른다 — 없는 것을 만드는 자리와 있는 것을 다시 만드는 자리는 다른 말을 한다', () => {
    expect(regenerateButtonState({ ...idle, mode: 'recreate' }).label).toBe('다시 요약');
    expect(regenerateButtonState({ ...idle, mode: 'recreate', requesting: true }).label).toBe(
      '요약하는 중',
    );
    expect(regenerateButtonState({ ...idle, requesting: true }).label).toBe('만드는 중');
  });

  it('요청이 나간 순간부터 진행 중이다 — 첫 폴링 응답을 기다리는 틈에 두 번 눌리면 안 된다', () => {
    const state = regenerateButtonState({ ...idle, requesting: true });

    expect(state.busy).toBe(true);
    expect(state.note?.tone).toBe('info');
  });

  it('PENDING·PROCESSING 은 같은 진행 중으로 보인다', () => {
    expect(regenerateButtonState({ ...idle, status: 'PENDING' }).busy).toBe(true);
    expect(regenerateButtonState({ ...idle, status: 'PROCESSING' }).busy).toBe(true);
  });

  it('걸리는 시간을 말해 준다 — 70초짜리 작업이라 침묵하면 멈춘 화면으로 읽힌다', () => {
    expect(regenerateButtonState({ ...idle, status: 'PROCESSING' }).note?.text).toContain('1분');
  });

  it('실패하면 이유를 그대로 옮기고 다시 누를 수 있게 연다', () => {
    const state = regenerateButtonState({
      ...idle,
      status: 'FAILED',
      failureReason: '회의록 본문이 비어 있어 요약할 근거를 찾지 못했습니다.',
    });

    expect(state).toEqual({
      label: '다시 시도',
      busy: false,
      note: { text: '회의록 본문이 비어 있어 요약할 근거를 찾지 못했습니다.', tone: 'error' },
    });
  });

  it('실패인데 이유가 비어 있어도 빈 줄을 남기지 않는다', () => {
    expect(regenerateButtonState({ ...idle, status: 'FAILED', failureReason: null }).note).toEqual({
      text: '요약을 만들지 못했어요.',
      tone: 'error',
    });
  });

  it('COMPLETED 는 처음 상태로 돌아간다 — 결과는 연혁 목록이 보여 준다', () => {
    expect(regenerateButtonState({ ...idle, status: 'COMPLETED' })).toEqual({
      label: '지금 만들기',
      busy: false,
      note: null,
    });
  });
});
