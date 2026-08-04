import { describe, expect, it } from 'vitest';

import { diffLines } from './lineDiff';

describe('diffLines', () => {
  it('같은 문서는 전부 same 이다', () => {
    const lines = diffLines('하나\n둘', '하나\n둘');
    expect(lines).toEqual([
      { type: 'same', text: '하나' },
      { type: 'same', text: '둘' },
    ]);
  });

  it('추가·삭제·유지가 함께 나온다', () => {
    const lines = diffLines('하나\n둘\n셋', '하나\n둘수정\n셋\n넷');
    expect(lines).toEqual([
      { type: 'same', text: '하나' },
      { type: 'removed', text: '둘' },
      { type: 'added', text: '둘수정' },
      { type: 'same', text: '셋' },
      { type: 'added', text: '넷' },
    ]);
  });

  it('전부 삭제 / 전부 추가', () => {
    expect(diffLines('하나', '')).toEqual([
      { type: 'removed', text: '하나' },
      { type: 'added', text: '' },
    ]);
    expect(diffLines('', '하나')).toEqual([
      { type: 'removed', text: '' },
      { type: 'added', text: '하나' },
    ]);
  });

  it('추가/삭제 줄 수의 합이 보존된다 — 줄이 사라지거나 늘어나지 않는다', () => {
    const before = ['a', 'b', 'c', 'd'].join('\n');
    const after = ['a', 'x', 'c', 'y', 'z'].join('\n');
    const lines = diffLines(before, after);
    expect(lines.filter((l) => l.type !== 'added')).toHaveLength(4);
    expect(lines.filter((l) => l.type !== 'removed')).toHaveLength(5);
  });
});
