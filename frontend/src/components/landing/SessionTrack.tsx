/** 세션 계획 예시 — 폭이 곧 소요 시간이다 */
const SESSIONS = [
  { title: '지난 회의 리뷰', minutes: 10, ratio: 20 },
  { title: '릴리스 범위 결정', minutes: 25, ratio: 50 },
  { title: '리스크 점검', minutes: 15, ratio: 30 },
];

/** 파형 막대 개수와 세션 경계가 놓이는 자리(비율에 맞춰 20% · 70%) */
const BAR_COUNT = 60;
const BOUNDARY_BARS = [Math.round(BAR_COUNT * 0.2), Math.round(BAR_COUNT * 0.7)];

/**
 * 세션(안건) 트랙 — 계획한 시간이 트랙의 폭이고, 그 위를 진행 표시가 한 번 훑는다.
 *
 * 채움과 재생 헤드는 **한 요소**다(오른쪽 경계선이 곧 재생 헤드). 블록마다 따로 채우면
 * 시작 타이밍이 어긋나 끊겨 보인다. 트랙 뒤에 깔고 블록 배경을 비워 글자가 위에 남게 한다.
 */
export function SessionTrack() {
  return (
    <div className="flex w-full flex-col gap-3">
      <div className="relative">
        {/* 뒤에서 훑는 진행 표시 — 뒤 형제라 위의 트랙이 그대로 덮어 그려진다 */}
        <div aria-hidden className="absolute inset-0 overflow-hidden rounded-md">
          <div className="bg-bg-tertiary border-badge animate-landing-sweep h-full border-r-2" />
        </div>

        <div className="border-border relative flex overflow-hidden rounded-md border">
          {SESSIONS.map((session, index) => (
            <div
              key={session.title}
              style={{ width: `${session.ratio}%` }}
              className={`px-3 py-2.5 ${index > 0 ? 'border-border border-l' : ''}`}
            >
              <span className="block truncate text-xs font-medium break-keep">{session.title}</span>
              <span className="text-text-muted block text-xs">{session.minutes}분</span>
            </div>
          ))}
        </div>
      </div>

      {/* 세션 경계로 끊긴 녹음 파형 */}
      <div className="flex h-12 items-end gap-px" aria-hidden>
        {Array.from({ length: BAR_COUNT }, (_, index) => {
          const boundary = BOUNDARY_BARS.includes(index);
          // 결정론적인 높이 — 렌더마다 달라지면 하이드레이션이 어긋난다
          const height = 20 + Math.abs(Math.sin(index * 0.9)) * 60;
          return (
            <span
              key={index}
              style={{ height: `${boundary ? 100 : height}%` }}
              className={`flex-1 rounded-full ${boundary ? 'bg-badge' : 'bg-bg-active'}`}
            />
          );
        })}
      </div>
      <p className="text-text-muted text-xs break-keep">
        세션 경계마다 녹음이 끊겨, 대화 로그와 회의록이 안건 구조를 그대로 따른다.
      </p>
    </div>
  );
}
