'use client';

import { useRouter } from 'next/navigation';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import ForceGraph3D, {
  type ForceGraphMethods,
  type LinkObject,
  type NodeObject,
} from 'react-force-graph-3d';
import * as THREE from 'three';

import { DOCUMENT_CATEGORY_LABELS } from '@/hooks/useDocuments';
import {
  useProjectGraph,
  type GraphEdgeType,
  type GraphLink,
  type GraphNode,
  type GraphNodeType,
} from '@/hooks/useProjectGraph';
import { createLabelSprite, disposeLabelSprite } from '@/lib/graphLabelSprite';
import {
  linkParticleCount,
  normalizeLinkDirection,
  seedNodePositions,
  snapshotPositions,
  type LayoutSnapshot,
} from '@/lib/graphModel';
import { useGraphLayoutStore } from '@/store/useGraphLayoutStore';

/** 시뮬레이션이 좌표(x, y, z)를 덧붙이므로 원본 타입을 넓힌다 */
type SimNode = NodeObject & GraphNode;
/**
 * 시뮬레이션이 link.source/target 을 문자열에서 노드 객체로 바꿔치기한다. GraphLink 의
 * source/target(string)을 그대로 섞으면 교차 타입이 string 으로 좁혀져 이 사실이 사라지므로,
 * 그 두 필드는 빼고 라이브러리의 LinkObject 쪽 정의(NodeObject 까지 포괄)를 따른다.
 */
type SimLink = Omit<GraphLink, 'source' | 'target'> & LinkObject<GraphNode>;

const NODE_TYPE_LABELS: Record<GraphNodeType, string> = {
  FOLDER: '폴더',
  DOCUMENT: '문서',
  MINUTES: '회의록',
};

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

// 선은 색으로 종류를 나누지 않는다 — 굵기(weight)와 파티클이 그 일을 한다.
// 검은 배경에서 확실히 보이도록 흰색 계열로 통일하고 알파로만 강약을 준다.
const LINK_COLORS: Record<GraphEdgeType, string> = {
  HIERARCHY: 'rgba(255, 255, 255, 0.55)',
  REFERENCE: 'rgba(255, 255, 255, 0.75)',
  MEETING_REF: 'rgba(255, 255, 255, 0.75)',
  KEYWORD: 'rgba(255, 255, 255, 0.2)',
};
const LINK_COLOR_DIMMED = 'rgba(255, 255, 255, 0.05)';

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

/** 시뮬레이션이 link.source 를 문자열에서 노드 객체로 바꿔치기하므로 양쪽 다 받는다 */
const endpointId = (end: string | number | SimNode): string =>
  typeof end === 'object' && end !== null ? String(end.id) : String(end);

/**
 * 노드별 렌더 자원. 호버 시 전체 리렌더 없이 opacity 만 바꾸려고 머티리얼을 직접 들고 있고,
 * 노드가 재생성되거나 언마운트될 때 GPU 자원을 해제하려고 dispose 도 함께 담는다.
 */
interface NodeVisual {
  sphereMaterial: THREE.MeshLambertMaterial;
  labelMaterial: THREE.SpriteMaterial | null;
  dispose: () => void;
}

