const CENTER = 150;
/** 고리 반지름. 라벨이 들어갈 바깥 여백(각 변 90)을 남기려고 작게 잡았다 */
const RADIUS = 60;
/** 라벨을 노드에서 얼마나 떼어 놓는지 */
const NODE_R = 9;
const LABEL_GAP = 18;
const LINE_GAP = 14;

/**
 * 고리의 네 지점. 라벨을 노드의 어느 쪽에 둘지 함께 들고 있다 —
 * 12·6시는 위·아래로 쌓고, 3·9시는 좌우로 밀어야 노드 원과 겹치지 않는다.
 *
 * detail 은 놓이는 쪽에 따라 길이 상한이 다르다. 좌우로 나가는 것(3·9시)은 남은 폭이
 * 63 뿐이라 짧게 쓴다(한글 네 자 + 공백이 상한) — 길게 쓰면 viewBox 를 넘는다.
 */
const STAGES = [
  { label: '회의', detail: '세션대로 진행', side: 'top' },
  { label: '대화 로그', detail: 'STT 변환', side: 'right' },
  { label: '회의록', detail: 'AI 초안 · 편집', side: 'bottom' },
  { label: '문서 갱신', detail: '제안 검토', side: 'left' },
] as const;

/** 12시(-90°)에서 시계 방향으로 n등분한 원 위의 좌표 */
function pointAt(index: number, total: number, radius: number) {
  const angle = (index / total) * Math.PI * 2 - Math.PI / 2;
  return { x: CENTER + Math.cos(angle) * radius, y: CENTER + Math.sin(angle) * radius };
}

/** 라벨 두 줄의 기준점과 정렬. 노드 바깥으로만 나가게 계산한다 */
function labelLayout(side: (typeof STAGES)[number]['side'], x: number, y: number) {
  switch (side) {
    case 'top':
      // 위로 쌓는다 — 아래쪽 줄이 노드에 닿지 않게 두 줄만큼 올린다
      return { x, first: y - NODE_R - LABEL_GAP - LINE_GAP, anchor: 'middle' as const };
    case 'bottom':
      return { x, first: y + NODE_R + LABEL_GAP, anchor: 'middle' as const };
    case 'right':
      return { x: x + NODE_R + LABEL_GAP, first: y - 3, anchor: 'start' as const };
    case 'left':
      return { x: x - NODE_R - LABEL_GAP, first: y - 3, anchor: 'end' as const };
  }
}

/**
 * 회의 → 대화 로그 → 회의록 → 문서 갱신이 닫힌 고리로 돈다.
 *
 * 궤도를 도는 점은 회전하는 그룹 안의 정지한 점이다 — offset-path 보다 지원 범위가 넓고
 * 계산도 없다. 화살표 대신 흐르는 점선이 방향을 말한다.
 *
 * 라벨은 SVG 좌표에 박혀 있어 글꼴이 커지면 viewBox 를 넘을 수 있다(예전에 6시 방향 두 번째
 * 줄이 y=262 로 260 을 넘어 잘렸다). 지금은 각 변에 90 의 여백을 두고, 그래도 넘칠 때는
 * overflow-visible 로 카드 padding 안에서 그려지게 한다 — 잘리는 것보다 낫다.
 */
export function LoopDiagram() {
  return (
    <svg
      viewBox="0 0 300 300"
      className="h-full w-full overflow-visible"
      role="img"
      aria-label="회의에서 문서 갱신까지의 순환"
    >
      {/* 바깥 궤도 — 아주 느리게 돌아 정지 화면이 아니라는 것만 알린다 */}
      <circle
        cx={CENTER}
        cy={CENTER}
        r={RADIUS + 22}
        fill="none"
        stroke="var(--color-border)"
        strokeWidth="1"
        strokeDasharray="2 10"
        className="animate-landing-spin"
      />
      {/* 고리 본체 — 점선이 시계 방향으로 흐른다 */}
      <circle
        cx={CENTER}
        cy={CENTER}
        r={RADIUS}
        fill="none"
        stroke="var(--color-badge)"
        strokeWidth="1.5"
        strokeDasharray="6 8"
        strokeLinecap="round"
        opacity="0.5"
        className="animate-landing-dash"
      />
      {/* 궤도를 도는 점 = 한 회의가 고리를 한 바퀴 도는 모습 */}
      <g className="animate-landing-orbit" style={{ transformOrigin: `${CENTER}px ${CENTER}px` }}>
        <circle cx={CENTER} cy={CENTER - RADIUS} r="5" fill="var(--color-badge)" />
      </g>

      {STAGES.map((stage, index) => {
        const { x, y } = pointAt(index, STAGES.length, RADIUS);
        const label = labelLayout(stage.side, x, y);
        return (
          <g key={stage.label}>
            <circle
              cx={x}
              cy={y}
              r={NODE_R}
              fill="var(--color-bg-primary)"
              stroke="var(--color-border)"
            />
            <circle cx={x} cy={y} r="3.5" fill="var(--color-text-primary)" />
            <text
              x={label.x}
              y={label.first}
              textAnchor={label.anchor}
              className="fill-(--color-text-primary) text-xs font-semibold"
            >
              {stage.label}
            </text>
            <text
              x={label.x}
              y={label.first + LINE_GAP}
              textAnchor={label.anchor}
              className="fill-(--color-text-muted) text-xs"
            >
              {stage.detail}
            </text>
          </g>
        );
      })}
    </svg>
  );
}
