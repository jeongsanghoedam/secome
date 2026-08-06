'use client';

import { ChevronRight, type LucideIcon } from 'lucide-react';
import Link from 'next/link';
import { ReactNode } from 'react';

/**
 * 대시보드의 섹션 하나 — 아이콘+제목 + (선택) 전체 보기 링크 + 로딩 스켈레톤/빈 상태.
 * 카드를 쓰지 않는다: 제목과 행 구분선만으로 구역을 나눈다(플랫).
 */
export function DashboardSection({
  title,
  icon: Icon,
  iconColor = 'text-text-secondary',
  href,
  isLoading,
  isEmpty,
  emptyText,
  emptyAction,
  children,
}: {
  title: string;
  /** 사이드바와 같은 엔티티 아이콘 — 섹션이 어느 기능과 이어지는지 알린다 */
  icon?: LucideIcon;
  iconColor?: string;
  /** 있으면 제목 오른쪽에 '전체 보기' 링크를 붙인다 */
  href?: string;
  isLoading?: boolean;
  isEmpty?: boolean;
  emptyText: string;
  /** 빈 상태에서 바로 할 수 있는 행동(예: 회의 만들기 버튼) */
  emptyAction?: ReactNode;
  children: ReactNode;
}) {
  return (
    // 연한 테두리 카드로 섹션 경계를 만든다 — 구분 수단은 테두리 하나뿐(그림자 없음)
    <section className="border-border flex flex-col rounded-xl border p-5">
      <div className="mb-2 flex items-baseline justify-between gap-2">
        <h2 className="text-text-primary text-h3 flex items-center gap-2 font-semibold">
          {Icon && <Icon size={16} className={iconColor} />}
          {title}
        </h2>
        {href && (
          <Link
            href={href}
            className="text-text-secondary hover:text-text-primary flex shrink-0 items-center text-xs transition-colors"
          >
            전체 보기 <ChevronRight size={12} />
          </Link>
        )}
      </div>

      {isLoading ? (
        <div className="flex flex-col">
          {/* 도착 후 나타날 행 자리를 미리 잡아 둔다 — 뒤늦게 끼어들면 화면이 덜컹인다 */}
          {[0, 1, 2].map((row) => (
            <div
              key={row}
              className="border-border flex flex-col gap-1.5 border-b px-2 py-3 last:border-b-0"
            >
              <div className="bg-bg-active h-3.5 w-1/2 animate-pulse rounded" />
              <div className="bg-bg-active h-2.5 w-1/3 animate-pulse rounded" />
            </div>
          ))}
        </div>
      ) : isEmpty ? (
        <div className="flex flex-col items-start gap-3 py-6">
          {/* break-keep: 한글은 기본값(word-break: normal)에서 음절 단위로 끊겨
              "AI 회의 / 록을" 처럼 낱말 중간에서 줄이 넘어간다. 띄어쓰기에서만 끊는다 */}
          <p className="text-text-muted text-sm break-keep">{emptyText}</p>
          {emptyAction}
        </div>
      ) : (
        children
      )}
    </section>
  );
}

/** 섹션 안의 행 하나. 누르면 이동한다 — 회의록 목록 페이지와 같은 행 스타일. */
export function DashboardRow({
  title,
  meta,
  leading,
  badge,
  right,
  description,
  href,
}: {
  title: string;
  meta: string;
  /** 제목 왼쪽 표식(카테고리 색 도트, 아이콘) */
  leading?: ReactNode;
  /** 제목 오른쪽 상태 배지(곧 시작·진행 중) */
  badge?: ReactNode;
  /** 오른쪽 끝 보조 정보(참가자 수 등) */
  right?: ReactNode;
  /** 제목 아래 미리보기 텍스트(회의록 본문 등) — 두 줄에서 자른다 */
  description?: string;
  href: string;
}) {
  return (
    <Link
      href={href}
      // 카드 바닥 테두리와 겹치지 않게 마지막 행의 구분선은 지운다
      className="hover:bg-msg-hover border-border flex w-full items-center justify-between gap-4 border-b px-2 py-3 last:border-b-0"
    >
      <div className="min-w-0">
        <div className="flex min-w-0 items-center gap-2">
          {leading}
          <p className="text-text-primary truncate text-sm font-medium">{title}</p>
          {badge}
        </div>
        <p className="text-text-secondary mt-0.5 text-xs">{meta}</p>
        {description && (
          <p className="text-text-secondary mt-1 line-clamp-2 text-xs leading-relaxed break-keep">
            {description}
          </p>
        )}
      </div>
      {right && (
        <span className="text-text-secondary flex shrink-0 items-center gap-1 text-xs">
          {right}
        </span>
      )}
    </Link>
  );
}