export default function GraphView({ projectId }: { projectId: string }) {
  const router = useRouter();
  const { data, isLoading, isError } = useProjectGraph(projectId);
  const fgRef = useRef<ForceGraphMethods<SimNode, SimLink>>(undefined);
  const containerRef = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState({ width: 0, height: 0 });
  const [hoverNode, setHoverNode] = useState<SimNode | null>(null);
  // 폴더를 클릭하면 그 폴더에서 하위 문서로 파티클을 흘려 소속 관계를 보여준다
  const [selectedFolderId, setSelectedFolderId] = useState<string | null>(null);
  /**
   * 마운트 시점의 캐시만 쓴다. 스토어를 구독하면 안정화 직후 save 로 리렌더가 일어나고,
   * graphData 가 다시 만들어지면서 시뮬레이션이 재시작되는 고리가 생긴다.
   */
  const [cachedLayout] = useState<LayoutSnapshot | null>(
    () => useGraphLayoutStore.getState().layouts[projectId] ?? null,
  );
  const hasPositionedRef = useRef(false);
  const visualsRef = useRef(new Map<string, NodeVisual>());
  /** 별배경 지오메트리·머티리얼·Points — 언마운트 시 해제하려고 들고 있는다 */
  const starFieldRef = useRef<{
    geometry: THREE.BufferGeometry;
    material: THREE.PointsMaterial;
    points: THREE.Points;
  } | null>(null);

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

  // 별배경 — 마운트 시 한 번만 심는다. 언마운트 시 cleanup 이 starFieldRef 를 null 로 초기화하므로
  // starFieldRef.current 가 null 이면 다시 심는다. 데이터 리페치돼도 다시 만들지 않는다.
  useEffect(() => {
    const fg = fgRef.current;
    if (!fg || starFieldRef.current) return;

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
    const points = new THREE.Points(geometry, material);
    fg.scene().add(points);
    starFieldRef.current = { geometry, material, points };
  }, [data]);

  // 캐시로 시작한 경우엔 onEngineStop 을 기다리지 않고 바로 카메라를 잡는다
  useEffect(() => {
    if (!isSeeded || hasPositionedRef.current) return;
    hasPositionedRef.current = true;
    fgRef.current?.cameraPosition({ x: 0, y: 0, z: 600 }, { x: 0, y: 0, z: 0 }, 0);
  }, [isSeeded]);

  // 탭이 안 보이는 동안은 시뮬레이션을 멈춘다
  useEffect(() => {
    const onVisibility = () => {
      if (document.hidden) fgRef.current?.pauseAnimation();
      else fgRef.current?.resumeAnimation();
    };
    document.addEventListener('visibilitychange', onVisibility);
    return () => document.removeEventListener('visibilitychange', onVisibility);
  }, []);

  // graphData 가 바뀔 때(리페치로 노드가 삭제되는 경우 등)마다 사라진 노드의 시각 자원을
  // 해제한다. getNodeThreeObject 는 같은 id 가 다시 불릴 때만 이전 자원을 지우므로, 데이터에서
  // 완전히 빠진 노드는 이 효과가 없으면 지오메트리·머티리얼·텍스처가 페이지를 나갈 때까지
  // 살아남고, 호버 효과도 더 이상 화면에 없는 머티리얼에 계속 opacity 를 쓰게 된다.
  // force-graph 는 이 렌더 사이클 안에서 새 노드용 오브젝트를 이미 동기적으로 만들어 두므로,
  // 여기서 현재 id 집합과 비교해 지워진 노드만 골라 지워도 방금 만든 자원을 건드리지 않는다.
  useEffect(() => {
    const currentIds = new Set(graphData.nodes.map((node) => node.id));
    visualsRef.current.forEach((visual, id) => {
      if (!currentIds.has(id)) {
        visual.dispose();
        visualsRef.current.delete(id);
      }
    });
  }, [graphData]);

  // 언마운트 시 노드 지오메트리·머티리얼·텍스처와 별배경 자원을 해제한다. 안 하면 그래프
  // 페이지를 드나들 때마다 GPU 자원이 샌다 — 노드마다 캔버스 텍스처가 붙으면서 무시할 수
  // 없게 됐다.
  useEffect(() => {
    const visuals = visualsRef.current;
    const fg = fgRef.current;
    return () => {
      visuals.forEach((visual) => visual.dispose());
      visuals.clear();

      const starField = starFieldRef.current;
      if (starField) {
        fg?.scene().remove(starField.points);
        starField.geometry.dispose();
        starField.material.dispose();
        starFieldRef.current = null;
      }
    };
  }, []);

  // react-force-graph-3d(react-kapsule)는 각 accessor prop 을 참조 동일성으로 diff 한다 —
  // 매 렌더마다 새 함수 리터럴을 넘기면 nodeThreeObject/link* 가 "바뀐 것"으로 잡혀 노드·링크
  // 메시가 통째로 재생성되고, visualsRef 에 새 머티리얼이 들어와 호버 opacity 가 리셋된다.
  // 그래서 아래 렌더링 accessor prop 들(nodeLabel/nodeThreeObject/link*)은 useCallback 으로
  // 참조를 고정한다 — onEngineStop 같은 이벤트 콜백까지 전부 그렇다는 뜻은 아니다.
  const handleNodeClick = useCallback(
    (node: NodeObject) => {
      const simNode = node as SimNode;
      if (simNode.type === 'DOCUMENT') {
        router.push(`/projects/${projectId}/documents/${simNode.refId}`);
        return;
      }
      if (simNode.type === 'MINUTES') {
        router.push(`/projects/${projectId}/meetings/${simNode.refId}`);
        return;
      }
      // 폴더는 상세 페이지가 없으니, 카메라가 그 지점 근처로 날아가고 하위 문서로 파티클이 흐른다
      setSelectedFolderId(simNode.id);
      const fg = fgRef.current;
      const x = simNode.x ?? 0;
      const y = simNode.y ?? 0;
      const z = simNode.z ?? 0;
      const distanceFromOrigin = Math.hypot(x, y, z) || 1;
      const zoomRatio = 1 + 120 / distanceFromOrigin;
      fg?.cameraPosition(
        { x: x * zoomRatio, y: y * zoomRatio, z: z * zoomRatio },
        { x, y, z },
        800,
      );
    },
    [projectId, router],
  );

  const handleNodeHover = useCallback((node: NodeObject | null) => {
    setHoverNode((node as SimNode) ?? null);
  }, []);

  const handleBackgroundClick = useCallback(() => setSelectedFolderId(null), []);

  const getNodeLabel = useCallback((node: NodeObject) => {
    const simNode = node as SimNode;
    return simNode.type === 'DOCUMENT' && simNode.category
      ? `${simNode.label} · ${DOCUMENT_CATEGORY_LABELS[simNode.category]}`
      : `${simNode.label} · ${NODE_TYPE_LABELS[simNode.type]}`;
  }, []);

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

  // hoverNode 는 의도적으로 의존성에 둔다 — 호버에 따라 링크 색이 바뀌어야 하는 유일한 accessor
  const getLinkColor = useCallback(
    (link: LinkObject) => {
      const simLink = link as SimLink;
      if (!hoverNode) return LINK_COLORS[simLink.type];
      const source = endpointId(simLink.source as string | number | SimNode);
      const target = endpointId(simLink.target as string | number | SimNode);
      return source === hoverNode.id || target === hoverNode.id
        ? LINK_COLORS[simLink.type]
        : LINK_COLOR_DIMMED;
    },
    [hoverNode],
  );

  const getLinkWidth = useCallback(
    (link: LinkObject) => Math.max(0.5, (link as SimLink).weight * 0.6),
    [],
  );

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

  if (isLoading) {
    return (
      <div className="text-text-muted flex h-full items-center justify-center text-sm">
        그래프를 만드는 중…
      </div>
    );
  }

  if (isError) {
    return (
      <div className="text-text-muted flex h-full items-center justify-center text-sm">
        그래프를 불러오지 못했습니다.
      </div>
    );
  }

  if (graphData.nodes.length === 0) {
    return (
      <div className="text-text-muted flex h-full items-center justify-center text-sm">
        아직 이을 문서가 없습니다. 문서를 만들면 여기에 나타납니다.
      </div>
    );
  }

  return (
    <div ref={containerRef} className="h-full w-full overflow-hidden">
      <ForceGraph3D
        ref={fgRef}
        width={size.width}
        height={size.height}
        graphData={graphData}
        backgroundColor="#0b0e14"
        cooldownTicks={isSeeded ? 0 : 200}
        // cooldownTime 기본값(15000ms)은 벽시계 기준이라 탭이 백그라운드에 있는 동안에도
        // 흐른다. 탭을 숨겼다가 늦게 돌아오면 틱 수와 무관하게 시간 초과로 onEngineStop 이
        // 먼저 불려, 아직 뭉쳐 있는 좌표가 "안정화된 레이아웃"으로 캐시에 저장되고 그 뒤로는
        // 세션 내내 원점 근처 뭉치로만 보이게 된다. 틱 카운터만으로 멈추게 하려고 무한대로 둔다.
        cooldownTime={Infinity}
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
        onNodeHover={handleNodeHover}
        onNodeClick={handleNodeClick}
        onBackgroundClick={handleBackgroundClick}
        nodeLabel={getNodeLabel}
        nodeThreeObject={getNodeThreeObject}
        linkColor={getLinkColor}
        linkWidth={getLinkWidth}
        linkDirectionalParticles={getLinkParticles}
        linkDirectionalParticleWidth={2}
        linkDirectionalParticleSpeed={0.006}
      />
    </div>
  );
}
