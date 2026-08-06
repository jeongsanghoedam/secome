# 지식 그래프 3D 우주 뷰 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
>
> **⚠️ 이 저장소 전용 오버라이드:** 루트 `CLAUDE.md`의 "새 코드를 작성하는 방식"이 스킬 기본값을 이긴다 — 파일은 서브에이전트에 통째로 맡기지 않고 **이 세션에서 파일 단위로, 메서드/블록당 한 줄 주석을 달아 작성**하고, 사용자가 주석을 정리한 뒤에 커밋한다.

**Goal:** 지식 그래프 뷰(`GraphView.tsx`)를 2D 캔버스에서 실제 3D(WebGL)로 바꿔, 검은 배경 우주 위에서 드래그로 카메라를 회전시키는 인터랙션과 별배경을 추가한다.

**Architecture:** `react-force-graph-2d` → `react-force-graph-3d`로 라이브러리를 교체한다. 백엔드·데이터 훅·라우팅은 전혀 건드리지 않는 순수 프론트 렌더링 교체다. 노드는 커스텀 `nodeThreeObject`(구 메시)로 그려 머티리얼을 직접 들고 있다가 호버 시 opacity를 갱신하고, 링크는 2D와 동일한 rgba 콜백 방식으로 강조·흐림을 표현한다. 별배경은 마운트 시 한 번 three.js `Scene`에 `THREE.Points`를 심는다.

**Tech Stack:** Next.js 15 / React 19 / `react-force-graph-3d` / `three`

## Global Constraints

- 백엔드는 변경하지 않는다 — `GraphService`, API 응답 형태 그대로.
- `useProjectGraph` 훅, `GraphNode`/`GraphLink` 타입, 라우트(`/projects/{id}/graph`), 문서 탐색기 진입 버튼은 그대로 둔다.
- 노드 카테고리별 색상 팔레트는 기존 `NODE_COLORS` 값을 그대로 재사용한다 — 새로 검증하지 않는다.
- 노드 글로우/블룸, 미묘한 유동(idle drift), WebGL 미지원 폴백은 이번 범위에서 제외한다(설계 문서 "범위 밖" 참고).
- 이 컴포넌트는 캔버스/WebGL 렌더링이라 자동 렌더링 테스트가 없다(기존 2D 버전도 없었음) — 검증은 `pnpm lint` + `tsc --noEmit` + 수동 확인으로 한다.
- 참고 스펙: `frontend/docs/superpowers/specs/2026-08-05-graph-3d-space-design.md`

---

### Task 1: 라이브러리 교체

**Files:**
- Modify: `frontend/package.json`
- Modify: `frontend/pnpm-lock.yaml` (자동 갱신, 직접 편집 안 함)

**Interfaces:**
- Produces: `react-force-graph-3d` 기본 export(`ForceGraph3D` 컴포넌트), `three` 모듈. Task 2가 사용.

- [ ] **Step 1: 기존 2D 라이브러리 제거, 3D 라이브러리 + three 추가**

Run: `cd frontend && pnpm remove react-force-graph-2d && pnpm add react-force-graph-3d three`
Expected: `package.json` dependencies에서 `react-force-graph-2d`가 빠지고 `react-force-graph-3d`, `three`가 추가됨.

- [ ] **Step 2: 설치 확인**

Run: `cd frontend && pnpm lint`
Expected: 아직 `GraphView.tsx`가 `react-force-graph-2d`를 import하고 있어 **에러가 나는 게 정상**(Task 2에서 고침). "Cannot find module 'react-force-graph-2d'" 계열 에러만 있으면 됨 — 그 외 에러가 있으면 설치가 잘못된 것.

- [ ] **Step 3: 커밋**

```bash
git add frontend/package.json frontend/pnpm-lock.yaml
git commit -m "chore: react-force-graph-3d, three 의존성 추가"
```

---

### Task 2: GraphView를 3D로 전환 (핵심 렌더링 + 인터랙션)

