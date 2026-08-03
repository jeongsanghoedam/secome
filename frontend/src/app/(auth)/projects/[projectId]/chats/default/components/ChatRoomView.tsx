'use client';

import { MessageCircle } from 'lucide-react';
import { Fragment, useLayoutEffect, useMemo, useRef } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';

import { Loader } from '@/components/common';
import { useChatRoom } from '@/hooks/useChatRoom';
import type { ChatRoomSummary } from '@/hooks/useChatRooms';
import { getMemberIdFromToken } from '@/hooks/useMember';
import type { ChatMessage } from '@/store/useChatStore';

import { ChatComposer } from './ChatComposer';

const timeFormat = new Intl.DateTimeFormat('ko-KR', { hour: '2-digit', minute: '2-digit' });

/** 같은 사람이 5분 안에 이어 보낸 메시지는 이름·시각을 다시 쓰지 않는다. */
const GROUP_WINDOW_MS = 5 * 60 * 1000;

export function ChatRoomView({
  room,
  projectName,
}: {
  room: ChatRoomSummary;
  projectName?: string;
}) {
  const {
    messages,
    connection,
    initialLoaded,
    isLoadingOlder,
    reachedStart,
    dividerAfterId,
    loadOlder,
    send,
  } = useChatRoom(room);
  const myId = useMemo(() => getMemberIdFromToken(), []);

  const listRef = useRef<HTMLDivElement>(null);
  const dividerRef = useRef<HTMLDivElement>(null);
  // 위로 올려 과거 대화를 보는 중이면 새 메시지가 와도 끌어내리지 않는다
  const stickToBottomRef = useRef(true);
  const positionedRef = useRef(false);
  const prevFirstIdRef = useRef<number | null>(null);
  const prevHeightRef = useRef(0);

  // 첫 안 읽은 메시지 — 이 앞에 "여기까지 읽음" 구분선을 그린다.
  const firstUnreadId = useMemo(() => {
    if (dividerAfterId === null) return null;
    return messages.find((m) => m.messageId > dividerAfterId)?.messageId ?? null;
  }, [messages, dividerAfterId]);

  // 초기 위치 잡기(한 번만): 구분선이 있으면 거기로, 없으면 맨 아래로.
  useLayoutEffect(() => {
    if (!initialLoaded || positionedRef.current) return;
    const list = listRef.current;
    if (!list) return;
    positionedRef.current = true;

    if (dividerRef.current) {
      dividerRef.current.scrollIntoView({ block: 'center' });
    } else {
      list.scrollTop = list.scrollHeight;
    }
    stickToBottomRef.current = list.scrollHeight - list.scrollTop - list.clientHeight < 40;
    prevFirstIdRef.current = messages[0]?.messageId ?? null;
    prevHeightRef.current = list.scrollHeight;
  }, [initialLoaded, messages]);

  // 메시지 변경 시 스크롤 처리: 위로 페이지가 붙었으면 보던 위치를 유지하고,
  // 바닥에 붙어 있었으면 새 메시지를 따라 내려간다.
  useLayoutEffect(() => {
    const list = listRef.current;
    if (!list || !positionedRef.current) return;

    const firstId = messages[0]?.messageId ?? null;
    const prepended =
      prevFirstIdRef.current !== null && firstId !== null && firstId < prevFirstIdRef.current;
    if (prepended) {
      list.scrollTop += list.scrollHeight - prevHeightRef.current;
    } else if (stickToBottomRef.current) {
      list.scrollTop = list.scrollHeight;
    }
    prevFirstIdRef.current = firstId;
    prevHeightRef.current = list.scrollHeight;
  }, [messages]);

  const handleScroll = () => {
    const list = listRef.current;
    if (!list) return;
    stickToBottomRef.current = list.scrollHeight - list.scrollTop - list.clientHeight < 40;
    if (list.scrollTop < 200 && initialLoaded && !isLoadingOlder && !reachedStart) {
      void loadOlder();
    }
  };

  // 작성자 표시 여부를 미리 계산한다. 구분선 바로 다음 메시지는 항상 작성자를 다시 보여준다.
  const rendered = useMemo(() => {
    let prev: ChatMessage | null = null;
    return messages.map((message) => {
      const showAuthor =
        !prev ||
        prev.senderId !== message.senderId ||
        new Date(message.sentAt).getTime() - new Date(prev.sentAt).getTime() > GROUP_WINDOW_MS ||
        message.messageId === firstUnreadId;
      prev = message;
      return { message, showAuthor };
    });
  }, [messages, firstUnreadId]);

  return (
    <div className="bg-bg-primary flex h-full flex-col">
      {/* 문서 탐색기와 동일한 h-14 헤더 바 */}
      <div className="border-border flex h-14 shrink-0 items-center justify-between gap-4 border-b px-6">
        <div className="flex items-center gap-2">
          <MessageCircle size={18} className="text-text-secondary" />
          <h1 className="text-h3 font-semibold">
            {projectName ? `${projectName} 채팅` : '채팅'}
          </h1>
        </div>
        {connection !== 'connected' && (
          <span className="text-text-secondary flex items-center gap-1.5 text-xs">
            <Loader size={12} /> 다시 연결하는 중...
          </span>
        )}
      </div>

      {!initialLoaded ? (
        <div className="flex flex-1 items-center justify-center">
          <Loader label="메시지를 불러오는 중..." />
        </div>
      ) : (
        <div ref={listRef} onScroll={handleScroll} className="flex-1 overflow-y-auto py-2">
          {isLoadingOlder && (
            <p className="text-text-muted px-6 py-1 text-center text-xs">
              이전 대화를 불러오는 중...
            </p>
          )}

          {messages.length === 0 && (
            <p className="text-text-muted px-6 py-6 text-center text-xs">
              아직 메시지가 없습니다. 첫 메시지를 보내보세요.
            </p>
          )}

          {rendered.map(({ message, showAuthor }) => (
            <Fragment key={message.messageId}>
              {message.messageId === firstUnreadId && (
                <div ref={dividerRef} className="flex items-center gap-3 px-6 py-2">
                  <span className="bg-badge h-px flex-1 opacity-40" />
                  <span className="text-badge text-xs font-medium">여기까지 읽음</span>
                  <span className="bg-badge h-px flex-1 opacity-40" />
                </div>
              )}
              <div className={`hover:bg-msg-hover px-6 ${showAuthor ? 'pt-2' : ''}`}>
                {showAuthor && (
                  <div className="flex items-baseline gap-2">
                    <span className="text-text-primary text-sm font-semibold">
                      {message.senderName}
                      {message.senderId === myId && ' (나)'}
                    </span>
                    <span className="text-text-muted text-xs">
                      {timeFormat.format(new Date(message.sentAt))}
                    </span>
                  </div>
                )}
                <div className="chat-markdown text-text-primary text-sm leading-relaxed break-words">
                  <ReactMarkdown remarkPlugins={[remarkGfm]}>{message.content}</ReactMarkdown>
                </div>
              </div>
            </Fragment>
          ))}
        </div>
      )}

      <ChatComposer disabled={connection !== 'connected' || !initialLoaded} onSend={send} />
    </div>
  );
}
