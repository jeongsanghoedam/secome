'use client';

import { useRouter } from 'next/navigation';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import ForceGraph2D, {
  type ForceGraphMethods,
  type LinkObject,
  type NodeObject,
} from 'react-force-graph-2d';

import { DOCUMENT_CATEGORY_LABELS } from '@/hooks/useDocuments';
import {
  useProjectGraph,
  type GraphEdgeType,
  type GraphLink,
  type GraphNode,
  type GraphNodeType,
} from '@/hooks/useProjectGraph';

/**
 * 시뮬레이션이 좌표(x, y)를 덧붙이고 source/target 을 문자열에서 노드 객체로 바꿔치기한다.
 * 그래서 그 두 필드는 우리 타입에서 빼고 라이브러리 타입에 맡긴다 — 안 그러면 string 으로 굳어
 * 객체가 올 수 있다는 사실이 타입에서 사라진다.
 */
type SimLinkData = Omit<GraphLink, 'source' | 'target'>;
type SimNode = NodeObject<GraphNode>;
type SimLink = LinkObject<GraphNode, SimLinkData>;

/**
 * 노드 색은 "타입"에만 준다 — 문서 카테고리 5종까지 색으로 나누면 색각 이상에서 구분이 무너진다
 * (검증기 all-pairs 기준 3색까지만 통과). 카테고리는 hover 툴팁이 글자로 알려 준다.
 */
const NODE_COLORS: Record<GraphNodeType, string> = {
  FOLDER: '#2a78d6',
  DOCUMENT: '#eb6834',
  MINUTES: '#1baf7a',
};

const NODE_TYPE_LABELS: Record<GraphNodeType, string> = {
  FOLDER: '폴더',
  DOCUMENT: '문서',
  MINUTES: '회의록',
};

// HIERARCHY 를 짧고 강하게 → 같은 폴더 문서가 폴더 노드(허브) 주위로 자석처럼 뭉친다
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

/** 캔버스는 CSS 변수를 못 읽어서 토큰 값을 한 번 꺼내 쓴다 — 색 정의를 globals.css 한 곳에 남기기 위해 */
function readTokens() {
  const style = getComputedStyle(document.documentElement);
  const token = (name: string, fallback: string) =>
    style.getPropertyValue(name).trim() || fallback;
  return {
    surface: token('--color-bg-secondary', '#f8f7f4'),
    label: token('--color-text-secondary', '#6e6a62'),
    line: token('--color-text-muted', '#a6a198'),
  };
}

/** 시뮬레이션이 link.source 를 문자열에서 노드 객체로 바꿔치기하므로 양쪽 다 받는다 */
const endpointId = (end: SimLink['source']): string =>
  typeof end === 'object' && end !== null ? String(end.id) : String(end);

