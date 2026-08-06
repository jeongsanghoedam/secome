'use client';

import { useEffect, useRef, useState, type ReactNode } from 'react';

/**
 * 스크롤로 들어오면 한 번 떠오른다.
 *
 * 한 번 보이면 관찰을 끊는다 — 오르내릴 때마다 다시 튀어오르면 읽는 데 방해가 된다.
 * 관찰 전에는 opacity-0 이라, 스크롤 아래쪽 내용이 미리 보이지 않는다.
 */
export function Reveal({
  children,
  delay = 0,
  className = '',
}: {
  children: ReactNode;
  /** 같은 줄의 카드들을 순서대로 등장시킬 때 쓴다(ms) */
  delay?: number;
  className?: string;
}) {
  const ref = useRef<HTMLDivElement>(null);
  const [shown, setShown] = useState(false);

  useEffect(() => {
    const element = ref.current;
    if (!element) return;

    const observer = new IntersectionObserver(
      (entries) => {
        if (!entries[0]?.isIntersecting) return;
        setShown(true);
        observer.disconnect();
      },
      // 아래쪽에서 조금 올라온 뒤에 시작한다 — 화면 끝에서 시작하면 등장을 놓친다
      { threshold: 0.15, rootMargin: '0px 0px -8% 0px' },
    );
    observer.observe(element);
    return () => observer.disconnect();
  }, []);

  return (
    <div
      ref={ref}
      style={{ animationDelay: `${delay}ms` }}
      className={`${shown ? 'animate-landing-rise' : 'opacity-0'} ${className}`}
    >
      {children}
    </div>
  );
}