**Files:**
- Modify: `frontend/src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx` (전체 교체)

**Interfaces:**
- Consumes: `useProjectGraph`, `GraphNode`, `GraphLink`, `GraphEdgeType`(`@/hooks/useProjectGraph`) — 기존 그대로.
- Produces: `export default function GraphView({ projectId }: { projectId: string })` — Task 3(별배경)이 같은 파일을 이어서 수정. `graph/page.tsx`가 그대로 이 default export를 동적 import하므로 시그니처는 바뀌면 안 된다.

- [ ] **Step 1: 파일 전체를 아래 내용으로 교체**

(주의: `react-force-graph-3d`의 `ForceGraphMethods` 제네릭·`d3Force` 반환 타입은 설치된 버전에 따라 다를 수 있다. 컴파일 에러가 나면 해당 지점만 `as any`로 좁혀서 해결하고 로직은 그대로 유지한다.)

```tsx
'use client';

import { useRouter } from 'next/navigation';
import { useEffect, useMemo, useRef, useState } from 'react';
import ForceGraph3D, {
  type ForceGraphMethods,
  type LinkObject,
  type NodeObject,
} from 'react-force-graph-3d';
import * as THREE from 'three';

import {
  useProjectGraph,
  type GraphEdgeType,
  type GraphLink,
  type GraphNode,
} from '@/hooks/useProjectGraph';

/** 시뮬레이션이 좌표(x, y, z)를 덧붙이므로 원본 타입을 넓힌다 */
type SimNode = NodeObject & GraphNode;
type SimLink = LinkObject & GraphLink;

// HIERARCHY 를 짧고 강하게 → 같은 폴더 문서가 폴더 노드(허브) 주위로 자석처럼 뭉친다
// (3D 공간 스케일이 2D와 달라 값 재조정이 필요할 수 있다 — 우선 2D와 동일하게 시작)
const LINK_DISTANCE: Record<GraphEdgeType, number> = {
  HIERARCHY: 30,
  REFERENCE: 80,
  MEETING_REF: 80,
  KEYWORD: 120,
};
const LINK_STRENGTH: Record<GraphEdgeType, number> = {
  HIERARCHY: 1,
  REFERENCE: 0.4,
  MEETING_REF: 0.4,
  KEYWORD: 0.08,
};

const LINK_COLORS: Record<GraphEdgeType, string> = {
  HIERARCHY: 'rgba(148, 163, 184, 0.35)',
  REFERENCE: 'rgba(56, 189, 248, 0.5)',
  MEETING_REF: 'rgba(167, 139, 250, 0.5)',
  KEYWORD: 'rgba(148, 163, 184, 0.15)',
};
const LINK_COLOR_DIMMED = 'rgba(100, 116, 139, 0.06)';

// 문서는 카테고리별, 폴더·회의록은 타입 고정색
const NODE_COLORS: Record<string, string> = {
  FOLDER: '#eab308',
  MINUTES: '#a78bfa',
  PLANNING: '#f59e0b',
  MEETING_NOTE: '#38bdf8',
  SPECIFICATION: '#34d399',
  RETROSPECTIVE: '#f472b6',
  OTHER: '#94a3b8',
};

const nodeColor = (node: GraphNode) =>
  node.type === 'DOCUMENT' ? NODE_COLORS[node.category ?? 'OTHER'] : NODE_COLORS[node.type];

const nodeRadius = (node: GraphNode) => 3 + Math.sqrt(node.degree) * 1.3;

/** 시뮬레이션이 link.source 를 문자열에서 노드 객체로 바꿔치기하므로 양쪽 다 받는다 */
const endpointId = (end: string | number | SimNode): string =>
  typeof end === 'object' ? String(end.id) : String(end);

export default function GraphView({ projectId }: { projectId: string }) {
  const router = useRouter();
  const { data, isLoading } = useProjectGraph(projectId);
  const fgRef = useRef<ForceGraphMethods<SimNode, SimLink>>(undefined);
  const containerRef = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState({ width: 0, height: 0 });
  const [hoverNode, setHoverNode] = useState<SimNode | null>(null);
  const hasPositionedRef = useRef(false);
  // 노드별 구 메시의 머티리얼 — 호버 시 전체 리렌더 없이 opacity 만 바꾸려고 직접 들고 있는다
  const materialsRef = useRef(new Map<string, THREE.MeshLambertMaterial>());

  // 시뮬레이션이 객체를 직접 변형하므로 react-query 캐시를 복사해서 넘긴다
  const graphData = useMemo(
    () => ({
      nodes: (data?.nodes ?? []).map((node) => ({ ...node })),
      links: (data?.links ?? []).map((link) => ({ ...link })),
    }),
    [data],
  );

  // hover 하이라이트용 인접 목록 — 변형 전의 원본(문자열 id)으로 만든다
  const neighbors = useMemo(() => {
    const map = new Map<string, Set<string>>();
    const add = (a: string, b: string) => {
      if (!map.has(a)) map.set(a, new Set());
      map.get(a)!.add(b);
    };
    for (const link of data?.links ?? []) {
      add(link.source, link.target);
      add(link.target, link.source);
    }
    return map;
  }, [data]);

  // 캔버스는 스스로 리사이즈하지 않아서 컨테이너 크기를 직접 먹인다
  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;
    const observer = new ResizeObserver(([entry]) =>
      setSize({ width: entry.contentRect.width, height: entry.contentRect.height }),
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  // 엣지 타입별 물리 계수 — 이게 폴더 클러스터링의 핵심 (2D와 동일한 d3Force API)
  useEffect(() => {
    const fg = fgRef.current;
    if (!fg || !data) return;
    fg.d3Force('link')
      ?.distance((link: SimLink) => LINK_DISTANCE[link.type])
      .strength((link: SimLink) => LINK_STRENGTH[link.type]);
    fg.d3Force('charge')?.strength(-120);
  }, [data]);

  // 호버된 노드가 바뀔 때마다 모든 노드 구의 opacity 를 다시 계산한다 (리렌더 없이 머티리얼만 갱신)
  useEffect(() => {
    const neighborIds = hoverNode ? neighbors.get(hoverNode.id) : null;
    materialsRef.current.forEach((material, id) => {
      const highlighted = !hoverNode || id === hoverNode.id || neighborIds?.has(id);
      material.opacity = highlighted ? 1 : 0.15;
    });
  }, [hoverNode, neighbors]);

  const handleNodeClick = (node: SimNode) => {
    if (node.type === 'DOCUMENT') {
      router.push(`/projects/${projectId}/documents/${node.refId}`);
      return;
    }
    if (node.type === 'MINUTES') {
      router.push(`/projects/${projectId}/meetings/${node.refId}`);
      return;
    }
    // 폴더는 상세 페이지가 없으니, 카메라가 그 지점 근처로 날아가는 것으로 답한다
    const fg = fgRef.current;
    const x = node.x ?? 0;
    const y = node.y ?? 0;
    const z = node.z ?? 0;
    const distanceFromOrigin = Math.hypot(x, y, z) || 1;
    const zoomRatio = 1 + 120 / distanceFromOrigin;
    fg?.cameraPosition(
      { x: x * zoomRatio, y: y * zoomRatio, z: z * zoomRatio },
      { x, y, z },
      800,
    );
  };

  if (isLoading) {
    return (
      <div className="text-text-muted flex h-full items-center justify-center text-sm">
        그래프를 만드는 중…
      </div>
    );
  }

  return (
    <div ref={containerRef} className="h-full w-full">
      <ForceGraph3D
        ref={fgRef}
        width={size.width}
        height={size.height}
        graphData={graphData}
        backgroundColor="#0b0e14"
        cooldownTicks={200}
        onEngineStop={() => {
          // 첫 안정화 때만 카메라 초기 위치를 잡는다 — 드래그 후 재안정화 때 시점이 튀지 않게
          if (!hasPositionedRef.current) {
            hasPositionedRef.current = true;
            fgRef.current?.cameraPosition({ x: 0, y: 0, z: 600 }, { x: 0, y: 0, z: 0 }, 0);
          }
        }}
        onNodeHover={(node) => setHoverNode((node as SimNode) ?? null)}
        onNodeClick={(node) => handleNodeClick(node as SimNode)}
        nodeLabel={(node) => (node as SimNode).label}
        nodeThreeObject={(node) => {
          const simNode = node as SimNode;
          const geometry = new THREE.SphereGeometry(nodeRadius(simNode), 16, 16);
          // 라이브러리가 기본 조명(ambient + camera-attached directional)을 깔아줘서 Lambert 로 입체감이 보인다
          const material = new THREE.MeshLambertMaterial({
            color: nodeColor(simNode),
            transparent: true,
            opacity: 1,
          });
          materialsRef.current.set(simNode.id, material);
          return new THREE.Mesh(geometry, material);
        }}
        linkColor={(link) => {
          const simLink = link as SimLink;
          if (!hoverNode) return LINK_COLORS[simLink.type];
          const source = endpointId(simLink.source as string | number | SimNode);
          const target = endpointId(simLink.target as string | number | SimNode);
          return source === hoverNode.id || target === hoverNode.id
            ? LINK_COLORS[simLink.type]
            : LINK_COLOR_DIMMED;
        }}
        linkWidth={(link) => Math.max(0.5, (link as SimLink).weight * 0.6)}
        linkDirectionalParticles={(link) => {
          const type = (link as SimLink).type;
          return type === 'REFERENCE' || type === 'MEETING_REF' ? 2 : 0;
        }}
        linkDirectionalParticleWidth={2}
        linkDirectionalParticleSpeed={0.006}
      />
    </div>
  );
}
```

