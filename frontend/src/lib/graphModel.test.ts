import { describe, expect, it } from 'vitest';

import { type GraphNode } from '@/hooks/useProjectGraph';

import { seedNodePositions, snapshotPositions, type LayoutSnapshot } from './graphModel';

const node = (id: string, over: Partial<GraphNode> = {}): GraphNode => ({
  id,
  type: 'DOCUMENT',
  label: id,
  category: null,
  folderId: null,
  refId: id,
  degree: 1,
  ...over,
});

describe('seedNodePositions', () => {
  const layout: LayoutSnapshot = {
    a: { x: 1, y: 2, z: 3 },
    b: { x: 4, y: 5, z: 6 },
  };

  it('모든 노드 좌표가 캐시에 있으면 좌표를 붙여 돌려준다', () => {
    const result = seedNodePositions([node('a'), node('b')], layout);

    expect(result).not.toBeNull();
    expect(result![0]).toMatchObject({ id: 'a', x: 1, y: 2, z: 3 });
    expect(result![1]).toMatchObject({ id: 'b', x: 4, y: 5, z: 6 });
  });

  // 부분 복원을 허용하면 새 노드만 원점에서 출발해 기존 배치를 밀어낸다
  it('노드가 하나라도 캐시에 없으면 null 을 준다', () => {
    expect(seedNodePositions([node('a'), node('c')], layout)).toBeNull();
  });

  it('캐시가 없으면 null 을 준다', () => {
    expect(seedNodePositions([node('a')], undefined)).toBeNull();
  });

  it('노드가 없으면 null 을 준다', () => {
    expect(seedNodePositions([], layout)).toBeNull();
  });
});

describe('snapshotPositions', () => {
  it('좌표가 있는 노드만 모아 스냅샷을 만든다', () => {
    const result = snapshotPositions([
      { ...node('a'), x: 1, y: 2, z: 3 },
      { ...node('b') },
    ]);

    expect(result).toEqual({ a: { x: 1, y: 2, z: 3 } });
  });
});
