import type { CSSProperties } from 'react';

import LoginCard from '@/components/auth/LoginCard';
import { Reveal } from '@/components/landing/Reveal';
import { ThreadsCanvas } from '@/components/landing/ThreadsCanvas';

/** 로그인 화면에서 한 번 더 말해 두는 것 — 랜딩의 네 절을 한 줄씩으로 줄인 것이다 */
const POINTS = [
  '회의 → 대화 로그 → 회의록 → 문서 갱신이 한 바퀴로 이어집니다',
  '안건(세션) 단위로 진행하고, 기록도 그 구조를 따릅니다',
  '프로젝트 문서를 근거로 답하는 AI가 회의 중에도 붙어 있습니다',
];

// Next.js 15 App Router에서 searchParams를 다루기 위한 타입 정의
// page의 searchParams는 Promise로 처리될 수 있으므로, page 밖에서 읽을 경우 주의
// 여기서는 가장 간단하게 렌더링 시점에 searchParams를 받아올 수 있는 구조 사용.
// 하지만 searchParams를 사용하면 전체 페이지가 Dynamic Rendering으로 바뀜

export default async function LoginPage({
  searchParams,
}: {
  searchParams: Promise<{ [key: string]: string | string[] | undefined }>;
}) {
  const params = await searchParams;
  const error = params.error as string | undefined;

  return (
    // landing: 랜딩과 같은 모션 묶음을 쓴다 — prefers-reduced-motion 스위치도 함께 걸린다
    <main className="landing bg-bg-primary relative flex min-h-screen items-center justify-center overflow-hidden px-6 py-16">
      {/* 배경 세 겹은 랜딩과 같다 — 첫 화면과 로그인이 같은 공간으로 읽힌다 */}
      <ThreadsCanvas className="pointer-events-none absolute inset-0 h-full w-full" />
      <div className="landing-grid pointer-events-none absolute inset-0 opacity-50" />
      <div aria-hidden className="pointer-events-none absolute inset-0 overflow-hidden">
        <span
          style={{ '--landing-tilt': '12deg' } as CSSProperties}
          className="border-border animate-landing-float absolute top-[14%] left-[10%] h-20 w-20 rounded-lg border"
        />
        <span
          style={{ '--landing-tilt': '-14deg', animationDelay: '1.8s' } as CSSProperties}
          className="border-badge animate-landing-float absolute bottom-[16%] left-[22%] h-12 w-12 rounded-full border opacity-40"
        />
        <span
          style={{ '--landing-tilt': '24deg', animationDelay: '3.2s' } as CSSProperties}
          className="bg-bg-tertiary animate-landing-float absolute top-[22%] right-[12%] h-16 w-16 rounded-md"
        />
      </div>

      <div className="relative grid w-full max-w-(--content-max-width) items-center gap-12 lg:grid-cols-2">
        {/* 소개는 넓은 화면에서만 — 좁은 화면에서 로그인 앞에 읽을 거리를 만들지 않는다 */}
        <Reveal className="hidden lg:block">
          <p className="text-badge mb-3 flex items-center gap-2 text-xs font-semibold">
            <span className="bg-badge h-1.5 w-1.5 rounded-full" />
            문서 기반 협업 도구
          </p>
          <h2 className="text-text-primary text-3xl leading-tight font-bold break-keep">
            회의에서 정한 것이
            <br />
            <span className="relative inline-block">
              문서에 남는다
              <span
                aria-hidden
                className="bg-badge absolute -bottom-1 left-0 h-3 w-full rounded-full opacity-25"
              />
            </span>
          </h2>
          <ul className="mt-8 flex flex-col gap-3">
            {POINTS.map((point) => (
              <li key={point} className="text-text-secondary flex gap-2.5 text-sm break-keep">
                {/* 랜딩과 같은 기하 불릿 — 체크 아이콘을 쓰지 않는다 */}
                <span className="border-text-primary mt-1.5 h-2 w-2 shrink-0 rotate-45 border" />
                {point}
              </li>
            ))}
          </ul>
        </Reveal>

        <Reveal delay={120}>
          <LoginCard error={error} />
        </Reveal>
      </div>
    </main>
  );
}
