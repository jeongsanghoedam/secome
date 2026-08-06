import { type GraphLink, type GraphNode } from '@/hooks/useProjectGraph';

export interface NodePosition {
  x: number;
  y: number;
  z: number;
}

/** 노드 id → 안정화된 좌표 */
export type LayoutSnapshot = Record<string, NodePosition>;

const SELECTED_FOLDER_PARTICLES = 4;

/**
 * 백엔드는 HIERARCHY 를 자식 → 부모(문서 → 폴더, 하위 폴더 → 상위 폴더) 방향으로 준다.
 * 파티클은 항상 source → target 으로 흐르므로, 폴더에서 문서로 쏘려면 이 타입만 뒤집어야 한다.
 * force 시뮬레이션은 distance/strength 모두 방향에 대칭이라 물리적 부작용이 없고,
 * 인접 목록도 양방향으로 만들고 있어서 호버 하이라이트에도 영향이 없다.
 *
 * 백엔드를 고치지 않는 이유: 엣지 방향은 표현 계층 관심사다. "자식이 부모를 가리킨다"는
 * 모델링은 그 자체로 타당하고, 다른 소비자가 화면 연출 때문에 뒤집힌 방향을 물려받을 이유가 없다.
 */
export function normalizeLinkDirection(links: GraphLink[]): GraphLink[] {
  return links.map((link) =>
    link.type === 'HIERARCHY'
      ? { ...link, source: link.target, target: link.source }
      : { ...link },
  );
}

/**
 * 캐시된 좌표로 노드를 시드한다. **모든** 노드의 좌표가 있을 때만 성공하고, 하나라도 없으면
 * null 을 준다 — 부분 복원을 허용하면 새 노드만 원점 근처에서 출발해 기존 배치를 밀어내며
 * 레이아웃이 뒤틀린다. 문서가 추가되면 한 번 더 계산하는 편이 예측 가능하다.
 */
export function seedNodePositions<T extends GraphNode>(
  nodes: T[],
  layout: LayoutSnapshot | undefined,
): (T & NodePosition)[] | null {
  if (!layout || nodes.length === 0) return null;
  if (!nodes.every((node) => layout[node.id] !== undefined)) return null;

  return nodes.map((node) => ({ ...node, ...layout[node.id] }));
}

/** 시뮬레이션이 노드 객체에 심어둔 좌표를 걷어 캐시 형태로 만든다 */
export function snapshotPositions(
  nodes: Array<GraphNode & Partial<NodePosition>>,
): LayoutSnapshot {
  const snapshot: LayoutSnapshot = {};

  for (const node of nodes) {
    if (node.x !== undefined && node.y !== undefined && node.z !== undefined) {
      snapshot[node.id] = { x: node.x, y: node.y, z: node.z };
    }
  }

  return snapshot;
}

/**
 * 엣지에 흘릴 파티클 개수. 선택된 폴더에서 뻗어나가는 엣지만 흐르고 나머지는 전부 멈춰 있다 —
 * 평소에 정지해 있어야 클릭 순간의 변화가 읽힌다. (#408 은 REFERENCE/MEETING_REF 에 항상
 * 2개를 흘렸는데, 그 상태에서는 폴더를 클릭해도 눈에 띄는 변화가 없다.)
 *
 * 타입을 보지 않는 이유: 백엔드에서 폴더 노드에 붙을 수 있는 엣지는 HIERARCHY 뿐이다.
 * 참조는 문서↔문서, 회의 참조는 회의록↔문서, 키워드는 문서·회의록끼리만 잇는다.
 * 따라서 source 가 선택된 폴더인지만 보면 되고, 하위 폴더로 뻗는 엣지도 자연히 포함된다.
 *
 * sourceId 는 normalizeLinkDirection 을 거친 뒤의 값이어야 한다(폴더가 source).
 */
export function linkParticleCount(sourceId: string, selectedFolderId: string | null): number {
  return selectedFolderId !== null && sourceId === selectedFolderId
    ? SELECTED_FOLDER_PARTICLES
    : 0;
}
