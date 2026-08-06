/**
 * 문서 노드 — 색은 태그 팔레트(문서 카테고리와 같은 언어)를 쓴다.
 * 좌표는 손으로 잡았다: 가운데 질문 노드에서 뻗어 나가는 모양이 되게.
 */
const NODES = [
  { x: 130, y: 120, r: 13, color: 'var(--color-badge)', label: '질문' },
  { x: 56, y: 62, r: 9, color: 'var(--color-tag-blue)', label: '요구사항' },
  { x: 208, y: 70, r: 9, color: 'var(--color-tag-green)', label: '회의록' },
  { x: 44, y: 176, r: 8, color: 'var(--color-tag-orange)', label: 'API' },
  { x: 214, y: 182, r: 8, color: 'var(--color-tag-purple)', label: '일정' },
  { x: 132, y: 216, r: 7, color: 'var(--color-tag-pink)', label: '회고' },
];

/**
 * 지식 그래프 + 근거 링크.
 *
 * 가운데 노드(질문)에서 문서로 뻗은 선에 점선이 흐른다 — 답이 어느 문서에서 왔는지를
 * 선으로 보여주는 것이 이 그림의 전부다. 노드는 시차를 두고 숨을 쉰다.
 */
export function GraphPulse() {
  const [center, ...documents] = NODES;

  return (
    // overflow-visible: 노드 라벨은 SVG 좌표에 박혀 있어 글꼴이 커지면 viewBox 를 넘는다.
    // 넘쳐도 카드의 padding 안에서 그려지게 두는 편이 잘리는 것보다 낫다.
    <svg
      viewBox="0 0 260 260"
      className="h-full w-full overflow-visible"
      role="img"
      aria-label="문서 사이의 연결과 근거 링크"
    >
      {/* 문서끼리의 약한 연결 — 위키링크·키워드 유사도로 계산된 쪽 */}
      {documents.map((node, index) => {
        const next = documents[(index + 1) % documents.length];
        return (
          <line
            key={`web-${node.label}`}
            x1={node.x}
            y1={node.y}
            x2={next.x}
            y2={next.y}
            stroke="var(--color-border)"
            strokeWidth="1"
          />
        );
      })}

      {/* 질문 → 문서: 근거 링크. 점선이 문서 쪽에서 질문 쪽으로 흐른다 */}
      {documents.map((node, index) => (
        <line
          key={`ray-${node.label}`}
          x1={center.x}
          y1={center.y}
          x2={node.x}
          y2={node.y}
          stroke={node.color}
          strokeWidth="1.5"
          strokeDasharray="4 8"
          opacity="0.55"
          style={{ animationDelay: `${index * 220}ms` }}
          className="animate-landing-dash"
        />
      ))}

      {NODES.map((node, index) => (
        <g key={node.label}>
          <circle
            cx={node.x}
            cy={node.y}
            r={node.r}
            fill={node.color}
            opacity={index === 0 ? 1 : 0.9}
            style={{ animationDelay: `${index * 260}ms` }}
            className="animate-landing-pulse"
          />
          <text
            x={node.x}
            y={node.y + node.r + 14}
            textAnchor="middle"
            className="fill-(--color-text-secondary) text-xs"
          >
            {node.label}
          </text>
        </g>
      ))}
    </svg>
  );
}
