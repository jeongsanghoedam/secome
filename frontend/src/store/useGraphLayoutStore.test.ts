import { beforeEach, describe, expect, it } from 'vitest';

import { useGraphLayoutStore } from './useGraphLayoutStore';

beforeEach(() => useGraphLayoutStore.setState({ layouts: {} }));

describe('useGraphLayoutStore', () => {
  it('프로젝트별로 레이아웃을 저장한다', () => {
    const { save } = useGraphLayoutStore.getState();
    save('1', { a: { x: 1, y: 2, z: 3 } });
    save('2', { b: { x: 4, y: 5, z: 6 } });

    expect(useGraphLayoutStore.getState().layouts).toEqual({
      '1': { a: { x: 1, y: 2, z: 3 } },
      '2': { b: { x: 4, y: 5, z: 6 } },
    });
  });

  it('같은 프로젝트를 다시 저장하면 교체한다', () => {
    const { save } = useGraphLayoutStore.getState();
    save('1', { a: { x: 1, y: 1, z: 1 } });
    save('1', { b: { x: 2, y: 2, z: 2 } });

    expect(useGraphLayoutStore.getState().layouts['1']).toEqual({ b: { x: 2, y: 2, z: 2 } });
  });

  it('clear 는 해당 프로젝트만 지운다', () => {
    const { save, clear } = useGraphLayoutStore.getState();
    save('1', { a: { x: 1, y: 1, z: 1 } });
    save('2', { b: { x: 2, y: 2, z: 2 } });

    clear('1');

    expect(useGraphLayoutStore.getState().layouts).toEqual({ '2': { b: { x: 2, y: 2, z: 2 } } });
  });
});
