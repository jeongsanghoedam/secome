import { ArrowRight, MessageSquareText, Repeat, Sparkles, Timer } from 'lucide-react';
import Image from 'next/image';
import Link from 'next/link';
import type { CSSProperties, ReactNode } from 'react';

import { DraftStack } from '@/components/landing/DraftStack';
import { GraphPulse } from '@/components/landing/GraphPulse';
import { LoopDiagram } from '@/components/landing/LoopDiagram';
import { Reveal } from '@/components/landing/Reveal';
import { SessionTrack } from '@/components/landing/SessionTrack';
import { ThreadsCanvas } from '@/components/landing/ThreadsCanvas';

const FEATURES = [
  { icon: Repeat, title: '회의 → 문서', text: '회의 결과가 문서 수정 제안으로 돌아온다' },
  { icon: Timer, title: '세션 단위 진행', text: '안건마다 시간·녹음·기록이 나뉜다' },
  { icon: MessageSquareText, title: '문서 기반 AI', text: '근거 문서 링크를 달아 답한다' },
  { icon: Sparkles, title: 'AI 초안', text: '빈 프로젝트에 첫 문서 세트를 깔아 준다' },
];

/** 기능 한 절 — 글과 그림을 좌우로 놓고, 짝수 번째는 자리를 바꾼다 */
function Section({
  index,
  id,
  eyebrow,
  title,
  body,
  points,
  visual,
}: {
  index: number;
  id?: string;
  eyebrow: string;
  title: string;
  body: string;
  points: string[];
  visual: ReactNode;
}) {
  const flipped = index % 2 === 1;

  return (
    <section id={id} className="border-border border-t py-20">
      <div className="mx-auto grid w-full max-w-(--content-max-width) items-center gap-12 px-6 lg:grid-cols-2">
        <Reveal className={flipped ? 'lg:order-2' : ''}>
          <p className="text-badge mb-3 flex items-center gap-2 text-xs font-semibold">
            <span className="bg-badge h-1.5 w-1.5 rounded-full" />
            {eyebrow}
          </p>
          <h2 className="text-text-primary mb-4 text-2xl font-bold break-keep">{title}</h2>
          <p className="text-text-secondary mb-6 text-sm leading-relaxed break-keep">{body}</p>
          <ul className="flex flex-col gap-2.5">
            {points.map((point) => (
              <li key={point} className="text-text-primary flex gap-2.5 text-sm break-keep">
                {/* 체크 아이콘 대신 기하 도형 — 화면 전체의 기하학적 결을 유지한다 */}
                <span className="border-text-primary mt-1.5 h-2 w-2 shrink-0 rotate-45 border" />
                {point}
              </li>
            ))}
          </ul>
        </Reveal>

        <Reveal delay={120} className={flipped ? 'lg:order-1' : ''}>
          {/* 그림은 흰 표면 위 카드 한 장 — 점 격자는 카드 안쪽에서 은은하게 흐른다 */}
          <div className="border-border bg-bg-primary relative overflow-hidden rounded-xl border p-6">
            <div className="landing-grid pointer-events-none absolute inset-0 opacity-40" />
            <div className="relative aspect-square w-full">{visual}</div>
          </div>
        </Reveal>
      </div>
    </section>
  );
}

