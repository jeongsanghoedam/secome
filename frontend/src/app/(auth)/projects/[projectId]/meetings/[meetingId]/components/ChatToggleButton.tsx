'use client';

import { MessageSquare } from 'lucide-react';

import { Tooltip } from '@/components/common';
import { useMeetingChatStore } from '@/store/useMeetingChatStore';

/**
 * 우측 하단 플로팅 메시지 토글.
 * 메시지 섹션이 열리면 역할이 패널 안의 닫기 버튼으로 넘어가므로 사라진다 —
 * 패널이 열리는 속도(300ms)와 맞춰 사라지고, 닫히면 같은 속도로 돌아온다.
 * 컨트롤바의 hover 영역(하단 128px 띠)보다 위에 오도록 z-30 을 쓴다.
 *
 * 위치는 바깥 래퍼가 잡는다 — Tooltip 루트에는 relative 가 이미 붙어 있어서
 * className 으로 absolute 를 넘겨도 같은 position 그룹끼리 CSS 출력 순서에 밀린다.
 */
export function ChatToggleButton() {
  const isOpen = useMeetingChatStore((state) => state.isOpen);
  const unreadCount = useMeetingChatStore((state) => state.unreadCount);
  const toggleOpen = useMeetingChatStore((state) => state.toggleOpen);

  return (
    <div
      inert={isOpen}
      className={`absolute right-6 bottom-6 z-30 transition-all duration-300 ${
        isOpen ? 'pointer-events-none translate-x-3 scale-95 opacity-0' : 'scale-100 opacity-100'
      }`}
    >
      <Tooltip content="메시지" position="left">
        <button
          onClick={toggleOpen}
          aria-label="메시지 열기"
          className="bg-bg-primary text-text-secondary hover:bg-bg-hover hover:text-text-primary shadow-card relative flex h-12 w-12 items-center justify-center rounded-full transition-colors"
        >
          <MessageSquare size={20} />
          {unreadCount > 0 && (
            // 12px 글자에 맞춰 원도 h-5 — 사이드바 배지와 같은 크기다
            <span className="bg-badge text-badge-text absolute -top-1 -right-1 flex h-5 min-w-5 items-center justify-center rounded-full px-1.5 text-xs font-semibold">
              {unreadCount > 99 ? '99+' : unreadCount}
            </span>
          )}
        </button>
      </Tooltip>
    </div>
  );
}
