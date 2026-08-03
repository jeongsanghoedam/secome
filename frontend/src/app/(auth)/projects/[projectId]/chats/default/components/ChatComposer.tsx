'use client';

import { SendHorizontal } from 'lucide-react';
import { KeyboardEvent, useState } from 'react';

import { Button, toast } from '@/components/common';
import { MAX_CONTENT_LENGTH } from '@/lib/chatSocket';

/**
 * 마크다운 텍스트 작성기 (Discord 방식) — 문법을 그대로 입력하고, 렌더링은 수신 측이 한다.
 * WYSIWYG 을 쓰지 않는 이유: 직렬화 과정이 특수문자를 이스케이프해서
 * 에디터가 변환하지 못한 문법이 수신 화면에 원문 그대로 보이는 문제가 있었다.
 * 입력한 것이 곧 전송되는 것 — 변환 계층이 없으면 어긋날 것도 없다.
 */
export function ChatComposer({
  disabled,
  onSend,
}: {
  disabled: boolean;
  /** 마크다운 텍스트를 전송한다. 성공하면 true — 그때만 입력을 비운다. */
  onSend: (markdown: string) => boolean;
}) {
  const [draft, setDraft] = useState('');
  // 실제로 전송되는 길이는 trim 이후다 — 카운터도 같은 기준으로 세야 숫자가 맞는다.
  const body = draft.trim();
  const isTooLong = body.length > MAX_CONTENT_LENGTH;

  const submit = () => {
    if (!body || disabled) return;
    // 잘라내지 않는다 — 넘친 것을 보여주고 전송만 막는다 (말없이 사라지면 보낸 줄 안다).
    if (isTooLong) {
      toast.error(`메시지가 너무 깁니다 (${body.length} / ${MAX_CONTENT_LENGTH}자)`);
      return;
    }
    if (onSend(body)) setDraft('');
  };

  const handleKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      submit();
    }
  };

  return (
    // pr-16: 우하단 챗봇 플로팅 버튼과 전송 버튼이 겹치지 않게 자리를 비워 둔다
    <div className="border-border shrink-0 border-t p-3 pr-16">
      <div className="flex items-end gap-2">
        <textarea
          value={draft}
          onChange={(event) => setDraft(event.target.value)}
          onKeyDown={handleKeyDown}
          rows={2}
          disabled={disabled}
          aria-invalid={isTooLong}
          placeholder="메시지 입력 (Enter 전송 · Shift+Enter 줄바꿈 · 마크다운 지원)"
          className={`bg-bg-primary text-text-primary placeholder:text-text-muted flex-1 resize-none rounded-[var(--radius-sm)] border px-2.5 py-2 text-sm focus:outline-none disabled:opacity-50 ${
            isTooLong ? 'border-error' : 'border-border'
          }`}
        />
        <Button
          size="icon"
          onClick={submit}
          disabled={disabled || !body || isTooLong}
          title="보내기"
        >
          <SendHorizontal size={16} />
        </Button>
      </div>
      {isTooLong && (
        <p className="text-error mt-2 text-right text-xs">
          {body.length} / {MAX_CONTENT_LENGTH}자
        </p>
      )}
    </div>
  );
}
