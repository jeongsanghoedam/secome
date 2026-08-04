'use client';

import { useQueryClient } from '@tanstack/react-query';
import { useCallback, useEffect, useRef, useState } from 'react';

import { toast } from '@/components/common';
import { CHATROOMS_QUERY_KEY, type ChatRoomSummary } from '@/hooks/useChatRooms';
import { api } from '@/lib/api';
import { sendChatMessage } from '@/lib/chatSocket';
import { useChatStore, type ChatMessage } from '@/store/useChatStore';

const PAGE_SIZE = 50;
const READ_THROTTLE_MS = 1000;

/**
 * 열린 채팅방 하나의 세션 프로토콜:
 * 진입 로드(구분선 스냅샷 기준) → 재연결 catch-up → 과거 페이지네이션 → 읽음 위치 보고.
 * 구독은 ChatRuntime 의 전역 상시 구독이 맡는다 — 여기서는 REST 조회와 병합만 한다.
 */
export function useChatRoom(room: ChatRoomSummary) {
  const roomId = room.chatRoomId;
  // "여기까지 읽음" 구분선은 진입 시점 값으로 고정한다 — 이후의 읽음 보고와 무관하게 유지.
  const snapshotRef = useRef(room.lastReadMessageId);

  const messages = useChatStore((state) => state.messages);
  const connection = useChatStore((state) => state.connection);
  // 스토어에 방이 실렸다 = ChatRuntime 이 syncRooms 직후 구독까지 끝냈다.
  // 구독 완료 후에 조회해야 그 사이 도착분이 유실되지 않는다 (진입 규약).
  const subscribed = useChatStore((state) => state.rooms.some((r) => r.chatRoomId === roomId));
  const ready = connection === 'connected' && subscribed;

  const [initialLoaded, setInitialLoaded] = useState(false);
  const [isLoadingOlder, setIsLoadingOlder] = useState(false);
  const [reachedStart, setReachedStart] = useState(false);

  const initialStartedRef = useRef(false);
  const loadingOlderRef = useRef(false);
  const lastSentReadRef = useRef(-1);
  const pendingReadRef = useRef<number | null>(null);
  const readTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const queryClient = useQueryClient();

  const putRead = useCallback(
    (messageId: number) => {
      // 서버가 멱등·단조라 중복은 무해하지만, 요청 자체를 줄이기 위해 여기서도 거른다.
      if (messageId <= lastSentReadRef.current) return;
      lastSentReadRef.current = messageId;
      void api
        .put(`/api/chatrooms/${roomId}/read`, { lastReadMessageId: messageId })
        // 읽음 위치가 바뀌면 방 목록의 unreadCount·lastReadMessageId 가 낡는다 —
        // 60초 폴링을 기다리지 않고 바로 되받아 사이드바 배지를 맞춘다.
        .then(() => queryClient.invalidateQueries({ queryKey: CHATROOMS_QUERY_KEY }))
        .catch(() => {});
    },
    [roomId, queryClient],
  );

  /** 초당 1회 스로틀(leading + trailing). 방을 보는 동안에만 불린다. */
  const scheduleRead = useCallback(
    (messageId: number) => {
      if (readTimerRef.current) {
        pendingReadRef.current = Math.max(pendingReadRef.current ?? 0, messageId);
        return;
      }
      putRead(messageId);
      readTimerRef.current = setTimeout(() => {
        readTimerRef.current = null;
        const pending = pendingReadRef.current;
        pendingReadRef.current = null;
        if (pending !== null) scheduleRead(pending);
      }, READ_THROTTLE_MS);
    },
    [putRead],
  );

  // 방 열림/닫힘. 닫을 때는 대기 중인 읽음 보고를 즉시 흘려보낸다 —
  // 이 시점까지가 "방을 보는 중"이므로 규약(닫힌 뒤 호출 금지)에 어긋나지 않는다.
  useEffect(() => {
    useChatStore.getState().openRoom(roomId);
    // 들어오는 순간 방 목록(안 읽음 수·읽음 위치)을 서버에서 새로 받는다 — 폴링(60초)을 기다리지 않는다
    void queryClient.invalidateQueries({ queryKey: CHATROOMS_QUERY_KEY });
    return () => {
      if (readTimerRef.current) clearTimeout(readTimerRef.current);
      readTimerRef.current = null;
      const buffered = useChatStore.getState().messages;
      if (buffered.length) putRead(buffered[buffered.length - 1].messageId);
      useChatStore.getState().closeRoom(roomId);
    };
  }, [roomId, putRead, queryClient]);

  /** fromId 이후를 빈 응답이 올 때까지 당긴다. 커서는 REST 응답으로만 전진한다 (계약). */
  const catchUp = useCallback(
    async (fromId: number) => {
      let cursor = fromId;
      for (;;) {
        const batch = await api.get<ChatMessage[]>(
          `/api/chatrooms/${roomId}/messages?after=${cursor}&size=${PAGE_SIZE}`,
        );
        if (batch.length === 0) return;
        useChatStore.getState().receiveMany(batch);
        cursor = batch[batch.length - 1].messageId; // after 조회는 오름차순 — 마지막이 최대
      }
    },
    [roomId],
  );

  // 진입 로드. 구독이 먼저 끝난 뒤(ready) 한 번만 실행한다.
  useEffect(() => {
    if (!ready || initialStartedRef.current) return;
    initialStartedRef.current = true;

    void (async () => {
      try {
        const snapshot = snapshotRef.current;
        if (snapshot === null) {
          // 읽은 적 없는 방 — 전부가 안 읽음이라 구분선은 노이즈다. 최근 내역만 그린다.
          const latest = await api.get<ChatMessage[]>(
            `/api/chatrooms/${roomId}/messages?size=${PAGE_SIZE}`,
          );
          useChatStore.getState().receiveMany(latest);
          if (latest.length < PAGE_SIZE) setReachedStart(true);
        } else {
          // 읽은 쪽(스냅샷 포함 과거)과 안 읽은 쪽(스냅샷 이후 전부)을 함께 당긴다.
          const readPartPromise = api.get<ChatMessage[]>(
            `/api/chatrooms/${roomId}/messages?before=${snapshot + 1}&size=${PAGE_SIZE}`,
          );
          await catchUp(snapshot);
          const readPart = await readPartPromise;
          useChatStore.getState().receiveMany(readPart);
          if (readPart.length < PAGE_SIZE) setReachedStart(true);
        }
      } catch {
        toast.error('메시지를 불러오지 못했습니다.');
      } finally {
        setInitialLoaded(true);
      }
    })();
  }, [ready, roomId, catchUp]);

  // 재연결 직후: 끊긴 동안의 공백을 버퍼 최대 id 이후로 메꾼다.
  // 실시간 수신과 겹쳐도 스토어 병합이 messageId 로 걸러낸다.
  const prevConnectionRef = useRef(connection);
  useEffect(() => {
    const prev = prevConnectionRef.current;
    prevConnectionRef.current = connection;
    if (connection !== 'connected' || prev === 'connected' || !initialLoaded) return;

    const buffered = useChatStore.getState().messages;
    const from = buffered.length ? buffered[buffered.length - 1].messageId : snapshotRef.current;
    if (from !== null) void catchUp(from).catch(() => {});
  }, [connection, initialLoaded, catchUp]);

  // 화면에 그린 최신 메시지를 읽음으로 보고한다. 탭이 안 보이는 동안은 멈춘다.
  const maxMessageId = messages.length ? messages[messages.length - 1].messageId : null;
  useEffect(() => {
    if (!initialLoaded || maxMessageId === null) return;
    if (document.visibilityState !== 'visible') return;
    scheduleRead(maxMessageId);
  }, [initialLoaded, maxMessageId, scheduleRead]);

  // 탭이 다시 보이면 그 사이 쌓인 것까지 몰아서 보고한다.
  useEffect(() => {
    const onVisibility = () => {
      if (document.visibilityState !== 'visible') return;
      const buffered = useChatStore.getState().messages;
      if (buffered.length) scheduleRead(buffered[buffered.length - 1].messageId);
    };
    document.addEventListener('visibilitychange', onVisibility);
    return () => document.removeEventListener('visibilitychange', onVisibility);
  }, [scheduleRead]);

  /** 위로 스크롤 페이지네이션. 추가된 것이 있으면 true — 호출부가 스크롤 보정에 쓴다. */
  const loadOlder = useCallback(async (): Promise<boolean> => {
    if (loadingOlderRef.current || reachedStart || !initialLoaded) return false;
    const buffered = useChatStore.getState().messages;
    if (!buffered.length) return false;

    loadingOlderRef.current = true;
    setIsLoadingOlder(true);
    try {
      const batch = await api.get<ChatMessage[]>(
        `/api/chatrooms/${roomId}/messages?before=${buffered[0].messageId}&size=${PAGE_SIZE}`,
      );
      useChatStore.getState().receiveMany(batch);
      if (batch.length < PAGE_SIZE) setReachedStart(true);
      return batch.length > 0;
    } catch {
      toast.error('이전 대화를 불러오지 못했습니다.');
      return false;
    } finally {
      loadingOlderRef.current = false;
      setIsLoadingOlder(false);
    }
  }, [roomId, reachedStart, initialLoaded]);

  // 낙관적 삽입은 하지 않는다 — 서버가 실패 메시지를 조용히 버리므로(NACK 없음)
  // 브로드캐스트로 돌아온 것만 그려야 유령 메시지가 생기지 않는다.
  const send = useCallback(
    (content: string): boolean => {
      const sent = sendChatMessage(roomId, content);
      if (!sent) toast.error('메시지를 보내지 못했습니다. 연결 상태를 확인해주세요.');
      return sent;
    },
    [roomId],
  );

  return {
    messages,
    connection,
    initialLoaded,
    isLoadingOlder,
    reachedStart,
    /** 이 id 까지 읽었다 — 다음 메시지 앞에 구분선을 그린다. null 이면 구분선 없음. */
    dividerAfterId: snapshotRef.current,
    loadOlder,
    send,
  };
}
