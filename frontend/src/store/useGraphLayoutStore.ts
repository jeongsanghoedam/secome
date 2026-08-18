import { create } from 'zustand';

import { type LayoutSnapshot } from '@/lib/graphModel';

interface GraphLayoutState {
  /** projectId → 안정화된 노드 좌표 */
  layouts: Record<string, LayoutSnapshot>;
  save: (projectId: string, layout: LayoutSnapshot) => void;
  clear: (projectId: string) => void;
}

/**
 * 힘 시뮬레이션이 안정화된 뒤의 노드 좌표를 담아둔다. 그래프 페이지를 다시 열었을 때
 * 200틱을 처음부터 돌리지 않고 완성된 배치로 바로 뜨게 하는 게 목적이다.
 *
 * persist 미들웨어를 쓰지 않는다 — 모듈 메모리에만 살고 새로고침하면 사라진다.
 * 직렬화 비용과 무효화 규칙을 더 짊어질 만큼 얻는 게 크지 않다.
 */
export const useGraphLayoutStore = create<GraphLayoutState>((set) => ({
  layouts: {},
  save: (projectId, layout) =>
    set((state) => ({ layouts: { ...state.layouts, [projectId]: layout } })),
  clear: (projectId) =>
    set((state) => {
      const layouts = { ...state.layouts };
      delete layouts[projectId];
      return { layouts };
    }),
}));
