'use client';

import { Send, X } from 'lucide-react';
import { KeyboardEvent, useEffect, useRef, useState } from 'react';

import { Button, toast } from '@/components/common';
import { SendResult } from '@/hooks/useMeetingChat';
import { useMemberNames } from '@/hooks/useMemberNames';
import { MAX_BODY_LENGTH } from '@/lib/meetingChatProtocol';
import { MeetingChatEntry, useMeetingChatStore } from '@/store/useMeetingChatStore';

const timeFormat = new Intl.DateTimeFormat('ko-KR', { hour: '2-digit', minute: '2-digit' });

/** 같은 사람이 5분 안에 이어 보낸 메시지는 이름·시각을 다시 쓰지 않는다. */
const GROUP_WINDOW_MS = 5 * 60 * 1000;

function showsAuthor(entry: MeetingChatEntry, previous: MeetingChatEntry | undefined): boolean {
  if (entry.kind !== 'chat') return false;
  if (!previous || previous.kind !== 'chat') return true;
  return previous.senderId !== entry.senderId || entry.sentAt - previous.sentAt > GROUP_WINDOW_MS;
}

export function ChatPanel({
  isOpen,
  projectId,
  localIdentity,
  canChat,
  isSyncing,
  onSend,
  onClose,
}: {
  isOpen: boolean;
  projectId: string;
  localIdentity: string | null;
  canChat: boolean;
  isSyncing: boolean;
  onSend: (body: string) => Promise<SendResult>;
  onClose: () => void;
}) {
  const entries = useMeetingChatStore((state) => state.entries);
  const [draft, setDraft] = useState('');
  const listRef = useRef<HTMLDivElement>(null);
  // 위로 올려 과거 대화를 보는 중이면 새 메시지가 와도 끌어내리지 않는다
  const stickToBottomRef = useRef(true);

  const displayName = useMemberNames(projectId);
  const { data: members = [] } = useProjectMembers(projectId);
  const nameById = useMemo(() => {
    const map = new Map<string, string>();
    for (const member of members) {
      map.set(String(member.memberId), member.name ?? member.email ?? '이름 없음');
    }
    return map;
  }, [members]);

  // 실제로 전송되는 길이는 trim 이후다 — 카운터도 같은 기준으로 세야 숫자가 맞는다.
  const bodyLength = draft.trim().length;
  const isTooLong = bodyLength > MAX_BODY_LENGTH;

  useEffect(() => {
    const list = listRef.current;
    if (list && stickToBottomRef.current) list.scrollTop = list.scrollHeight;
  }, [entries]);

  const handleScroll = () => {
    const list = listRef.current;
    if (!list) return;
    stickToBottomRef.current = list.scrollHeight - list.scrollTop - list.clientHeight < 40;
  };

  const submit = async () => {
    const body = draft.trim();
    if (!body) return;
    // 넘긴 채로 보내면 수신 측 스키마(body.max)가 조용히 버려 상대에게만 안 보인다.
    if (body.length > MAX_BODY_LENGTH) {
      toast.error(`메시지가 너무 깁니다 (${body.length} / ${MAX_BODY_LENGTH}자)`);
      return;
    }
    const result = await onSend(body);
    // throttled 는 사용자가 다시 누르면 되므로 입력을 지우지 않는다
    if (result === 'sent') setDraft('');
    if (result === 'failed') toast.error('메시지를 보내지 못했습니다.');
  };

  const handleKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      void submit();
    }
  };

  return (
    // 사이드바처럼 메인 섹션을 밀어내며 열린다 — 오버레이가 아니라 flex 형제의 너비를 전환한다.
    // 닫힌 동안에도 마운트를 유지해 스크롤 위치를 보존하고, inert 로 포커스·클릭을 막는다.
    <aside
      inert={!isOpen}
      aria-hidden={!isOpen}
      className={`shrink-0 overflow-hidden transition-[width] duration-300 ${isOpen ? 'w-80' : 'w-0'}`}
    >
      <div className="bg-bg-secondary border-border flex h-full w-80 flex-col border-l">
        {/* h-16 = 회의 헤더와 같은 높이 — 두 구분선이 한 줄로 이어진다 */}
        <div className="border-border flex h-16 shrink-0 items-center justify-between border-b px-4">
          <span className="text-text-primary text-[15px] font-semibold">메시지</span>
          <button
            onClick={onClose}
            title="메시지 닫기"
            className="text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-7 w-7 items-center justify-center rounded-[var(--radius-sm)] transition-colors"
          >
            <X size={16} />
          </button>
        </div>

        <div ref={listRef} onScroll={handleScroll} className="flex-1 overflow-y-auto py-2">
          {isSyncing && (
            <p className="text-text-muted px-4 py-1 text-center text-[11px]">
              이전 대화를 불러오는 중...
            </p>
          )}

          {entries.length === 0 && !isSyncing && (
            <p className="text-text-muted px-4 py-6 text-center text-xs">
              회의 중 주고받은 메시지가 여기에 표시됩니다.
            </p>
          )}

          {entries.map((entry, index) => {
            if (entry.kind === 'system') {
              return (
                <p key={entry.id} className="text-text-muted px-4 py-1 text-center text-[11px]">
                  {displayName(entry.actorId)}님이{' '}
                  {entry.action === 'join' ? '입장했습니다' : '퇴장했습니다'}
                </p>
              );
            }

            const withAuthor = showsAuthor(entry, entries[index - 1]);
            return (
              <div key={entry.id} className={`hover:bg-msg-hover px-4 ${withAuthor ? 'pt-2' : ''}`}>
                {withAuthor && (
                  <div className="flex items-baseline gap-2">
                    <span className="text-text-primary text-[13px] font-semibold">
                      {displayName(entry.senderId)}
                      {entry.senderId === localIdentity && ' (나)'}
                    </span>
                    <span className="text-text-muted text-[11px]">
                      {timeFormat.format(entry.sentAt)}
                    </span>
                  </div>
                )}
                <p className="text-text-primary text-[13px] leading-relaxed break-words whitespace-pre-wrap">
                  {entry.body}
                </p>
              </div>
            );
          })}
        </div>

        <div className="border-border shrink-0 border-t p-3">
          <div className="flex items-end gap-2">
            {/* 잘라내지 않는다 — 말없이 사라지면 보낸 줄 안다. 넘친 걸 보여주고 전송만 막는다. */}
            <textarea
              value={draft}
              onChange={(event) => setDraft(event.target.value)}
              onKeyDown={handleKeyDown}
              rows={2}
              disabled={!canChat}
              aria-invalid={isTooLong}
              placeholder={canChat ? '메시지 입력 (Enter 전송)' : '메시지를 보낼 수 없습니다'}
              className={`bg-bg-primary text-text-primary placeholder:text-text-muted flex-1 resize-none rounded-[var(--radius-sm)] border px-2.5 py-2 text-[13px] focus:outline-none disabled:opacity-50 ${
                isTooLong ? 'border-error' : 'border-border'
              }`}
            />
            <Button
              size="icon"
              onClick={() => void submit()}
              disabled={!canChat || !bodyLength || isTooLong}
              title="보내기"
            >
              <Send size={16} />
            </Button>
          </div>
          {isTooLong && (
            <p className="text-error mt-2 text-right text-[11px]">
              {bodyLength} / {MAX_BODY_LENGTH}자
            </p>
          )}
          {!canChat && (
            <p className="text-text-muted mt-2 text-[11px]">
              이 회의 토큰에는 메시지 전송 권한이 없습니다.
            </p>
          )}
        </div>
      </div>
    </aside>
  );
}