export default function Home() {
  return (
    // landing: 이 안의 모션만 prefers-reduced-motion 에서 한 번에 멈춘다(globals.css)
    <main className="landing bg-bg-primary min-h-screen overflow-x-hidden">
      {/* ── 히어로 ────────────────────────────────────────────── */}
      <section className="relative flex min-h-screen flex-col justify-center overflow-hidden py-24">
        {/* 배경 세 겹: 흐르는 실 → 점 격자 → 떠 있는 도형 */}
        <ThreadsCanvas className="pointer-events-none absolute inset-0 h-full w-full" />
        <div className="landing-grid pointer-events-none absolute inset-0 opacity-50" />
        <div aria-hidden className="pointer-events-none absolute inset-0 overflow-hidden">
          <span
            style={{ '--landing-tilt': '12deg' } as CSSProperties}
            className="border-border animate-landing-float absolute top-[18%] left-[8%] h-24 w-24 rounded-lg border"
          />
          <span
            style={{ '--landing-tilt': '-8deg', animationDelay: '1.5s' } as CSSProperties}
            className="border-badge animate-landing-float absolute top-[26%] right-[12%] h-16 w-16 rounded-full border opacity-40"
          />
          <span
            style={{ '--landing-tilt': '30deg', animationDelay: '3s' } as CSSProperties}
            className="bg-bg-tertiary animate-landing-float absolute bottom-[18%] left-[18%] h-12 w-12 rounded-md"
          />
          <span
            style={{ '--landing-tilt': '-20deg', animationDelay: '2.2s' } as CSSProperties}
            className="border-border animate-landing-float absolute right-[18%] bottom-[22%] h-20 w-20 border"
          />
        </div>

        <div className="relative mx-auto w-full max-w-(--content-max-width) px-6">
          <Reveal>
            <span className="border-border text-text-secondary mb-6 inline-flex items-center gap-2 rounded-full border px-3 py-1 text-xs backdrop-blur">
              <span className="bg-success h-1.5 w-1.5 rounded-full" />
              문서 기반 협업 도구
            </span>
          </Reveal>

          <Reveal delay={80}>
            <h1 className="text-text-primary text-4xl leading-tight font-bold break-keep sm:text-5xl">
              회의에서 정한 것이
              <br />
              <span className="relative inline-block">
                문서에 남는다
                {/* 잉크가 번진 듯한 밑줄 — 제목의 무게중심을 아래로 내린다 */}
                <span
                  aria-hidden
                  className="bg-badge absolute -bottom-1 left-0 h-3 w-full rounded-full opacity-25"
                />
              </span>
            </h1>
          </Reveal>

          <Reveal delay={160}>
            <p className="text-text-secondary mt-6 max-w-xl text-base leading-relaxed break-keep">
              SeCoMe는 회의를 기록하는 도구가 아니라, 회의 결과를 문서에 반영시키는 도구입니다.
              안건대로 회의를 진행하고, 대화 로그와 회의록이 자동으로 만들어지고, 그 회의록을 근거로
              고쳐야 할 문서를 찾아 제안합니다.
            </p>
          </Reveal>

          <Reveal delay={240}>
            <div className="mt-10 flex flex-wrap items-center gap-3">
              <Link
                href="/login"
                className="bg-btn-primary text-btn-primary-text inline-flex items-center gap-2 rounded-md px-5 py-3 text-sm font-semibold transition-transform hover:-translate-y-0.5"
              >
                시작하기 <ArrowRight size={16} />
              </Link>
              <a
                href="#loop"
                className="border-btn-outline text-text-primary hover:bg-bg-hover inline-flex items-center gap-2 rounded-md border px-5 py-3 text-sm font-semibold transition-colors"
              >
                어떻게 동작하나요
              </a>
            </div>
          </Reveal>

          {/* 기능 요약 네 장 — 순서대로 떠오른다 */}
          <div className="mt-16 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {FEATURES.map((feature, index) => (
              <Reveal key={feature.title} delay={320 + index * 90}>
                <div className="border-border bg-bg-primary hover:border-btn-outline h-full rounded-lg border p-4 transition-colors">
                  <feature.icon size={18} className="text-badge mb-3" />
                  <p className="text-text-primary text-sm font-semibold">{feature.title}</p>
                  <p className="text-text-secondary mt-1 text-xs leading-relaxed break-keep">
                    {feature.text}
                  </p>
                </div>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      {/* ── 기능 네 절 ─────────────────────────────────────────── */}
      <Section
        index={0}
        id="loop"
        eyebrow="회의가 문서로 이어진다"
        title="회의 → 대화 로그 → 회의록 → 문서 갱신"
        body="대부분의 도구는 회의록에서 멈춥니다. 그 내용을 실제 산출물로 옮기는 일은 사람이 손으로 하고, 그래서 대개 생략됩니다. SeCoMe는 그 마지막 구간을 자동화합니다."
        points={[
          '회의를 끝내면 세션별 녹음이 STT를 거쳐 시간순 대화 로그가 된다',
          '대화 로그로 회의록 초안을 만들고, 본문은 그대로 편집할 수 있다',
          '회의록을 근거로 고칠 문서를 추려 전문을 다시 써서 제안한다',
          '변경 전후를 줄 단위로 비교해 반영하거나 거절한다',
        ]}
        visual={<LoopDiagram />}
      />

      <Section
        index={1}
        eyebrow="세션 단위 진행"
        title="회의를 안건으로 쪼개면 기록이 달라진다"
        body="세션마다 제목·목표·소요 시간을 미리 정하고, 회의 중에는 현재 세션과 경과 시간이 참가자 전원에게 같은 값으로 보입니다. 각자 PC 시계가 틀려도 서버 시각으로 보정합니다."
        points={[
          '계획한 시간이 트랙의 폭 — 회의 안에서 시간이 관리된다',
          '녹음이 세션 경계로 끊겨 "언제 무슨 얘기를 했는지" 찾을 수 있다',
          'AI 회의록이 통짜 녹취록이 아니라 안건 구조를 따른다',
        ]}
        visual={
          <div className="flex h-full items-center">
            <SessionTrack />
          </div>
        }
      />

      <Section
        index={2}
        eyebrow="문서 기반 AI"
        title="프로젝트 문서가 그대로 AI의 지식이 된다"
        body="의미(벡터) 검색과 키워드 검색을 함께 써서 프로젝트 문서에서 근거를 찾고, 답변에 문서 링크를 달아 줍니다. 회의 중에는 우측 패널에서 그 링크를 눌러 회의방을 떠나지 않고 읽습니다."
        points={[
          '문서가 쌓일수록 검색이 아니라 물어보면 답이 나오는 상태가 된다',
          '근거 링크가 붙어 있어 AI 말을 그대로 믿지 않고 확인할 수 있다',
          '위키링크·키워드 유사도로 엮은 지식 그래프로 문서 사이 관계를 본다',
        ]}
        visual={<GraphPulse />}
      />

      <Section
        index={3}
        eyebrow="시작부터 AI"
        title="빈 프로젝트를 AI가 채워 준다"
        body="프로젝트를 만들면 인터뷰 문답으로 맥락을 받고 — 답한 내용을 보고 다음 질문까지 추천합니다 — 그에 맞는 문서 템플릿을 추천해 고른 것들의 초안을 한꺼번에 만듭니다."
        points={[
          '"무슨 문서부터 만들지"에서 막히는 시간을 없앤다',
          '시작 시점에 문서 세트가 있어 문서 기반 AI가 곧바로 작동한다',
          '초안 생성은 몇 분 걸리지만, 창을 닫아도 완료되면 알림으로 온다',
        ]}
        visual={
          <div className="flex h-full items-center">
            <DraftStack />
          </div>
        }
      />

      {/* ── 마무리 ────────────────────────────────────────────── */}
      <section className="border-border relative overflow-hidden border-t py-24">
        <div className="landing-grid pointer-events-none absolute inset-0 opacity-40" />
        <Reveal className="relative mx-auto max-w-3xl px-6 text-center">
          <Image
            src="/logo-wordmark.png"
            alt="SeCoMe"
            width={900}
            height={301}
            className="mx-auto mb-6 h-9 w-auto"
          />
          <h2 className="text-text-primary text-2xl font-bold break-keep">
            프로젝트를 만들고 첫 회의를 열어 보세요
          </h2>
          <p className="text-text-secondary mt-4 text-sm leading-relaxed break-keep">
            회의가 끝나면 대화 로그와 회의록이 준비됩니다. 그다음 어떤 문서를 고쳐야 하는지도 함께
            알려드립니다.
          </p>
          <Link
            href="/login"
            className="bg-btn-primary text-btn-primary-text mt-8 inline-flex items-center gap-2 rounded-md px-5 py-3 text-sm font-semibold transition-transform hover:-translate-y-0.5"
          >
            시작하기 <ArrowRight size={16} />
          </Link>
        </Reveal>
      </section>
    </main>
  );
}
