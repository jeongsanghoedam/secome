'use client';

import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';

/**
 * 전역 헤더(ClientSidebarLayout)의 슬롯으로 자식을 올린다.
 * 페이지가 자체 헤더 줄을 만들면 전역 헤더와 두 줄이 되므로,
 * 제목·브레드크럼은 left 에, 페이지 액션 버튼은 actions 에 넣는다.
 * 알림 벨은 항상 actions 오른쪽에 고정이다.
 */
export function GlobalHeaderPortal({
  slot,
  children,
}: {
  slot: 'left' | 'actions';
  children: React.ReactNode;
}) {
  const [target, setTarget] = useState<Element | null>(null);

  // 레이아웃이 페이지보다 먼저 그려지므로 마운트 시점엔 슬롯이 DOM 에 있다.
  // 없으면 그 라우트에는 전역 헤더가 없는 것 — 아무것도 그리지 않는다.
  useEffect(() => {
    setTarget(document.getElementById(`global-header-${slot}`));
  }, [slot]);

  return target ? createPortal(children, target) : null;
}
