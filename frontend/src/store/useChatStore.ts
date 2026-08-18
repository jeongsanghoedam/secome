import { create } from 'zustand';

import type { ChatRoomSummary } from '@/hooks/useChatRooms';

/** REST 조회와 WebSocket 방송이 같은 형태로 내려온다 — messageId 기준으로 한 가지 방식으로 병합한다. */
export interface ChatMessage {
  messageId: number;
  chatRoomId: number;
  senderId: number;
  senderName: string;
  senderProfileImageUrl: string | null;
  content: string;
  sentAt: string;
}

export type ChatConnectionState = 'idle' | 'connecting' | 'connected' | 'reconnecting';

interface ChatState {
  /** 내가 멤버인 방 목록 (서버 조회 결과). 구독·배지·벨이 모두 여기서 파생된다. */
  rooms: ChatRoomSummary[];
  /** roomId → 안 읽은 수. syncRooms 가 서버값으로 리셋하고, 실시간 수신이 올린다. */
  unread: Record<number, number>;
  /** roomId → 마지막 실시간 수신 메시지. 벨 드롭다운 미리보기용. */
  lastMessage: Record<number, ChatMessage>;
  /** 지금 열려 있는 채팅방. 이 방의 수신은 unread 대신 messages 로 간다. */
  activeRoomId: number | null;
  /** 활성 방의 메시지 버퍼 — messageId 오름차순, 중복 없음. */
  messages: ChatMessage[];
  connection: ChatConnectionState;

  setConnection: (connection: ChatConnectionState) => void;
  syncRooms: (rooms: ChatRoomSummary[]) => void;
  receive: (message: ChatMessage, myId: number | null) => void;
  receiveMany: (messages: ChatMessage[]) => void;
  openRoom: (roomId: number) => void;
  closeRoom: (roomId: number) => void;
}

/**
 * messageId 오름차순 위치에 끼운다. 이미 있으면 그대로 둔다 —
 * REST 페이지와 실시간 방송이 겹칠 때의 중복 제거가 이 한 곳에서 끝난다.
 * 라이브 수신은 대개 가장 최신이라 뒤에서 한 칸만 보고 끝난다.
 */
function mergeMessage(messages: ChatMessage[], message: ChatMessage): ChatMessage[] {
  let i = messages.length;
  while (i > 0 && messages[i - 1].messageId > message.messageId) i--;
  if (i > 0 && messages[i - 1].messageId === message.messageId) return messages;
  return [...messages.slice(0, i), message, ...messages.slice(i)];
}

export const useChatStore = create<ChatState>()((set) => ({
  rooms: [],
  unread: {},
  lastMessage: {},
  activeRoomId: null,
  messages: [],
  connection: 'idle',

  setConnection: (connection) => set({ connection }),

  // 서버 조회 결과로 통째로 덮어쓴다. 실시간 증가분과의 미세한 경합은
  // 다음 조회에서 다시 맞으므로 따로 합치지 않는다.
  syncRooms: (rooms) =>
    set(() => {
      const unread: Record<number, number> = {};
      for (const room of rooms) unread[room.chatRoomId] = room.unreadCount;
      return { rooms, unread };
    }),

  receive: (message, myId) =>
    set((state) => {
      const roomId = message.chatRoomId;
      const next: Partial<ChatState> = {
        lastMessage: { ...state.lastMessage, [roomId]: message },
      };
      if (roomId === state.activeRoomId) {
        next.messages = mergeMessage(state.messages, message);
      } else if (myId === null || message.senderId !== myId) {
        // 서버의 unreadCount 규칙과 동일하게, 내가 보낸 메시지는 세지 않는다.
        next.unread = { ...state.unread, [roomId]: (state.unread[roomId] ?? 0) + 1 };
      }
      return next;
    }),

  // REST 조회 결과는 배지에 영향을 주지 않는다 — 안 읽은 수는 서버값 + 실시간 수신만으로 센다.
  receiveMany: (incoming) =>
    set((state) => {
      let messages = state.messages;
      for (const message of incoming) messages = mergeMessage(messages, message);
      return { messages };
    }),

  openRoom: (roomId) =>
    set((state) => ({
      activeRoomId: roomId,
      messages: [],
      unread: { ...state.unread, [roomId]: 0 },
    })),

  closeRoom: (roomId) =>
    set((state) =>
      state.activeRoomId === roomId ? { activeRoomId: null, messages: [] } : state,
    ),
}));