- [ ] **Step 2: 타입 확인**

Run: `cd frontend && pnpm exec tsc --noEmit`
Expected: 에러 없음. 에러가 나면 위 "주의" 문구대로 해당 지점만 `as any`로 좁혀서 해결.

- [ ] **Step 3: lint 확인**

Run: `cd frontend && pnpm lint`
Expected: 에러 없음 (기존에 있던 무관한 warning 몇 개는 그대로 있어도 됨).

- [ ] **Step 4: 수동 확인**

Run: `cd frontend && pnpm dev` (+ 백엔드 로컬 기동), 로그인 후 `/projects/{id}/graph` 접속:
1. 검은 배경 위에 구 형태 노드들이 렌더되는지
2. 빈 공간을 드래그하면 카메라가 회전하는지 (보이지 않는 구 표면을 도는 느낌)
3. 노드를 드래그하면 그 노드만 옮겨지는지
4. 노드에 마우스를 올리면 이웃만 밝고 나머지는 흐려지는지, 이름 툴팁이 뜨는지
5. 문서/회의록 노드 클릭 시 해당 페이지로 이동하는지
6. 폴더 노드 클릭 시 카메라가 그 쪽으로 날아가는지
7. REFERENCE/MEETING_REF 링크에 파티클이 흐르는지

