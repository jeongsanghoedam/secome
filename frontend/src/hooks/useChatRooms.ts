import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

export interface ChatRoomSummary {
  chatRoomId: number;
  projectId: number;
  /** 남이 보낸, 내가 안 본 메시지 수 — 배지 초기값. 이후 증가는 실시간 수신이 맡는다. */
  unreadCount: number;
  /** "여기까지 읽음" 구분선 위치. 아직 아무것도 안 읽었으면 null. */
  lastReadMessageId: number | null;
}

export const CHATROOMS_QUERY_KEY = ['chatrooms'];

// 60초 폴링: 남이 나를 프로젝트에 추가해 방이 생긴 것을 아는 유일한 경로이고,
// 실시간 증가분과 서버 저장값의 오차도 주기적으로 리셋한다 (서버 저장값이 진실).
export const useChatRooms = () =>
  useQuery({
    queryKey: CHATROOMS_QUERY_KEY,
    queryFn: () => api.get<ChatRoomSummary[]>('/api/chatrooms'),
    refetchInterval: 60_000,
  });
