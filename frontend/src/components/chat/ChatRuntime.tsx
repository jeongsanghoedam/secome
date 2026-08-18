'use client';

import { useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';

import { CHATROOMS_QUERY_KEY, useChatRooms } from '@/hooks/useChatRooms';
import { setChatSubscriptions, startChatSocket, stopChatSocket } from '@/lib/chatSocket';
import { useChatStore } from '@/store/useChatStore';

/**
 * 화면 없는 전역 배선 — STOMP 연결 수명과 방 구독을 관리한다.
 * 항상 마운트되어 있어야 채팅방 밖에서도 배지·벨이 실시간으로 갱신된다.
 * 방 페이지는 구독하지 않는다: 상시 구독이 먼저 있으므로
 * "구독 먼저, REST 나중" 진입 규약이 구조적으로 성립한다.
 */
export default function ChatRuntime() {
  const { data: rooms } = useChatRooms();
  const connection = useChatStore((state) => state.connection);
  const queryClient = useQueryClient();

  // 방이 하나라도 있어야 연결할 이유가 있다. (조회가 실패하는 환경 — MSW 등 — 에선 조용히 쉰다)
  const hasRooms = !!rooms?.length;
  useEffect(() => {
    if (hasRooms) startChatSocket();
  }, [hasRooms]);

  useEffect(() => () => stopChatSocket(), []);

  // (재)연결 직후 방 목록을 서버에서 다시 받는다 — 아래 효과가 그 목록으로 재구독하고,
  // 끊긴 동안 쌓인 unreadCount 도 서버값으로 리셋된다.
  useEffect(() => {
    if (connection !== 'connected') return;
    void queryClient.refetchQueries({ queryKey: CHATROOMS_QUERY_KEY });
  }, [connection, queryClient]);

  // 방 목록이 갱신될 때마다 스토어와 구독을 목록에 맞춘다.
  // 연결 직후 잠깐 캐시(최대 60초 묵은 값)로 구독할 수 있지만, 그 사이 멤버십이
  // 바뀌어 서버가 연결을 끊어도 위 refetch 가 매 재연결마다 목록을 바로잡아 수렴한다.
  useEffect(() => {
    if (!rooms || connection !== 'connected') return;
    useChatStore.getState().syncRooms(rooms);
    setChatSubscriptions(rooms.map((room) => room.chatRoomId));
  }, [rooms, connection]);

  return null;
}
