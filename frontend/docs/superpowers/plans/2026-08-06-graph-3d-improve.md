# 지식 그래프 3D 2차 개선 구현 계획

> **[2026-08-06 범위 축소 안내]** 이 계획은 Task 1-6이 전부 구현되어 MR로 올라갔고
> 사용자가 실제 화면으로 검토했다. 검토 결과 **Task 1(엣지 흰색화·노드 3색 축소)** 과
> **Task 5(폴더 클릭 파티클, 엣지 방향 정규화 포함)** 는 되돌리기로 결정했다 — 화면에서
> 직접 본 뒤 마음이 바뀐 것이다. `develop`에는 어느 것도 머지된 적이 없어 이 결정에 따른
> 되돌림 작업이 필요하지 않았다(MR 자체에서 해당 커밋 범위만 걷어냈다).
> **Task 2(순수 로직 모듈, 단 `normalizeLinkDirection`/`linkParticleCount`는 함께 제거)**,
> **Task 3(레이아웃 캐시 스토어)**, **Task 4(폴더 라벨)**, **Task 6(레이아웃 세션 캐시)**
> 는 그대로 남는다. Task 1에서 나온 **폴더 반지름 확대**만은 예외적으로 유지한다.
> 아래 각 Task의 내용과 근거는 지우지 않고 그대로 둔다 — 왜 그렇게 하려 했는지의 기록은
> 되돌림 여부와 무관하게 남길 값어치가 있다. 해당 Task 제목에 `[드롭됨]` / `[유지]` 표시를
> 달았다.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 지식 그래프 3D 뷰의 엣지 가시성을 높이고, 폴더 라벨과 클릭 파티클로 계층 구조를 한눈에 읽히게 하며, 레이아웃을 세션 캐시해 재진입 시 즉시 표시한다.

**Architecture:** 순수 로직(엣지 방향 정규화, 레이아웃 시드/스냅샷, 파티클 개수 판정)을 `src/lib/graphModel.ts`로 뽑아 vitest로 검증하고, three.js 렌더링 조각(텍스트 스프라이트)은 `src/lib/graphLabelSprite.ts`로 분리한다. `GraphView.tsx`는 이들을 조립하는 역할만 남긴다. 레이아웃 캐시는 zustand 스토어(`src/store/useGraphLayoutStore.ts`)에 모듈 메모리로만 산다.

**Tech Stack:** Next.js 15 (App Router), React 19, TypeScript, react-force-graph-3d, three.js 0.185, zustand 5, vitest 4 (jsdom)

**설계 문서:** `frontend/docs/superpowers/specs/2026-08-06-graph-3d-improve-design.md`

## Global Constraints

