'use client';

import { Bot, Send, X } from 'lucide-react';
import Link from 'next/link';
import { KeyboardEvent, useEffect, useRef, useState } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';

import { Button, Loader, Tooltip } from '@/components/common';
import { assistantErrorMessage, MAX_QUESTION_LENGTH, useAskAssistant } from '@/hooks/useAssistant';

interface ChatbotMessage {
  id: number;
  role: 'user' | 'assistant' | 'error';
  content: string;
}

/** 어시스턴트 답변 속 문서 출처는 `projects/...` 상대 경로로 온다 — 앱 경로로 바로잡아 연다. */
function AnswerLink({ href, children }: { href?: string; children?: React.ReactNode }) {
  const normalized = href?.startsWith('projects/') ? `/${href}` : href;
  if (normalized?.startsWith('/')) {
    return <Link href={normalized}>{children}</Link>;
  }
  return (
    <a href={normalized} target="_blank" rel="noreferrer">
      {children}
    </a>
  );
}

/**
 * AI 어시스턴트 도크 — 우하단 플로팅 토글 + 우측으로 열리는 패널 (회의방 메시지 패널과 같은 구조).
 * 백엔드 계약상 대화 맥락을 기억하지 않는 단발 질의응답이고 저장도 없다 —
 * 그래서 메시지는 컴포넌트 상태로만 두고, 프로젝트가 바뀌면(key) 통째로 리셋된다.
 */
export default function ChatbotDock({ projectId }: { projectId: string }) {
  const [isOpen, setIsOpen] = useState(false);
  const [messages, setMessages] = useState<ChatbotMessage[]>([]);
  const [draft, setDraft] = useState('');
  const nextIdRef = useRef(0);
  const listRef = useRef<HTMLDivElement>(null);

  const { mutate: ask, isPending } = useAskAssistant(projectId);

  const question = draft.trim();
  const isTooLong = question.length > MAX_QUESTION_LENGTH;

  // 새 메시지·로딩 표시가 생기면 맨 아래로 — 짧은 대화라 스크롤 보존은 두지 않는다
  useEffect(() => {
    const list = listRef.current;
    if (list && isOpen) list.scrollTop = list.scrollHeight;
  }, [messages, isPending, isOpen]);

  const append = (role: ChatbotMessage['role'], content: string) => {
    nextIdRef.current += 1;
    const id = nextIdRef.current;
    setMessages((prev) => [...prev, { id, role, content }]);
  };

  const submit = () => {
    if (!question || isTooLong || isPending) return;
    append('user', question);
    setDraft('');
    ask(question, {
      onSuccess: (answer) => append('assistant', answer),
      // 실패는 토스트가 아니라 대화 흐름 안에 남긴다 — 어떤 질문이 실패했는지 문맥이 보인다
      onError: (error) => append('error', assistantErrorMessage(error)),
    });
  };

  const handleKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      submit();
    }
  };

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

          <div ref={listRef} className="flex-1 overflow-y-auto p-4">
            {messages.length === 0 && !isPending && (
              <p className="text-text-secondary py-6 text-center text-xs leading-relaxed">
                프로젝트 문서를 근거로 질문에 답해요.
                <br />
                대화 맥락은 기억하지 않아요 — 질문 하나에 답 하나예요.
              </p>
            )}

            {messages.map((message) =>
              message.role === 'user' ? (
                <div key={message.id} className="mb-3 flex justify-end">
                  <p className="bg-bg-tertiary text-text-primary max-w-[85%] rounded-lg px-3 py-2 text-sm break-words whitespace-pre-wrap">
                    {message.content}
                  </p>
                </div>
              ) : message.role === 'assistant' ? (
                <div
                  key={message.id}
                  className="chat-markdown text-text-primary mb-3 text-sm leading-relaxed break-words"
                >
                  <ReactMarkdown remarkPlugins={[remarkGfm]} components={{ a: AnswerLink }}>
                    {message.content}
                  </ReactMarkdown>
                </div>
              ) : (
                <p key={message.id} className="bg-error/10 text-error mb-3 rounded-lg px-3 py-2 text-xs">
                  {message.content}
                </p>
              ),
            )}

            {isPending && (
              <div className="text-text-secondary flex items-center gap-2 text-xs">
                <Loader size={14} /> 답변을 찾고 있어요 — 최대 30초 걸릴 수 있어요...
              </div>
            )}
          </div>

          <div className="border-border shrink-0 border-t p-3">
            <div className="flex items-end gap-2">
              {/* 잘라내지 않는다 — 넘친 것을 보여주고 전송만 막는다 */}
              <textarea
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                onKeyDown={handleKeyDown}
                rows={2}
                aria-invalid={isTooLong}
                placeholder="프로젝트에 대해 물어보세요 (Enter 전송)"
                className={`bg-bg-primary text-text-primary placeholder:text-text-muted flex-1 resize-none rounded-[var(--radius-sm)] border px-2.5 py-2 text-sm focus:outline-none ${
                  isTooLong ? 'border-error' : 'border-border'
                }`}
              />
              <Button
                size="icon"
                onClick={submit}
                disabled={!question || isTooLong || isPending}
                title="질문하기"
              >
                <Send size={16} />
              </Button>
            </div>
            {isTooLong && (
              <p className="text-error mt-2 text-right text-xs">
                {question.length} / {MAX_QUESTION_LENGTH}자
              </p>
            )}
          </div>
        </div>
      </aside>
    </>
  );
}