문제가 있으면 이 단계에서 고치고 넘어간다 (예: 노드가 안 보이면 조명·머티리얼 문제, 카메라가 안 움직이면 OrbitControls가 비활성인지 확인).

- [ ] **Step 5: 커밋**

```bash
git add "frontend/src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx"
git commit -m "feat: 지식 그래프를 3D 렌더링으로 전환"
```

---

### Task 3: 별배경 추가

**Files:**
- Modify: `frontend/src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx`

**Interfaces:**
- Consumes: Task 2의 `fgRef`, `THREE` import. 새 export 없음 — 같은 컴포넌트에 마운트 훅만 추가.

- [ ] **Step 1: `GraphView` 함수 내부, 기존 `useEffect`들 뒤(리사이즈/물리 계수/호버 effect 다음)에 아래 effect 추가**

```tsx
  // 별배경 — 마운트 시 한 번만 심는다. 데이터 리페치돼도 다시 만들지 않는다.
  const starsAddedRef = useRef(false);
  useEffect(() => {
    const fg = fgRef.current;
    if (!fg || starsAddedRef.current) return;
    starsAddedRef.current = true;

    const STAR_COUNT = 2000;
    const STAR_FIELD_RADIUS = 4000;
    const positions = new Float32Array(STAR_COUNT * 3);
    for (let i = 0; i < STAR_COUNT; i++) {
      // 반지름 방향으로 균일 분포시키려고 세제곱근을 쓴다 — 안 쓰면 중심 쪽이 성기고 바깥이 빽빽해진다
      const radius = STAR_FIELD_RADIUS * Math.cbrt(Math.random());
      const theta = Math.random() * Math.PI * 2;
      const phi = Math.acos(2 * Math.random() - 1);
      positions[i * 3] = radius * Math.sin(phi) * Math.cos(theta);
      positions[i * 3 + 1] = radius * Math.sin(phi) * Math.sin(theta);
      positions[i * 3 + 2] = radius * Math.cos(phi);
    }
    const geometry = new THREE.BufferGeometry();
    geometry.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    const material = new THREE.PointsMaterial({
      color: 0xbfd4ff,
      size: 2,
      sizeAttenuation: true,
    });
    fg.scene().add(new THREE.Points(geometry, material));
  }, []);
```