export default function GraphView({ projectId }: { projectId: string }) {
  const router = useRouter();
  const { data, isLoading, isError } = useProjectGraph(projectId);
  const fgRef = useRef<ForceGraphMethods<GraphNode, SimLinkData> | undefined>(undefined);
  const containerRef = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState({ width: 0, height: 0 });
  const [hoverId, setHoverId] = useState<string | null>(null);
  const [tokens, setTokens] = useState(() => ({
    surface: '#f8f7f4',
    label: '#6e6a62',
    line: '#a6a198',
  }));
  const hasFittedRef = useRef(false);

  // 시뮬레이션이 객체를 직접 변형하므로 react-query 캐시를 복사해서 넘긴다
  const graphData = useMemo(
    () => ({
      nodes: (data?.nodes ?? []).map((node) => ({ ...node })),
      links: (data?.links ?? []).map((link) => ({ ...link })),
    }),
    [data],
  );

  // hover 하이라이트용 인접 목록 — 시뮬레이션이 변형하기 전의 원본(문자열 id)으로 만든다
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

  useEffect(() => setTokens(readTokens()), []);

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

  // 엣지 타입별 물리 계수 — 이게 폴더 클러스터링의 핵심
  useEffect(() => {
    const fg = fgRef.current;
    if (!fg || !data) return;
    const link = fg.d3Force('link');
    if (link) {
      link.distance((l: SimLink) => LINK_DISTANCE[l.type]);
      link.strength((l: SimLink) => LINK_STRENGTH[l.type]);
    }
    fg.d3Force('charge')?.strength(-120);
  }, [data]);

  // 탭이 안 보이는 동안은 시뮬레이션을 멈춘다
  useEffect(() => {
    const onVisibility = () => {
      if (document.hidden) fgRef.current?.pauseAnimation();
      else fgRef.current?.resumeAnimation();
    };
    document.addEventListener('visibilitychange', onVisibility);
    return () => document.removeEventListener('visibilitychange', onVisibility);
  }, []);

  const handleNodeClick = useCallback(
    (node: SimNode) => {
      if (node.type === 'DOCUMENT') {
        router.push(`/projects/${projectId}/documents/${node.refId}`);
      } else if (node.type === 'MINUTES') {
        router.push(`/projects/${projectId}/meetings/${node.refId}`);
      } else {
        // 폴더는 상세 페이지가 없으니 확대로 답한다
        fgRef.current?.centerAt(node.x, node.y, 600);
        fgRef.current?.zoom(3, 600);
      }
    },
    [projectId, router],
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
    <div ref={containerRef} className="bg-bg-secondary relative h-full w-full overflow-hidden">
      {/* 색만으로 종류를 알게 하지 않기 위한 범례. 모양도 색과 같이 종류를 가리킨다 */}
      <ul className="border-border bg-bg-primary/85 absolute top-3 left-3 z-10 flex list-none gap-3 rounded-md border px-3 py-2 text-xs">
        {(Object.keys(NODE_COLORS) as GraphNodeType[]).map((type) => (
          <li key={type} className="text-text-secondary flex items-center gap-1.5">
            <span
              aria-hidden
              className={
                type === 'FOLDER' ? 'size-2.5 rounded-sm' : type === 'MINUTES' ? 'size-2.5 rotate-45' : 'size-2.5 rounded-full'
              }
              style={{ backgroundColor: NODE_COLORS[type] }}
            />
            {NODE_TYPE_LABELS[type]}
          </li>
        ))}
      </ul>

      <ForceGraph2D<GraphNode, SimLinkData>
        ref={fgRef}
        width={size.width}
        height={size.height}
        graphData={graphData}
        cooldownTicks={200}
        onEngineStop={() => {
          // 첫 안정화 때만 화면 맞춤 — 드래그 후 재안정화 때 시점이 튀지 않게
          if (!hasFittedRef.current) {
            hasFittedRef.current = true;
            fgRef.current?.zoomToFit(400, 60);
          }
        }}
        onNodeHover={(node) => setHoverId(node ? String(node.id) : null)}
        onNodeClick={handleNodeClick}
        nodeLabel={(node) =>
          node.type === 'DOCUMENT' && node.category
            ? `${node.label} · ${DOCUMENT_CATEGORY_LABELS[node.category]}`
            : `${node.label} · ${NODE_TYPE_LABELS[node.type]}`
        }
        nodeCanvasObject={(node, ctx, globalScale) => {
          const highlighted =
            !hoverId || String(node.id) === hoverId || neighbors.get(hoverId)?.has(String(node.id));
          const radius = 3 + Math.sqrt(node.degree) * 1.3;
          const x = node.x ?? 0;
          const y = node.y ?? 0;

          ctx.globalAlpha = highlighted ? 1 : 0.15;
          ctx.beginPath();
          if (node.type === 'FOLDER') {
            ctx.roundRect(x - radius, y - radius, radius * 2, radius * 2, radius * 0.35);
          } else if (node.type === 'MINUTES') {
            ctx.moveTo(x, y - radius);
            ctx.lineTo(x + radius, y);
            ctx.lineTo(x, y + radius);
            ctx.lineTo(x - radius, y);
            ctx.closePath();
          } else {
            ctx.arc(x, y, radius, 0, 2 * Math.PI);
          }
          ctx.fillStyle = NODE_COLORS[node.type];
          ctx.fill();
          // 겹친 노드끼리 붙어 보이지 않게 표면색 링을 두른다
          ctx.lineWidth = 1.5 / globalScale;
          ctx.strokeStyle = tokens.surface;
          ctx.stroke();

          // 라벨은 확대했을 때 또는 hover 이웃일 때만 — 전체 라벨은 소음이자 렌더 비용
          if (globalScale > 1.4 || (hoverId && highlighted)) {
            ctx.font = `${Math.max(11 / globalScale, 2)}px Pretendard, sans-serif`;
            ctx.textAlign = 'center';
            ctx.textBaseline = 'top';
            ctx.fillStyle = tokens.label;
            ctx.fillText(node.label, x, y + radius + 2);
          }
          ctx.globalAlpha = 1;
        }}
        nodePointerAreaPaint={(node, color, ctx) => {
          // 클릭 판정 영역은 시각 반지름보다 넉넉하게
          ctx.fillStyle = color;
          ctx.beginPath();
          ctx.arc(node.x ?? 0, node.y ?? 0, 8, 0, 2 * Math.PI);
          ctx.fill();
        }}
        linkColor={(link) => {
          // 선은 색으로 종류를 나누지 않는다 — 굵기(weight)와 파티클이 그 일을 한다
          if (!hoverId) return tokens.line;
          const touchesHover =
            endpointId(link.source) === hoverId || endpointId(link.target) === hoverId;
          return touchesHover ? tokens.line : 'rgba(166, 161, 152, 0.12)';
        }}
        linkWidth={(link) => Math.max(0.5, link.weight * 0.6)}
        linkDirectionalParticles={(link) =>
          link.type === 'REFERENCE' || link.type === 'MEETING_REF' ? 2 : 0
        }
        linkDirectionalParticleWidth={2}
        linkDirectionalParticleSpeed={0.006}
      />
    </div>
  );
}
