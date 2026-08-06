/** 인터뷰 답변 → 추천 → 초안. 카드 3장이 계단처럼 겹쳐 프로젝트 첫 문서 세트를 보여준다 */
const DRAFTS = [
  { title: '요구사항 정의서', lines: [92, 74, 58], tilt: '-3deg' },
  { title: 'API 명세', lines: [86, 62, 70], tilt: '1.5deg' },
  { title: '회의 규칙', lines: [78, 88, 54], tilt: '5deg' },
];

/**
 * AI 초안 묶음.
 *
 * 카드가 서로 다른 각도로 기울어 떠 있고, 위로 갈수록 늦게 흔들려 "여러 건이 동시에
 * 만들어지는" 느낌을 준다. 본문은 스켈레톤 줄로만 암시한다 — 가짜 문장을 채우면 읽으려
 * 들게 되고, 그건 이 그림이 할 일이 아니다.
 *
 * 자리 잡는 transform(계단 배치)과 흔들리는 transform(애니메이션)을 겉·안 두 겹으로
 * 나눈다. 한 요소에 함께 주면 키프레임이 배치를 덮어써 카드가 가운데로 겹친다.
 */
export function DraftStack() {
  return (
    <div className="relative mx-auto flex h-64 w-full max-w-sm items-center justify-center">
      {DRAFTS.map((draft, index) => (
        <div
          key={draft.title}
          style={{
            transform: `translate(${(index - 1) * 26}px, ${(index - 1) * -16}px)`,
            zIndex: index,
          }}
          className="absolute"
        >
          <div
            style={
              {
                '--landing-tilt': draft.tilt,
                animationDelay: `${index * 900}ms`,
              } as React.CSSProperties
            }
            className="animate-landing-float bg-bg-primary border-border shadow-card w-52 rounded-lg border p-4"
          >
            <div className="mb-3 flex items-center gap-2">
              <span className="bg-badge h-2 w-2 shrink-0 rounded-full" />
              <span className="truncate text-xs font-semibold">{draft.title}</span>
            </div>
            <div className="flex flex-col gap-1.5">
              {draft.lines.map((width, lineIndex) => (
                <span
                  key={lineIndex}
                  style={{ width: `${width}%` }}
                  className="bg-bg-tertiary block h-1.5 rounded-full"
                />
              ))}
            </div>
            <span className="text-text-muted mt-3 block text-xs">AI 초안</span>
          </div>
        </div>
      ))}
    </div>
  );
}
