import { describe, expect, it } from 'vitest';

import { type GraphLink, type GraphNode } from '@/hooks/useProjectGraph';

import {
  linkParticleCount,
  normalizeLinkDirection,
  seedNodePositions,
  snapshotPositions,
  type LayoutSnapshot,
} from './graphModel';

const link = (over: Partial<GraphLink> = {}): GraphLink => ({
  source: 'DOCUMENT:d1',
  target: 'FOLDER:f1',
  type: 'HIERARCHY',
  weight: 3,
  ...over,
});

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

describe('normalizeLinkDirection', () => {
  // 백엔드는 자식 → 부모(문서 → 폴더)로 주는데, 파티클은 source → target 으로만 흐른다
  it('HIERARCHY 는 폴더가 source 가 되도록 뒤집는다', () => {
    const [result] = normalizeLinkDirection([link()]);

    expect(result.source).toBe('FOLDER:f1');
    expect(result.target).toBe('DOCUMENT:d1');
  });

  it('HIERARCHY 가 아닌 엣지는 방향을 그대로 둔다', () => {
    const types = ['REFERENCE', 'MEETING_REF', 'KEYWORD'] as const;

    for (const type of types) {
      const [result] = normalizeLinkDirection([link({ source: 'a', target: 'b', type })]);
      expect([result.source, result.target]).toEqual(['a', 'b']);
    }
  });

  it('원본 배열과 원소를 변형하지 않는다', () => {
    const original = link();
    normalizeLinkDirection([original]);

    expect(original.source).toBe('DOCUMENT:d1');
  });

  it('type 과 weight 는 보존한다', () => {
    const [result] = normalizeLinkDirection([link({ weight: 7 })]);

    expect(result.type).toBe('HIERARCHY');
    expect(result.weight).toBe(7);
  });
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

describe('linkParticleCount', () => {
  it('선택된 폴더에서 뻗어나가는 엣지는 4개를 흘린다', () => {
    expect(linkParticleCount('FOLDER:f1', 'FOLDER:f1')).toBe(4);
  });

  it('선택되지 않은 폴더에서 뻗어나가는 엣지는 흘리지 않는다', () => {
    expect(linkParticleCount('FOLDER:f2', 'FOLDER:f1')).toBe(0);
  });

  // 평소에는 완전히 정지해 있어야 클릭 순간의 변화가 읽힌다
  it('아무것도 선택하지 않았으면 어떤 엣지도 흘리지 않는다', () => {
    expect(linkParticleCount('FOLDER:f1', null)).toBe(0);
    expect(linkParticleCount('DOCUMENT:d1', null)).toBe(0);
    expect(linkParticleCount('MINUTES:m1', null)).toBe(0);
  });

  // #408 은 REFERENCE/MEETING_REF 에 항상 2개를 흘렀다 — 그 동작을 걷어냈다
  it('문서·회의록에서 나가는 엣지는 폴더 선택 중에도 흘리지 않는다', () => {
    expect(linkParticleCount('DOCUMENT:d1', 'FOLDER:f1')).toBe(0);
    expect(linkParticleCount('MINUTES:m1', 'FOLDER:f1')).toBe(0);
  });
});
