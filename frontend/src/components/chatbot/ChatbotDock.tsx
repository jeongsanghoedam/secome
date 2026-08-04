'use client';

import { Bot, X } from 'lucide-react';
import { useState } from 'react';

import { Tooltip } from '@/components/common';

import { ChatbotConversation } from './ChatbotConversation';

/**
 * AI 어시스턴트 도크 — 우하단 플로팅 토글 + 우측으로 열리는 패널 (회의방 메시지 패널과 같은 구조).
 * 대화 내용은 ChatbotConversation 이 들고 있고, 프로젝트가 바뀌면(key) 통째로 리셋된다.
 */
export default function ChatbotDock({ projectId }: { projectId: string }) {
  const [isOpen, setIsOpen] = useState(false);

  return (
    <>
      {/* 우하단 플로팅 토글 — 패널이 열리면 역할이 패널의 닫기 버튼으로 넘어가 사라진다 */}
      <div
        inert={isOpen}
        className={`fixed right-6 bottom-6 z-30 transition-all duration-300 ${
          isOpen ? 'pointer-events-none translate-x-3 scale-95 opacity-0' : 'scale-100 opacity-100'
        }`}
      >
        <Tooltip content="AI 어시스턴트" position="left">
          <button
            type="button"
            onClick={() => setIsOpen(true)}
            aria-label="AI 어시스턴트 열기"
            className="bg-bg-primary text-text-secondary hover:bg-bg-hover hover:text-text-primary shadow-dropdown flex h-12 w-12 items-center justify-center rounded-full transition-colors"
          >
            <Bot size={20} />
          </button>
        </Tooltip>
      </div>

      {/* 우측 패널 — 오버레이가 아니라 flex 형제의 너비 전환으로 메인 섹션을 밀어내며 열린다.
          닫힌 동안에도 마운트를 유지해 대화가 남고, inert 로 포커스·클릭을 막는다. */}
      <aside
        inert={!isOpen}
        aria-hidden={!isOpen}
        className={`shrink-0 overflow-hidden transition-[width] duration-300 ${
          isOpen ? 'w-96' : 'w-0'
        }`}
      >
        <div className="border-border bg-bg-primary flex h-full w-96 flex-col border-l">
          {/* h-12 = 전역 헤더와 같은 높이 — 구분선이 한 줄로 이어진다 */}
          <div className="border-border flex h-12 shrink-0 items-center justify-between border-b px-4">
            <span className="text-h3 text-text-primary flex items-center gap-2 font-semibold">
              <Bot size={16} /> AI 어시스턴트
            </span>
            <button
              type="button"
              onClick={() => setIsOpen(false)}
              title="닫기"
              className="text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-7 w-7 items-center justify-center rounded-[var(--radius-sm)] transition-colors"
            >
              <X size={16} />
            </button>
          </div>

          <ChatbotConversation projectId={projectId} active={isOpen} />
        </div>
      </aside>
    </>
  );
}
