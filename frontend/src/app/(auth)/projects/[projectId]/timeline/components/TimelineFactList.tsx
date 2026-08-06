'use client';

import { type LucideIcon } from 'lucide-react';
import Link from 'next/link';
import { ReactNode, useState } from 'react';

/**
 * 한 갈래에서 먼저 보여 주는 항목 수.
 * 서버가 중요한 순서로 정렬해서 주므로 앞의 몇 건이 곧 요약이다 — 12건을 다 펼쳐 놓으면
 * 상세 패널이 스크롤 벽이 된다. 상세는 목록 카드와 달리 자기 공간이 있어 3건에서 5건으로 늘렸다.
 */
const VISIBLE_FACTS = 5;

/**
 * 근거 링크의 생김새.
 *
 * 글자색까지 바꾸지는 않는다 — 밑줄을 muted(장식 전용 토큰)로 깔아 "누를 수 있다"만
 * 알리고, hover 에서 진해지며 겨냥한 줄이 또렷해진다. 상세 패널 안에 근거 링크가 두 종류
 * (문서 변경 줄·회의록)인데 둘 다 이 컴포넌트를 거치므로 생김새는 여기서 한 번만 정한다.
 */
const FACT_LINK_CLASS =
  'decoration-text-muted hover:decoration-text-primary underline underline-offset-2 transition-colors';

export interface TimelineFact {
  /** 한 줄의 본문 — 결정문·문서 제목·미결 안건 */
  primary: string;
  /** 있으면 본문이 근거로 가는 링크가 된다. 근거를 못 찾은 줄은 없이 와서 평문으로 남는다 */
  href?: string;
  /** 본문 **아래 줄**에 놓이는 근거·요약. 좁은 화면에서도 숨기지 않는다 */
  secondary?: string;
  /** 행 왼쪽 표식(채점 아이콘 등) */
  marker?: ReactNode;
  /** 색 말고 글자로도 구분해야 하는 상태 — '언급 없음', '가능성 낮음' */
  tag?: string;
  /** 본문을 한 단 흐리게 — 확신이 낮거나 판정할 수 없는 항목 */
  dim?: boolean;
}

/**
 * 상세 패널 안의 갈래 하나(결정·문서 변경·미결…).
 *
 * 갈래끼리는 **위쪽 구분선**으로 가른다. 예전에는 gap 만으로 나뉘어 있어 여섯 갈래가
 * 한 덩어리 벽으로 읽혔다 — 어디서 어디까지가 한 갈래인지 선이 말해 준다. 표면을 한 단
 * 올리는 대신 선을 쓰는 이유는 "정지 표면에 테두리와 그림자를 동시에 얹지 않는다"와
 * 같은 이유다: 구분 수단은 한 번에 하나면 충분하다.
 *
 * 항목이 없는 갈래는 아예 그리지 않는다(0건짜리 제목이 자리를 먹지 않게).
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
    // 첫 갈래 위에는 선을 두지 않는다 — 패널 헤더의 구분선과 겹쳐 두 줄로 보인다
    <section className="border-border border-t py-4 first:border-t-0 first:pt-0 last:pb-0">
      <h3 className="text-text-secondary mb-2 flex items-center gap-1.5 text-xs font-medium">
        <Icon size={12} className="shrink-0" aria-hidden />
        {title}
        <span className="tabular-nums">{facts.length}</span>
      </h3>
      <ul className="flex flex-col gap-2.5">
        {/* 항목에 ID 가 없다(계약) — 순서가 곧 정체성이라 index 를 키로 쓴다 */}
        {shown.map((fact, index) => {
          // 링크든 평문이든 줄의 생김새는 같아야 한다 — 근거가 있는 줄에만 밑줄이 더해진다
          const primary = `text-sm break-keep ${fact.dim ? 'text-text-secondary' : 'text-text-primary'}`;

          return (
            <li key={index} className="flex min-w-0 gap-1.5">
              {/* 표식은 첫 줄 글자의 광학 중심에 맞춘다 — 두 줄로 늘어나도 위에 남는다 */}
              {fact.marker && <span className="mt-1 flex shrink-0 items-center">{fact.marker}</span>}
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-baseline gap-x-1.5">
                  {fact.href ? (
                    <Link href={fact.href} className={`${primary} ${FACT_LINK_CLASS}`}>
                      {fact.primary}
                    </Link>
                  ) : (
                    <span className={primary}>{fact.primary}</span>
                  )}
                  {fact.tag && (
                    <span className="text-text-secondary shrink-0 text-xs">({fact.tag})</span>
                  )}
                </div>
                {/* 근거는 본문과 **줄을 나눈다.** 같은 줄에 이어 붙이면 둘이 뭉쳐 보이고,
                    좁은 화면에서 숨기면 이 기능의 핵심인 "왜"가 사라진다 */}
                {fact.secondary && (
                  <p className="text-text-secondary mt-0.5 text-xs break-keep">{fact.secondary}</p>
                )}
              </div>
            </li>
          );
        })}
      </ul>
      {facts.length > VISIBLE_FACTS && (
        <button
          type="button"
          onClick={() => setShowAll((prev) => !prev)}
          className="text-text-secondary hover:text-text-primary mt-2 self-start text-xs transition-colors"
        >
          {showAll ? '접기' : `외 ${hidden}건 더 보기`}
        </button>
      )}
    </section>
  );
}