- 모든 작업은 `frontend/` 디렉터리 안에서 이뤄진다. 백엔드는 건드리지 않는다.
- 새 npm 의존성을 추가하지 않는다. `three-spritetext`는 검토 후 기각됐다.
- 백엔드 `GraphService`, `GET /projects/{projectId}/graph` 응답 형태, `useProjectGraph` 훅, `GraphNode`/`GraphLink` 타입은 변경하지 않는다.
- 기존 동작(카메라 오빗, 노드 드래그, 별배경, 호버 하이라이트, 문서·회의록 클릭 라우팅, 폴더 클릭 시 카메라 이동)은 전부 유지한다.
- ~~**예외 — 의도한 동작 제거가 하나 있다.** `REFERENCE`/`MEETING_REF` 엣지에 항상 흐르던 파티클(#408)을 걷어낸다. 선들이 평소에 이미 움직이고 있으면 폴더 클릭 효과가 눈에 띄지 않아 Task 5의 기능이 의미를 잃는다. 파티클은 폴더를 선택한 동안, 그 폴더에서 뻗어나가는 엣지에만 흐른다.~~
  **[드롭됨]** Task 5 자체가 되돌려지면서 이 예외도 무효가 됐다. `REFERENCE`/`MEETING_REF`
  파티클은 #408 그대로 상시 2개로 남는다.
- 테스트는 순수 함수와 스토어만 대상으로 한다. WebGL 렌더 결과는 jsdom에서 검증하지 않는다.
- 주석과 테스트 이름은 한국어로 쓴다 (저장소 관례).
- 명령은 `frontend/` 에서 실행한다. 테스트는 `pnpm test`, 타입 검사는 `pnpm exec tsc --noEmit`, 린트는 `pnpm lint`.
- 그래프 라우트 경로에는 괄호와 대괄호가 들어간다. 셸에서 다룰 때 반드시 따옴표로 감싼다:
  `'src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx'`

## 확정된 값

> 아래 표 전체가 이 계획 당시의 확정값이었다. 되돌린 뒤 실제로 남은 값은 `nodeRadius`
> 뿐이다 — `[드롭됨]` 표시된 항목은 원래의 값(설계 문서 1·2·4절에 있는 "변경 전" 값)으로
> 복귀했다.

```
LINK_COLORS  [드롭됨 — 타입별 색으로 복귀]
  HIERARCHY    rgba(255, 255, 255, 0.55)
  REFERENCE    rgba(255, 255, 255, 0.75)
  MEETING_REF  rgba(255, 255, 255, 0.75)
  KEYWORD      rgba(255, 255, 255, 0.20)
  DIMMED       rgba(255, 255, 255, 0.05)

NODE_COLORS  [드롭됨 — 7색 팔레트로 복귀]
  FOLDER    #eab308
  DOCUMENT  #38bdf8
  MINUTES   #a78bfa

nodeRadius  [유지]
  FOLDER  5 + sqrt(degree) * 1.6
  그 외    3 + sqrt(degree) * 1.3

파티클 개수  [드롭됨 — #408 상시 파티클로 복귀]
  source 가 선택된 폴더인 엣지   4
  그 외                        0

  #408 의 상시 파티클(REFERENCE / MEETING_REF 에 항상 2개)은 걷어낸다.
  폴더 노드에는 HIERARCHY 엣지만 붙으므로 타입 분기가 필요 없다.

파티클 속도·굵기는 기존 전역값 유지 (speed 0.006, width 2)  [유지 — 상시 파티클에도 적용]
```

## File Structure

**생성**

| 파일 | 책임 |
| --- | --- |
| `src/lib/graphModel.ts` | 순수 그래프 변환 — 엣지 방향 정규화, 레이아웃 시드/스냅샷, 파티클 개수 판정 |
| `src/lib/graphModel.test.ts` | 위 함수들의 단위 테스트 |
| `src/lib/graphLabelSprite.ts` | three.js 텍스트 스프라이트 생성/해제 |
| `src/store/useGraphLayoutStore.ts` | projectId별 노드 좌표 캐시 (모듈 메모리) |
| `src/store/useGraphLayoutStore.test.ts` | 스토어 단위 테스트 |

`src/lib/`에 두는 이유: 이 저장소에서 순수 로직 + 동일 위치 테스트는 이미 `documentMarkdown.ts`/`documentMarkdown.test.ts`, `lineDiff.ts`/`lineDiff.test.ts` 형태로 자리잡은 관례다. 새 관례를 만들지 않는다.

**수정**

| 파일 | 변경 |
| --- | --- |
| `src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx` | 색 상수, `nodeRadius`, `nodeThreeObject`(그룹 + 라벨 + 해제), 폴더 선택 상태, 파티클 accessor, 레이아웃 캐시 연동 |

---

### Task 1: 엣지 흰색화와 노드 색 3색 축소 `[드롭됨 — 폴더 반지름 확대만 유지]`

> 사용자가 실제 화면에서 본 뒤 되돌리기로 했다. 엣지는 타입별 색으로, 노드는 7색 팔레트로
> 복귀했다. 아래 Step들과 근거는 기록으로 남기고, 실제로는 원복됐다. `nodeRadius`(Step 2의
> 후반부)만은 예외적으로 유지했다.

색과 크기만 바꾸는 독립적인 변경이다. 렌더 결과라 단위 테스트 대상이 아니고, 타입 검사와 린트로 검증한다.

**Files:**
- Modify: `src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx`

**Interfaces:**
- Consumes: 없음 (첫 작업)
- Produces: `NODE_COLORS: Record<GraphNodeType, string>`, `nodeColor(node: GraphNode): string`, `nodeRadius(node: GraphNode): number` — Task 4가 `nodeRadius`를 라벨 위치 계산에 쓴다.

- [ ] **Step 1: 링크 색 상수를 흰색 계열로 교체**

`GraphView.tsx`의 `LINK_COLORS`와 `LINK_COLOR_DIMMED`를 통째로 아래로 바꾼다.

```ts
// 선은 색으로 종류를 나누지 않는다 — 굵기(weight)와 파티클이 그 일을 한다.
// 검은 배경에서 확실히 보이도록 흰색 계열로 통일하고 알파로만 강약을 준다.
const LINK_COLORS: Record<GraphEdgeType, string> = {
  HIERARCHY: 'rgba(255, 255, 255, 0.55)',
  REFERENCE: 'rgba(255, 255, 255, 0.75)',
  MEETING_REF: 'rgba(255, 255, 255, 0.75)',
  KEYWORD: 'rgba(255, 255, 255, 0.2)',
};
const LINK_COLOR_DIMMED = 'rgba(255, 255, 255, 0.05)';
```

- [ ] **Step 2: 노드 색을 계층 3색으로 줄이고 폴더 반지름을 키운다**

기존 `NODE_COLORS`, `nodeColor`, `nodeRadius` 세 선언을 아래로 교체한다.

```ts
// 색은 계층만 지시한다. 문서 카테고리는 호버 툴팁이 담당한다 —
// 7색은 3D 공간을 돌리는 동안 기억하고 대조할 수 없어서 지시력을 잃는다.
const NODE_COLORS: Record<GraphNodeType, string> = {
  FOLDER: '#eab308',
  DOCUMENT: '#38bdf8',
  MINUTES: '#a78bfa',
};

const nodeColor = (node: GraphNode) => NODE_COLORS[node.type];

// 폴더는 허브이므로 색뿐 아니라 크기로도 구분되게 한다 (색약 사용자 배려도 겸한다)
const nodeRadius = (node: GraphNode) =>
  node.type === 'FOLDER' ? 5 + Math.sqrt(node.degree) * 1.6 : 3 + Math.sqrt(node.degree) * 1.3;
```

- [ ] **Step 3: 쓰이지 않게 된 import를 정리한다**

`DocumentCategory` 타입은 `NODE_COLORS`에서만 쓰였으므로 import에서 뺀다. `DOCUMENT_CATEGORY_LABELS`는 툴팁(`getNodeLabel`)에서 계속 쓰이므로 **남긴다.**

12행의 import를 아래로 바꾼다.

```ts
import { DOCUMENT_CATEGORY_LABELS } from '@/hooks/useDocuments';
```

- [ ] **Step 4: 타입 검사와 린트를 돌려 통과를 확인한다**

Run: `pnpm exec tsc --noEmit && pnpm lint`
Expected: 에러 없이 종료. `DocumentCategory` 미사용 경고가 남아 있으면 Step 3이 덜 된 것이다.

- [ ] **Step 5: 커밋**

```bash
git add 'src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx'
git commit -m "feat: 그래프 엣지를 흰색으로 통일하고 노드 색을 계층 3색으로 줄인다

검은 배경에서 엣지가 묻히던 문제를 흰색 단색 체계로 해결한다. 종류
구분은 굵기와 파티클이 이미 하고 있어서 선의 색은 정보를 더하지 않았다.

노드는 폴더/문서/회의록 3색으로 줄인다. 폴더 노랑(#eab308)과 기획
앰버(#f59e0b)는 육안 구분이 안 됐고, 7색 범례는 3D 공간을 회전시키며
탐색하는 동안 기억할 수 없어 색의 지시력이 떨어졌다. 문서 카테고리는
기존 호버 툴팁이 계속 보여준다."
```

---

### Task 2: 순수 그래프 로직 모듈 `[부분 드롭됨 — normalizeLinkDirection/linkParticleCount 제거]`

> `seedNodePositions`/`snapshotPositions`(와 그 테스트)는 유지했다. `normalizeLinkDirection`과
> `linkParticleCount`(와 그 테스트, 아래 코드의 `SELECTED_FOLDER_PARTICLES` 포함)는 이 값들이
> 서비스하던 Task 5가 되돌려지면서 함께 제거했다. 아래 Step들은 당시 구현 그대로 남긴다.

`GraphView`에서 검증 가능한 판단들을 순수 함수로 뽑는다. 뒤의 Task 5·6이 이 함수들을 쓴다.

**Files:**
- Create: `src/lib/graphModel.ts`
- Test: `src/lib/graphModel.test.ts`

**Interfaces:**
- Consumes: `GraphNode`, `GraphLink` (from `@/hooks/useProjectGraph`)
- Produces:
  - `interface NodePosition { x: number; y: number; z: number }`
  - `type LayoutSnapshot = Record<string, NodePosition>`
  - `normalizeLinkDirection(links: GraphLink[]): GraphLink[]`
  - `seedNodePositions<T extends GraphNode>(nodes: T[], layout: LayoutSnapshot | undefined): (T & NodePosition)[] | null`
  - `snapshotPositions(nodes: Array<GraphNode & Partial<NodePosition>>): LayoutSnapshot`
  - `linkParticleCount(sourceId: string, selectedFolderId: string | null): number`

- [ ] **Step 1: 실패하는 테스트를 쓴다**

`src/lib/graphModel.test.ts` 를 새로 만든다.

```ts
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

  // #408 은 REFERENCE/MEETING_REF 에 항상 2개를 흘렸다 — 그 동작을 걷어냈다
  it('문서·회의록에서 나가는 엣지는 폴더 선택 중에도 흘리지 않는다', () => {
    expect(linkParticleCount('DOCUMENT:d1', 'FOLDER:f1')).toBe(0);
    expect(linkParticleCount('MINUTES:m1', 'FOLDER:f1')).toBe(0);
  });
});
```

- [ ] **Step 2: 테스트를 돌려 실패를 확인한다**

Run: `pnpm exec vitest run src/lib/graphModel.test.ts`
Expected: FAIL — `Failed to resolve import "./graphModel"` (모듈이 아직 없다)

- [ ] **Step 3: 최소 구현을 쓴다**

`src/lib/graphModel.ts` 를 새로 만든다.

```ts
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
```

- [ ] **Step 4: 테스트를 돌려 통과를 확인한다**

Run: `pnpm exec vitest run src/lib/graphModel.test.ts`
Expected: PASS — 13개 테스트 전부 통과 (`normalizeLinkDirection` 4, `seedNodePositions` 4, `snapshotPositions` 1, `linkParticleCount` 4)

- [ ] **Step 5: 커밋**

```bash
git add src/lib/graphModel.ts src/lib/graphModel.test.ts
git commit -m "feat: 그래프 순수 로직을 graphModel 로 분리한다

엣지 방향 정규화, 레이아웃 시드/스냅샷, 파티클 개수 판정을 컴포넌트
밖 순수 함수로 뽑아 테스트 가능하게 만든다. GraphView 는 WebGL 렌더러라
jsdom 에서 검증할 수 없어서, 검증할 가치가 있는 판단만 밖으로 꺼냈다."
```

---

### Task 3: 레이아웃 캐시 스토어

**Files:**
- Create: `src/store/useGraphLayoutStore.ts`
- Test: `src/store/useGraphLayoutStore.test.ts`

**Interfaces:**
- Consumes: `LayoutSnapshot` (from `@/lib/graphModel`, Task 2)
- Produces:
  - `useGraphLayoutStore` — zustand 스토어
  - state: `layouts: Record<string, LayoutSnapshot>`
  - actions: `save(projectId: string, layout: LayoutSnapshot): void`, `clear(projectId: string): void`

- [ ] **Step 1: 실패하는 테스트를 쓴다**

`src/store/useGraphLayoutStore.test.ts` 를 새로 만든다.

```ts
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
```

- [ ] **Step 2: 테스트를 돌려 실패를 확인한다**

Run: `pnpm exec vitest run src/store/useGraphLayoutStore.test.ts`
Expected: FAIL — `Failed to resolve import "./useGraphLayoutStore"`

- [ ] **Step 3: 최소 구현을 쓴다**

`src/store/useGraphLayoutStore.ts` 를 새로 만든다.

```ts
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
```

- [ ] **Step 4: 테스트를 돌려 통과를 확인한다**

Run: `pnpm exec vitest run src/store/useGraphLayoutStore.test.ts`
Expected: PASS — 3개 테스트 통과

- [ ] **Step 5: 커밋**

```bash
git add src/store/useGraphLayoutStore.ts src/store/useGraphLayoutStore.test.ts
git commit -m "feat: 그래프 레이아웃 좌표 캐시 스토어를 추가한다

안정화된 노드 좌표를 projectId 별로 담아, 재진입 시 시뮬레이션을
건너뛰고 완성된 배치로 바로 뜨게 하기 위한 그릇이다. 연결은 다음 작업에서
한다. persist 없이 모듈 메모리에만 둔다."
```

---

### Task 4: 폴더 라벨 스프라이트와 리소스 해제

폴더 노드 아래 이름을 상시 표시한다. 노드마다 캔버스 텍스처가 붙으므로, 기존 `nodeThreeObject`가 아무것도 `dispose()` 하지 않던 누수를 여기서 함께 고친다.

**Files:**
- Create: `src/lib/graphLabelSprite.ts`
- Modify: `src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx`

**Interfaces:**
- Consumes: `nodeRadius`, `nodeColor` (Task 1)
- Produces:
  - `createLabelSprite(text: string): THREE.Sprite`
  - `disposeLabelSprite(sprite: THREE.Sprite): void`
  - `GraphView` 내부: `visualsRef: RefObject<Map<string, NodeVisual>>` — Task 5·6은 쓰지 않는다

- [ ] **Step 1: 스프라이트 모듈을 만든다**

`src/lib/graphLabelSprite.ts` 를 새로 만든다. 단위 테스트는 붙이지 않는다 — jsdom 의 캔버스는 텍스트를 실제로 그리지 않아서 검증할 대상이 없다.

```ts
import * as THREE from 'three';

/** 캔버스에 그릴 글자 크기(px). 화면에서 보이는 크기는 sprite.scale 이 정한다. */
const FONT_SIZE = 48;
const PADDING = 12;
/** 라벨의 월드 좌표 높이 — 노드 반지름과 같은 단위다 */
const LABEL_WORLD_HEIGHT = 9;
const LABEL_COLOR = '#e2e8f0';
const FONT = `${FONT_SIZE}px Pretendard, sans-serif`;

/**
 * 텍스트를 캔버스에 그려 스프라이트로 만든다. 스프라이트는 항상 카메라를 향하므로
 * 3D 공간을 어느 각도로 돌려도 글자가 정면으로 읽힌다.
 */
export function createLabelSprite(text: string): THREE.Sprite {
  const canvas = document.createElement('canvas');
  const context = canvas.getContext('2d')!;

  // 캔버스 크기를 정하려면 먼저 폭을 재야 한다
  context.font = FONT;
  const width = Math.ceil(context.measureText(text).width) + PADDING * 2;
  const height = FONT_SIZE + PADDING * 2;
  canvas.width = width;
  canvas.height = height;

  // 캔버스 크기를 바꾸면 2D 컨텍스트 상태가 초기화된다 — 폰트를 다시 지정해야 한다
  context.font = FONT;
  context.textAlign = 'center';
  context.textBaseline = 'middle';
  context.fillStyle = LABEL_COLOR;
  context.fillText(text, width / 2, height / 2);

  const texture = new THREE.CanvasTexture(canvas);
  // 캔버스 크기가 2의 거듭제곱이 아니라 밉맵을 만들 수 없다
  texture.minFilter = THREE.LinearFilter;

  const material = new THREE.SpriteMaterial({
    map: texture,
    transparent: true,
    // 라벨이 노드 구를 가리거나 구에 가려 깜빡이지 않게 깊이 쓰기를 끈다
    depthWrite: false,
  });

  const sprite = new THREE.Sprite(material);
  sprite.scale.set((width / height) * LABEL_WORLD_HEIGHT, LABEL_WORLD_HEIGHT, 1);
  return sprite;
}

/** 스프라이트의 텍스처와 머티리얼을 해제한다. 지오메트리는 three 가 내부에서 공유하므로 건드리지 않는다. */
export function disposeLabelSprite(sprite: THREE.Sprite): void {
  sprite.material.map?.dispose();
  sprite.material.dispose();
}
```

- [ ] **Step 2: `GraphView`의 머티리얼 추적 구조를 넓힌다**

기존 `materialsRef` 선언(88-89행 근처)을 아래로 교체한다. 호버 시 라벨도 함께 흐려져야 하고, 해제할 자원도 함께 들고 있어야 한다.

```ts
/**
 * 노드별 렌더 자원. 호버 시 전체 리렌더 없이 opacity 만 바꾸려고 머티리얼을 직접 들고 있고,
 * 노드가 재생성되거나 언마운트될 때 GPU 자원을 해제하려고 dispose 도 함께 담는다.
 */
interface NodeVisual {
  sphereMaterial: THREE.MeshLambertMaterial;
  labelMaterial: THREE.SpriteMaterial | null;
  dispose: () => void;
}
```

이 `interface`는 `GraphView` 컴포넌트 바깥, `endpointId` 선언 아래에 둔다. 그리고 컴포넌트 안의 ref를 바꾼다.

```ts
const visualsRef = useRef(new Map<string, NodeVisual>());
```

- [ ] **Step 3: `getNodeThreeObject`가 폴더에 라벨을 붙이고 자원을 추적하게 한다**

기존 `getNodeThreeObject`(225-236행 근처)를 아래로 교체한다.

```ts
const getNodeThreeObject = useCallback((node: NodeObject) => {
  const simNode = node as SimNode;
  // 같은 노드로 다시 불릴 수 있다 — 이전 자원을 먼저 해제해야 텍스처가 새지 않는다
  visualsRef.current.get(simNode.id)?.dispose();

  const radius = nodeRadius(simNode);
  const geometry = new THREE.SphereGeometry(radius, 16, 16);
  // 라이브러리가 기본 조명(ambient + camera-attached directional)을 깔아줘서 Lambert 로 입체감이 보인다
  const material = new THREE.MeshLambertMaterial({
    color: nodeColor(simNode),
    transparent: true,
    opacity: 1,
  });
  const mesh = new THREE.Mesh(geometry, material);

  // 라벨은 폴더에만 단다. 문서·회의록까지 달면 노드가 많을 때 글자가 겹쳐 오히려 못 읽는다.
  if (simNode.type !== 'FOLDER') {
    visualsRef.current.set(simNode.id, {
      sphereMaterial: material,
      labelMaterial: null,
      dispose: () => {
        geometry.dispose();
        material.dispose();
      },
    });
    return mesh;
  }

  const sprite = createLabelSprite(simNode.label);
  sprite.position.set(0, -(radius + 6), 0);

  const group = new THREE.Group();
  group.add(mesh);
  group.add(sprite);

  visualsRef.current.set(simNode.id, {
    sphereMaterial: material,
    labelMaterial: sprite.material,
    dispose: () => {
      geometry.dispose();
      material.dispose();
      disposeLabelSprite(sprite);
    },
  });
  return group;
}, []);
```

import를 파일 상단에 추가한다.

```ts
import { createLabelSprite, disposeLabelSprite } from '@/lib/graphLabelSprite';
```

- [ ] **Step 4: 호버 하이라이트가 라벨까지 흐리게 하도록 고친다**

기존 호버 `useEffect`(136-142행 근처)를 아래로 교체한다.

```ts
// 호버된 노드가 바뀔 때마다 opacity 를 다시 계산한다 (리렌더 없이 머티리얼만 갱신)
useEffect(() => {
  const neighborIds = hoverNode ? neighbors.get(hoverNode.id) : null;
  visualsRef.current.forEach((visual, id) => {
    const highlighted = !hoverNode || id === hoverNode.id || neighborIds?.has(id);
    const opacity = highlighted ? 1 : 0.15;
    visual.sphereMaterial.opacity = opacity;
    if (visual.labelMaterial) visual.labelMaterial.opacity = opacity;
  });
}, [hoverNode, neighbors]);
```

- [ ] **Step 5: 언마운트 시 자원을 해제한다**

`visibilitychange` `useEffect` 아래에 새 effect를 추가한다.

```ts
// 언마운트 시 노드 지오메트리·머티리얼·텍스처를 해제한다. 안 하면 그래프 페이지를
// 드나들 때마다 GPU 자원이 샌다 — 노드마다 캔버스 텍스처가 붙으면서 무시할 수 없게 됐다.
useEffect(() => {
  const visuals = visualsRef.current;
  return () => {
    visuals.forEach((visual) => visual.dispose());
    visuals.clear();
  };
}, []);
```

- [ ] **Step 6: 타입 검사·린트·테스트를 돌려 통과를 확인한다**

Run: `pnpm exec tsc --noEmit && pnpm lint && pnpm test`
Expected: 전부 통과. `materialsRef` 를 참조하는 곳이 남아 있으면 tsc가 잡는다.

- [ ] **Step 7: 커밋**

```bash
git add src/lib/graphLabelSprite.ts 'src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx'
git commit -m "feat: 폴더 노드에 이름 라벨을 상시 표시한다

이름이 호버 툴팁으로만 나와서 한 번에 하나씩만 확인할 수 있었다. 폴더
노드는 구 대신 그룹(구 + 텍스트 스프라이트)을 반환해 이름이 항상 보이게
한다. 스프라이트는 늘 카메라를 향하므로 어느 각도에서도 읽힌다.

함께 기존 누수를 고친다. nodeThreeObject 는 노드마다 지오메트리와
머티리얼을 새로 만들면서 아무것도 dispose 하지 않았다. 가벼운 구뿐일
때는 드러나지 않았지만 노드마다 캔버스 텍스처가 붙으면 실질적인
누수가 된다."
```

---

### Task 5: 폴더 클릭 시 하위 문서로 파티클 전송 `[드롭됨]`

> 사용자가 실제 화면에서 본 뒤 되돌리기로 했다. 엣지 방향 정규화, `selectedFolderId` 상태,
> `handleBackgroundClick`, `onBackgroundClick` prop, `linkParticleCount` 연동을 모두 제거하고
> `getLinkParticles`는 #408의 상시 파티클 accessor로 복귀했다. 아래 Step들과 근거는 기록으로
> 남긴다.

**Files:**
- Modify: `src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx`

**Interfaces:**
- Consumes: `normalizeLinkDirection`, `linkParticleCount` (Task 2)
- Produces: `selectedFolderId: string | null` 상태 — Task 6은 쓰지 않는다

- [ ] **Step 1: 엣지 방향 정규화를 `graphData`에 연결한다**

기존 `graphData` memo(92-98행 근처)의 `links` 계산을 바꾼다. 시뮬레이션이 객체를 직접 변형하므로 복사해서 넘기던 기존 의도는 그대로다 — `normalizeLinkDirection`이 이미 새 객체를 만든다.

```ts
// 시뮬레이션이 객체를 직접 변형하므로 react-query 캐시를 복사해서 넘긴다
const graphData = useMemo(
  () => ({
    nodes: (data?.nodes ?? []).map((node) => ({ ...node })),
    links: normalizeLinkDirection(data?.links ?? []),
  }),
  [data],
);
```

import를 추가한다.

```ts
import { linkParticleCount, normalizeLinkDirection } from '@/lib/graphModel';
```

`neighbors` memo는 손대지 않는다 — 원본 `data.links`로 양방향 맵을 만들고 있어서 방향 정규화와 무관하다.

- [ ] **Step 2: 선택 상태를 추가한다**

`hoverNode` 상태 선언 아래에 추가한다.

```ts
// 폴더를 클릭하면 그 폴더에서 하위 문서로 파티클을 흘려 소속 관계를 보여준다
const [selectedFolderId, setSelectedFolderId] = useState<string | null>(null);
```

- [ ] **Step 3: 폴더 클릭이 선택도 하게 하고, 배경 클릭으로 해제한다**

`handleNodeClick`의 폴더 분기(198-209행 근처)에 선택 설정을 추가한다. 카메라 이동은 그대로 둔다.

```ts
    // 폴더는 상세 페이지가 없으니, 카메라가 그 지점 근처로 날아가고 하위 문서로 파티클이 흐른다
    setSelectedFolderId(simNode.id);
    const fg = fgRef.current;
    const x = simNode.x ?? 0;
    const y = simNode.y ?? 0;
    const z = simNode.z ?? 0;
    const distanceFromOrigin = Math.hypot(x, y, z) || 1;
    const zoomRatio = 1 + 120 / distanceFromOrigin;
    fg?.cameraPosition({ x: x * zoomRatio, y: y * zoomRatio, z: z * zoomRatio }, { x, y, z }, 800);
```

문서·회의록 분기는 라우팅이라 선택 상태와 무관하다 — 건드리지 않는다.

`handleNodeHover` 아래에 배경 클릭 핸들러를 추가한다.

```ts
const handleBackgroundClick = useCallback(() => setSelectedFolderId(null), []);
```

- [ ] **Step 4: 파티클 accessor를 선택 상태에 연결한다**

기존 `getLinkParticles`(257-260행 근처)를 아래로 교체한다.

```ts
// selectedFolderId 를 의존성에 둔다 — getLinkColor 가 hoverNode 에 대해 하는 것과 같은 패턴이고,
// 링크 파티클만 다시 만들어질 뿐 노드 메시는 건드리지 않는다
const getLinkParticles = useCallback(
  (link: LinkObject) => {
    const simLink = link as SimLink;
    return linkParticleCount(
      endpointId(simLink.source as string | number | SimNode),
      selectedFolderId,
    );
  },
  [selectedFolderId],
);
```

이로써 #408의 상시 파티클(`REFERENCE`/`MEETING_REF` 에 항상 2개)이 사라진다. **의도한 제거다** —
선들이 평소에 이미 움직이고 있으면 폴더를 클릭해도 눈에 띄는 변화가 없다. `simLink` 는 여전히
`SimLink` 로 좁히는 데 쓰이므로 남긴다.

- [ ] **Step 5: `ForceGraph3D`에 배경 클릭 핸들러를 넘긴다**

`onNodeClick={handleNodeClick}` 아래 줄에 추가한다.

```tsx
        onBackgroundClick={handleBackgroundClick}
```

- [ ] **Step 6: 타입 검사·린트·테스트를 돌려 통과를 확인한다**

Run: `pnpm exec tsc --noEmit && pnpm lint && pnpm test`
Expected: 전부 통과

- [ ] **Step 7: 커밋**

```bash
git add 'src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx'
git commit -m "feat: 폴더를 클릭했을 때만 그 폴더에서 파티클을 흘린다

폴더를 클릭해도 카메라만 다가갈 뿐, 어떤 문서가 그 폴더에 속하는지는
선을 눈으로 따라가야 알 수 있었다. 이제 선택된 폴더에서 자식 쪽으로
파티클이 흘러 소속 관계가 즉시 보인다. 배경을 클릭하면 해제된다.

REFERENCE/MEETING_REF 에 항상 흐르던 파티클은 걷어낸다. 선들이 평소에
이미 움직이고 있으면 폴더를 클릭해도 눈에 띄는 변화가 없어서, 이번
기능이 의미를 잃는다. 평소에 정지해 있어야 클릭 순간이 읽힌다.

타입을 보지 않고 source 만 보면 되는 이유는 폴더 노드에 붙을 수 있는
엣지가 HIERARCHY 뿐이기 때문이다 — 참조는 문서끼리, 회의 참조는
회의록과 문서끼리, 키워드는 문서·회의록끼리만 잇는다.

백엔드가 HIERARCHY 를 문서 → 폴더 방향으로 주는데 파티클은 source →
target 으로만 흐르므로, 프론트에서 이 타입만 방향을 뒤집는다. 시뮬레이션은
방향에 대칭이라 물리적 부작용이 없다."
```

---

### Task 6: 레이아웃 세션 캐시 연결 `[유지]`

> Step 2의 `graphData` 스니펫은 Task 5에서 넣은 `normalizeLinkDirection(data?.links ?? [])`를
> 그대로 이어받은 모습이다. Task 5가 되돌려지면서 `links`는 `(data?.links ?? []).map((link) =>
> ({ ...link }))`로 복귀했다 — 레이아웃 캐시 관련 부분(`seededNodes`/`isSeeded`/`cachedLayout`)
> 은 이 변경과 무관하게 그대로 유지된다.

**Files:**
- Modify: `src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx`

**Interfaces:**
- Consumes: `seedNodePositions`, `snapshotPositions`, `LayoutSnapshot` (Task 2), `useGraphLayoutStore` (Task 3)
- Produces: 없음 (마지막 기능 작업)

- [ ] **Step 1: 마운트 시점의 캐시를 한 번만 읽는다**

`selectedFolderId` 상태 아래에 추가한다.

```ts
/**
 * 마운트 시점의 캐시만 쓴다. 스토어를 구독하면 안정화 직후 save 로 리렌더가 일어나고,
 * graphData 가 다시 만들어지면서 시뮬레이션이 재시작되는 고리가 생긴다.
 */
const [cachedLayout] = useState<LayoutSnapshot | null>(
  () => useGraphLayoutStore.getState().layouts[projectId] ?? null,
);
```

import를 추가한다.

```ts
import { useGraphLayoutStore } from '@/store/useGraphLayoutStore';
```

그리고 Task 5에서 넣은 `graphModel` import에 두 함수를 더한다.

```ts
import {
  linkParticleCount,
  normalizeLinkDirection,
  seedNodePositions,
  snapshotPositions,
  type LayoutSnapshot,
} from '@/lib/graphModel';
```

- [ ] **Step 2: `graphData`가 캐시된 좌표로 시드하게 한다**

Task 5에서 고친 `graphData` memo를 다시 아래로 교체한다.

```ts
/**
 * 캐시된 좌표로 시드한 노드. 캐시에 모든 노드가 있지 않으면 null 이고, 그때는 시뮬레이션을 돌린다.
 * seedNodePositions 가 이미 새 객체를 만들어 주므로 여기서 또 복사하지 않는다.
 */
const seededNodes = useMemo(
  () => seedNodePositions(data?.nodes ?? [], cachedLayout ?? undefined),
  [data, cachedLayout],
);
const isSeeded = seededNodes !== null;

// 시뮬레이션이 객체를 직접 변형하므로 react-query 캐시를 복사해서 넘긴다
const graphData = useMemo(
  () => ({
    nodes: seededNodes ?? (data?.nodes ?? []).map((node) => ({ ...node })),
    links: normalizeLinkDirection(data?.links ?? []),
  }),
  [data, seededNodes],
);
```

`seedNodePositions` 를 한 번만 부르고 그 결과에서 `isSeeded` 를 끌어낸다. 두 번 부르면 두 호출의 조건이 어긋날 여지가 생긴다.

- [ ] **Step 3: 시드된 경우 시뮬레이션을 건너뛰고 카메라를 즉시 배치한다**

별배경 `useEffect` 아래에 새 effect를 추가한다.

```ts
// 캐시로 시작한 경우엔 onEngineStop 을 기다리지 않고 바로 카메라를 잡는다
useEffect(() => {
  if (!isSeeded || hasPositionedRef.current) return;
  hasPositionedRef.current = true;
  fgRef.current?.cameraPosition({ x: 0, y: 0, z: 600 }, { x: 0, y: 0, z: 0 }, 0);
}, [isSeeded]);
```

`ForceGraph3D`의 `cooldownTicks` prop을 바꾼다.

```tsx
        cooldownTicks={isSeeded ? 0 : 200}
```

- [ ] **Step 4: 안정화된 좌표를 저장한다**

기존 `onEngineStop` 핸들러를 아래로 교체한다.

```tsx
        onEngineStop={() => {
          // 첫 안정화 때만 카메라 초기 위치를 잡는다 — 드래그 후 재안정화 때 시점이 튀지 않게
          if (!hasPositionedRef.current) {
            hasPositionedRef.current = true;
            fgRef.current?.cameraPosition({ x: 0, y: 0, z: 600 }, { x: 0, y: 0, z: 0 }, 0);
          }
          // 다음 진입 때 200틱을 다시 돌리지 않도록 안정화된 좌표를 남긴다.
          // getState() 로 쓴다 — 구독하면 리렌더 고리가 생긴다.
          useGraphLayoutStore.getState().save(projectId, snapshotPositions(graphData.nodes));
        }}
```

- [ ] **Step 5: 타입 검사·린트·테스트를 돌려 통과를 확인한다**

Run: `pnpm exec tsc --noEmit && pnpm lint && pnpm test`
Expected: 전부 통과

`snapshotPositions(graphData.nodes)` 에서 타입 에러가 나면, `graphData.nodes` 가 `GraphNode[]` 로 좁혀져 `x`/`y`/`z` 를 모르는 것이다. 시뮬레이션이 심어둔 좌표를 읽는 자리이므로 캐스팅한다.

```ts
snapshotPositions(graphData.nodes as SimNode[])
```

- [ ] **Step 6: 커밋**

```bash
git add 'src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx'
git commit -m "feat: 안정화된 그래프 레이아웃을 세션 동안 재사용한다

그래프 페이지에 들어갈 때마다 200틱 시뮬레이션을 처음부터 돌려서, 노드가
한참 날아다닌 뒤에야 자리를 잡았다. 첫 안정화 때 좌표를 저장해두고 다음
진입 때 그 좌표로 시드하면 시뮬레이션 없이 완성된 배치로 바로 뜬다.

모든 노드의 좌표가 캐시에 있을 때만 쓴다. 부분 복원을 허용하면 새 노드만
원점에서 출발해 기존 배치를 밀어내며 레이아웃이 뒤틀린다. 문서가 추가되면
한 번 더 계산하는 편이 예측 가능하다.

스토어는 구독하지 않고 getState() 로 읽고 쓴다 — 구독하면 저장 직후
리렌더가 graphData 를 다시 만들어 시뮬레이션이 재시작되는 고리가 생긴다."
```

---

### Task 7: 전체 검증

기계적 검사와 사람 눈 검사를 나눠 한다. 앞 작업들이 각자 통과했더라도 합쳐진 상태를 한 번 더 본다.

**Files:**
- Modify: 없음 (문제가 발견되면 해당 작업으로 되돌아간다)

**Interfaces:**
- Consumes: Task 1-6의 전체 결과
- Produces: 없음

- [ ] **Step 1: 기계적 검사를 전부 돌린다**

Run: `pnpm exec tsc --noEmit && pnpm lint && pnpm test`
Expected: 세 명령 모두 에러 없이 종료. `graphModel` 13개 + `useGraphLayoutStore` 3개 + 기존 테스트가 전부 통과.

- [ ] **Step 2: 개발 서버를 띄운다**

Run: `pnpm dev`
Expected: 서버가 뜨고 콘솔에 에러가 없다. 브라우저에서 프로젝트 하나를 골라 문서 탐색기의 "그래프" 버튼으로 들어간다.

- [ ] **Step 3: 눈으로 확인한다**

아래 항목을 하나씩 본다. 이 목록은 설계 문서의 검증 절과 같다.

- [x] ~~검은 배경 위에서 엣지가 뚜렷이 보이는가~~ **[드롭됨]**
- [ ] 폴더 라벨이 읽히는가, 겹쳐서 지저분하지 않은가
- [x] ~~폴더 / 문서 / 회의록 3색이 서로 뚜렷이 구분되는가~~ **[드롭됨 — 7색 팔레트로 복귀]**
- [ ] 폴더 노드가 문서보다 확실히 큰가
- [x] ~~아무것도 선택하지 않았을 때 파티클이 **전혀** 흐르지 않는가 (#408의 상시 파티클 제거 확인)~~
      **[드롭됨 — #408 상시 파티클이 그대로 흐른다]**
- [x] ~~폴더를 클릭하면 **폴더에서 자식 쪽으로** 파티클이 흐르는가 (역방향이면 Task 5 Step 1로)~~
      **[드롭됨]**
- [x] ~~하위 폴더가 있는 폴더를 클릭하면 문서와 하위 폴더 양쪽으로 흐르는가~~ **[드롭됨]**
- [x] ~~배경을 클릭하면 파티클이 멈추는가~~ **[드롭됨 — `onBackgroundClick` 제거]**
- [x] ~~폴더를 선택한 뒤 빈 공간을 드래그해 카메라를 돌려도 선택이 유지되는가~~
      **코드로 확인 완료 — 육안 검증 불필요.** `react-force-graph-3d` 의 `pointerup` 핸들러는
      `state.isPointerDragging` 이면 `clickAfterDrag` 가 켜져 있을 때만 클릭을 발화시키는데,
      `3d-force-graph` 가 `.clickAfterDrag(false)` 를 기본으로 건다. 즉 드래그 종료로는
      `onBackgroundClick` 이 발화하지 않는다. 드래그 거리 임계값 보정은 필요 없다.
- [ ] 노드에 호버하면 이웃만 남고 나머지가 라벨까지 함께 흐려지는가
- [ ] 문서·회의록 노드를 클릭하면 해당 페이지로 이동하는가
- [ ] 그래프를 나갔다 다시 들어오면 **즉시** 완성된 화면이 뜨는가
- [x] ~~카테고리 색을 없앤 뒤 그래프가 오히려 읽기 쉬워졌는가~~ **[드롭됨 — 실제로 되돌렸다]**

**엣지가 여전히 어두우면:** `linkWidth`가 0보다 커서 라이브러리가 선을 원통 메시로 그리고 `MeshLambertMaterial`을 입히기 때문이다. 조명 각도에 따라 흰색도 회색으로 깎인다. `LINK_COLORS`의 알파를 올리거나 `getLinkWidth`의 배수를 키워 보정한다. 설계 문서에 적힌 대로 이 값들은 확정이 아니라 시작점이다.

- [ ] **Step 4: 레이아웃 캐시 무효화를 확인한다**

그래프 페이지를 열어 배치가 잡히게 두고 → 문서를 하나 새로 만들고 → 그래프로 돌아온다.
Expected: 레이아웃이 깨지거나 노드가 원점에 뭉치지 않고, 시뮬레이션이 다시 돌아 정상적으로 재배치된다.

- [ ] **Step 5: 결과를 보고한다**

통과하지 못한 항목이 있으면 해당 Task로 돌아간다. 전부 통과하면 브랜치를 푸시하고 MR을 연다.

```bash
git push -u origin feat/graph-3d-improve-410
```

---

## 되짚어볼 위험

| 위험 | 신호 | 대응 |
| --- | --- | --- |
| ~~원통 메시 조명 때문에 흰 선이 회색으로 보인다~~ **[드롭됨 — Task 1 자체가 되돌려졌다]** | Task 7 Step 3 첫 항목 실패 | 알파·굵기 상향 (설계상 허용된 조정) |
| ~~파티클이 문서 → 폴더로 역류한다~~ **[드롭됨 — Task 5 자체가 되돌려졌다]** | Task 7 Step 3 파티클 항목 실패 | Task 5 Step 1의 방향 정규화 확인 |
| 레이아웃 저장이 리렌더 고리를 만든다 | 시뮬레이션이 멈추지 않고 계속 돈다 | 스토어를 구독하지 않고 `getState()`로만 접근하는지 확인 (Task 6 Step 1, 4) |
| 폴더가 많은 프로젝트에서 라벨이 겹친다 | Task 7 Step 3 라벨 항목 실패 | `LABEL_WORLD_HEIGHT` 축소, 또는 후속 이슈로 거리 기반 표시 검토 |
