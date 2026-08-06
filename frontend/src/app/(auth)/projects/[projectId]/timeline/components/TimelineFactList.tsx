'use client';

import { type LucideIcon } from 'lucide-react';
import Link from 'next/link';
import { ReactNode, useState } from 'react';

/**
 * 접힌 상태에서 보여 주는 항목 수.
 * 서버가 중요한 순서로 정렬해서 주므로 앞의 몇 건이 곧 요약이다 — 12건을 다 펼쳐 놓으면
 * 훑는 뷰가 읽는 글이 된다.
 */
const VISIBLE_FACTS = 3;

/**
 * 근거 링크의 생김새.
 *
 * 훑는 뷰라 글자색까지 바꾸지는 않는다 — 밑줄을 muted(장식 전용 토큰)로 깔아 "누를 수 있다"만
 * 알리고, hover 에서 진해지며 겨냥한 줄이 또렷해진다. 카드 안에 근거 링크가 두 종류
 * (문서 변경 줄·회의록)라 생김새는 여기서 한 번만 정한다.
 */
export const FACT_LINK_CLASS =
  'decoration-text-muted hover:decoration-text-primary underline underline-offset-2 transition-colors';

export interface TimelineFact {
  /** 한 줄의 본문 — 결정문·문서 제목·미결 안건 */
  primary: string;
  /** 있으면 본문이 근거로 가는 링크가 된다. 근거를 못 찾은 줄은 없이 와서 평문으로 남는다 */
  href?: string;
  /** 같은 줄 뒤에 붙는 근거·요약. 좁은 화면에서는 접힌다 */
  secondary?: string;
  /** 행 왼쪽 표식(채점 아이콘 등) */
  marker?: ReactNode;
  /** 색 말고 글자로도 구분해야 하는 상태 — '언급 없음', '가능성 낮음' */
  tag?: string;
  /** 본문을 한 단 흐리게 — 확신이 낮거나 판정할 수 없는 항목 */
  dim?: boolean;
}

/**
 * 연혁 구간 안의 갈래 하나(결정·문서 변경·미결…).
 * **항목마다 정확히 한 줄**이고, 넘치는 것은 '외 N건'으로 접는다.
 */
export function TimelineFactList({
  title,
  icon: Icon,
  facts,
}: {
  title: string;
  icon: LucideIcon;
  facts: TimelineFact[];
}) {
  const [showAll, setShowAll] = useState(false);

  if (facts.length === 0) return null;

  const shown = showAll ? facts : facts.slice(0, VISIBLE_FACTS);
  const hidden = facts.length - shown.length;

  return (
    <section>
      <h3 className="text-text-secondary mb-0.5 flex items-center gap-1.5 text-xs font-medium">
        <Icon size={12} className="shrink-0" />
        {title}
        <span className="tabular-nums">{facts.length}</span>
      </h3>
      <ul className="flex flex-col">
        {/* 항목에 ID 가 없다(계약) — 순서가 곧 정체성이라 index 를 키로 쓴다 */}
        {shown.map((fact, index) => {
          // 링크든 평문이든 줄의 생김새는 같아야 한다 — 근거가 있는 줄에만 밑줄이 더해진다
          const primary = `truncate text-sm ${fact.dim ? 'text-text-secondary' : 'text-text-primary'}`;

          return (
            <li key={index} className="flex min-w-0 items-center gap-1.5 py-0.5">
              {fact.marker}
              {fact.href ? (
                <Link
                  href={fact.href}
                  title={fact.primary}
                  className={`${primary} ${FACT_LINK_CLASS}`}
                >
                  {fact.primary}
                </Link>
              ) : (
                <span title={fact.primary} className={primary}>
                  {fact.primary}
                </span>
              )}
              {fact.tag && (
                <span className="text-text-secondary shrink-0 text-xs">({fact.tag})</span>
              )}
              {fact.secondary && (
                // 근거는 좁은 화면에서 먼저 버린다 — 한 줄 규칙을 지키려면 무언가는 빠져야 한다
                <span
                  title={fact.secondary}
                  className="text-text-secondary hidden truncate text-xs sm:block"
                >
                  · {fact.secondary}
                </span>
              )}
            </li>
          );
        })}
      </ul>
      {facts.length > VISIBLE_FACTS && (
        <button
          type="button"
          onClick={() => setShowAll((prev) => !prev)}
          className="text-text-secondary hover:text-text-primary mt-0.5 self-start text-xs transition-colors"
        >
          {showAll ? '접기' : `외 ${hidden}건`}
        </button>
      )}
    </section>
  );
}
