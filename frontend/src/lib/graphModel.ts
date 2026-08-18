import { type GraphNode } from '@/hooks/useProjectGraph';

export interface NodePosition {
  x: number;
  y: number;
  z: number;
}

/** 노드 id → 안정화된 좌표 */
export type LayoutSnapshot = Record<string, NodePosition>;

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
