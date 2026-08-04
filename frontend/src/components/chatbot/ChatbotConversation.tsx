'use client';

import { Send } from 'lucide-react';
import Link from 'next/link';
import { KeyboardEvent, useEffect, useRef, useState } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';

import { Button, Loader } from '@/components/common';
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
 * AI 어시스턴트 대화 (목록 + 입력창). 프로젝트 챗봇 도크와 회의방 챗봇 탭이 함께 쓴다.
 * 백엔드 계약상 대화 맥락을 기억하지 않는 단발 질의응답이고 저장도 없다 —
 * 그래서 메시지는 컴포넌트 상태로만 남는다. 리셋은 마운트를 가진 쪽(key)이 정한다.
 */
export function ChatbotConversation({
  projectId,
  active = true,
}: {
  projectId: string;
  /** 지금 화면에 보이는지. display:none 상태에서는 스크롤을 내릴 수 없어 보일 때 다시 내린다 */
  active?: boolean;
}) {
  const [messages, setMessages] = useState<ChatbotMessage[]>([]);
  const [draft, setDraft] = useState('');
  const nextIdRef = useRef(0);
  const listRef = useRef<HTMLDivElement>(null);
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  const { mutate: ask, isPending } = useAskAssistant(projectId);

  // 화면에 드러나면 바로 입력에 포커스 — 열자마자 타이핑할 수 있게
  useEffect(() => {
    if (active) textareaRef.current?.focus();
  }, [active]);

  const question = draft.trim();
  const isTooLong = question.length > MAX_QUESTION_LENGTH;

  // 새 메시지·로딩 표시가 생기면 맨 아래로 — 짧은 대화라 스크롤 보존은 두지 않는다
  useEffect(() => {
    const list = listRef.current;
    if (list && active) list.scrollTop = list.scrollHeight;
  }, [messages, isPending, active]);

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
    <div className="flex min-h-0 flex-1 flex-col">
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
            <p
              key={message.id}
              className="bg-error/10 text-error mb-3 rounded-lg px-3 py-2 text-xs"
            >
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
            ref={textareaRef}
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            onKeyDown={handleKeyDown}
            rows={2}
            aria-invalid={isTooLong}
            placeholder="프로젝트에 대해 물어보세요"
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
  );
}
