'use client';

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
const dateFormat = new Intl.DateTimeFormat('ko-KR', { dateStyle: 'long' });

/** 같은 사람이 5분 안에 이어 보낸 메시지는 이름·시각을 다시 쓰지 않는다. */
const GROUP_WINDOW_MS = 5 * 60 * 1000;

export function ChatRoomView({ room }: { room: ChatRoomSummary }) {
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

  // 작성자 표시·날짜 구분선을 미리 계산한다. 날짜가 바뀌거나 읽음 구분선 다음이면 작성자를 다시 보여준다.
  const rendered = useMemo(() => {
    let prev: ChatMessage | null = null;
    return messages.map((message) => {
      const sentAt = new Date(message.sentAt);
      const isNewDay = !prev || new Date(prev.sentAt).toDateString() !== sentAt.toDateString();
      const showAuthor =
        isNewDay ||
        !prev ||
        prev.senderId !== message.senderId ||
        sentAt.getTime() - new Date(prev.sentAt).getTime() > GROUP_WINDOW_MS ||
        message.messageId === firstUnreadId;
      prev = message;
      return { message, showAuthor, dateLabel: isNewDay ? dateFormat.format(sentAt) : null };
    });
  }, [messages, firstUnreadId]);

  return (
    <div className="bg-bg-primary flex h-full flex-col">
      {/* 제목은 전역 헤더(ClientSidebarLayout)가 맡는다 — 헤더 두 줄 방지 */}
      {connection !== 'connected' && (
        <div className="bg-bg-tertiary text-text-secondary flex shrink-0 items-center justify-center gap-1.5 py-1 text-xs">
          <Loader size={12} /> 다시 연결하는 중...
        </div>
      )}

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

          {rendered.map(({ message, showAuthor, dateLabel }) => (
            <Fragment key={message.messageId}>
              {dateLabel && (
                <div className="text-text-secondary flex items-center gap-3 px-6 py-2 text-xs">
                  <span className="bg-border h-px flex-1" />
                  {dateLabel}
                  <span className="bg-border h-px flex-1" />
                </div>
              )}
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
