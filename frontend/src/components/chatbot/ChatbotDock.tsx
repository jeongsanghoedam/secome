'use client';

import { Bot, X } from 'lucide-react';
import { useEffect } from 'react';

import { ChatbotConversation } from './ChatbotConversation';

/**
 * AI 어시스턴트 패널 — 우측 섹션으로 열리며 메인 섹션을 밀어낸다.
 * 열기 버튼은 전역 헤더(벨 옆)에 있고, 열림 상태는 레이아웃이 들고 내려준다.
 * 대화 내용은 ChatbotConversation 이 들고 있고, 프로젝트가 바뀌면(key) 통째로 리셋된다.
 */
export default function ChatbotDock({
  projectId,
  isOpen,
  onClose,
}: {
  projectId: string;
  isOpen: boolean;
  onClose: () => void;
}) {
  // ESC 로 닫는다.
  useEffect(() => {
    if (!isOpen) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose();
    };
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [isOpen, onClose]);

  return (
    // 우측 패널 — 닫힌 동안에도 마운트를 유지해 대화가 남고, inert 로 포커스·클릭을 막는다.
    // 너비를 전환(500ms)해 메인 섹션이 패널과 함께 자연스럽게 넓어지고 좁아진다.
    // 내용물은 justify-end 로 오른쪽에 고정 — 너비가 자라는 동안 왼쪽부터 드러나
    // 오른쪽에서 미끄러져 들어오는 것처럼 보인다.
    <aside
      inert={!isOpen}
      aria-hidden={!isOpen}
      className={`flex shrink-0 justify-end overflow-hidden transition-[width] duration-500 ${
        isOpen ? 'w-96' : 'w-0'
      }`}
    >
      <div className="border-border bg-bg-primary flex h-full w-96 shrink-0 flex-col border-l">
        {/* h-12 = 전역 헤더와 같은 높이 — 구분선이 한 줄로 이어진다 */}
        <div className="border-border flex h-12 shrink-0 items-center justify-between border-b px-4">
          <span className="text-h3 text-text-primary flex items-center gap-2 font-semibold">
            <Bot size={16} /> AI 어시스턴트
          </span>
          <button
            type="button"
            onClick={onClose}
            title="닫기"
            className="text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-7 w-7 items-center justify-center rounded-[var(--radius-sm)] transition-colors"
          >
            <X size={16} />
          </button>
        </div>

        <ChatbotConversation projectId={projectId} active={isOpen} />
      </div>
    </aside>
  );
}