- [ ] **Step 2: 타입 확인**

Run: `cd frontend && pnpm exec tsc --noEmit`
Expected: 에러 없음.

- [ ] **Step 3: 수동 확인**

`pnpm dev`로 `/projects/{id}/graph` 재접속 → 카메라를 회전·줌아웃 해보면서 배경에 별이 퍼져 있는지, 그래프를 가리지 않는지, 카메라를 아무리 멀리 빼도 별이 "구 껍데기 경계"로 안 보이고 자연스럽게 흩어져 보이는지 확인.

- [ ] **Step 4: 커밋**

```bash
git add "frontend/src/app/(auth)/projects/[projectId]/graph/components/GraphView.tsx"
git commit -m "feat: 지식 그래프에 별배경 추가"
```

---

### Task 4: 전체 회귀 확인

**Files:** 없음 (검증만)

- [ ] **Step 1: 문서 탐색기 → 그래프 진입 버튼으로도 정상 진입되는지 확인**

`/projects/{id}/documents`에서 "그래프" 버튼 클릭 → `/projects/{id}/graph`로 이동, Task 2·3에서 확인한 인터랙션이 그대로 동작하는지 재확인.

- [ ] **Step 2: 전체 lint + 타입 체크**

Run: `cd frontend && pnpm lint && pnpm exec tsc --noEmit`
Expected: 에러 없음.

- [ ] **Step 3: 결과 기록**

수동 확인 중 튜닝이 필요했던 값(예: `LINK_DISTANCE`, 별 개수·반경, 초기 카메라 거리)이 있으면 MR 설명에 남긴다. 이 태스크는 커밋할 파일이 없으면 커밋하지 않는다.

---

## 실행 순서 요약

| 순서 | 태스크 | 산출물 | 커밋 |
| --- | --- | --- | --- |
| 1 | 라이브러리 교체 | `react-force-graph-3d`, `three` 설치 | 1 |
| 2 | GraphView 3D 전환 | 핵심 렌더링 + 인터랙션 | 1 |
| 3 | 별배경 추가 | 우주 배경 효과 | 1 |
| 4 | 전체 회귀 확인 | 수동 QA 기록 | 0 |

MR: push 전 `git fetch` + `git merge --no-commit --no-ff origin/develop` 리허설(CLAUDE.md 6번), MR 설명은 `.gitlab/merge_request_templates/default.md` 양식.
