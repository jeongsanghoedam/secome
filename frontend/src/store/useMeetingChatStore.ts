import { create } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';

import { MAX_LOG_SIZE, toMessageId } from '@/lib/meetingChatProtocol';

export interface ChatEntry {
  kind: 'chat';
  id: string;
  streamId: string;
  senderId: string;
  seq: number;
  body: string;
  sentAt: number;
}

/** 입·퇴장 안내. 각 클라이언트가 자기 이벤트로 직접 만들며 전송·동기화하지 않는다. */
export interface SystemEntry {
  kind: 'system';
  id: string;
  actorId: string;
  action: 'join' | 'leave';
  sentAt: number;
}

export type MeetingChatEntry = ChatEntry | SystemEntry;

interface MeetingChatState {
  meetingId: string | null;
  entries: MeetingChatEntry[];
  /** streamId → 빠짐없이 받은 seq 의 최댓값. 동기화 요청 시 이 값을 넘긴다. */
  watermarks: Record<string, number>;
  /** id 중복 판정용. entries 에서 파생되므로 저장하지 않고 입장 시 다시 만든다. */
  seen: Record<string, true>;
  unreadCount: number;
  isOpen: boolean;

  enterRoom: (meetingId: string) => void;
  receive: (entry: ChatEntry, countUnread: boolean) => void;
  receiveMany: (entries: ChatEntry[]) => void;
  addSystem: (actorId: string, action: SystemEntry['action']) => void;
  setOpen: (isOpen: boolean) => void;
  toggleOpen: () => void;
}

/**
 * sentAt 이 가장 큰 항목 뒤에 오도록 자리를 찾아 끼운다.
 * 라이브 수신은 대개 가장 최신이라 뒤에서 한 칸만 보고 끝나고,
 * 백필로 뒤늦게 들어온 과거 메시지는 제 위치에 들어간다.
 * (발신자 시계를 쓰므로 기기 간 오차만큼 어긋날 수 있다 — 서버 없이는 이 이상 맞출 수 없다.)
 */
function insertByTime(entries: MeetingChatEntry[], entry: MeetingChatEntry): MeetingChatEntry[] {
  let i = entries.length;
  while (i > 0 && entries[i - 1].sentAt > entry.sentAt) i--;
  return [...entries.slice(0, i), entry, ...entries.slice(i)];
}

/** 오래된 항목부터 버린다. watermarks 는 건드리지 않으므로 버린 메시지를 다시 받아오지 않는다. */
function trim(entries: MeetingChatEntry[]): MeetingChatEntry[] {
  return entries.length > MAX_LOG_SIZE ? entries.slice(entries.length - MAX_LOG_SIZE) : entries;
}

/** 빠짐없이 이어지는 구간의 끝까지 워터마크를 전진시킨다 (중간에 구멍이 있으면 멈춘다). */
function advanceWatermark(
  watermarks: Record<string, number>,
  seen: Record<string, true>,
  streamId: string,
): number | null {
  const current = watermarks[streamId];
  let next = current ?? -1;
  while (seen[toMessageId(streamId, next + 1)]) next += 1;
  if (next < 0 || next === current) return null;
  return next;
}

function applyChat(state: MeetingChatState, entry: ChatEntry) {
  const seen = { ...state.seen, [entry.id]: true as const };
  const advanced = advanceWatermark(state.watermarks, seen, entry.streamId);
  return {
    entries: trim(insertByTime(state.entries, entry)),
    seen,
    watermarks:
      advanced === null ? state.watermarks : { ...state.watermarks, [entry.streamId]: advanced },
  };
}

export const useMeetingChatStore = create<MeetingChatState>()(
  persist(
    (set) => ({
      meetingId: null,
      entries: [],
      watermarks: {},
      seen: {},
      unreadCount: 0,
      isOpen: false,

      // 다른 회의로 들어왔으면 이전 로그를 버린다. 같은 회의면 새로고침 복구로 보고 그대로 쓴다.
      enterRoom: (meetingId) =>
        set((state) => {
          if (state.meetingId !== meetingId) {
            return { meetingId, entries: [], watermarks: {}, seen: {}, unreadCount: 0 };
          }
          const seen: Record<string, true> = {};
          for (const entry of state.entries) seen[entry.id] = true;
          return { seen, unreadCount: 0 };
        }),

      receive: (entry, countUnread) =>
        set((state) => {
          if (state.seen[entry.id]) return state;
          const unread = countUnread && !state.isOpen ? state.unreadCount + 1 : state.unreadCount;
          return { ...applyChat(state, entry), unreadCount: unread };
        }),

      // 백필은 입장 전 대화라 안 읽은 수에 넣지 않는다 (입장 직후 배지가 수백으로 튀는 것을 막는다).
      receiveMany: (incoming) =>
        set((state) => {
          let next = state;
          for (const entry of incoming) {
            if (next.seen[entry.id]) continue;
            next = { ...next, ...applyChat(next, entry) };
          }
          return { entries: next.entries, seen: next.seen, watermarks: next.watermarks };
        }),

      addSystem: (actorId, action) =>
        set((state) => {
          const sentAt = Date.now();
          const entry: SystemEntry = {
            kind: 'system',
            id: `system:${action}:${actorId}:${sentAt}`,
            actorId,
            action,
            sentAt,
          };
          return { entries: trim(insertByTime(state.entries, entry)) };
        }),

      setOpen: (isOpen) => set(isOpen ? { isOpen, unreadCount: 0 } : { isOpen }),
      toggleOpen: () =>
        set((state) => (state.isOpen ? { isOpen: false } : { isOpen: true, unreadCount: 0 })),
    }),
    {
      name: 'secome-meeting-chat',
      // 회의를 벗어나면 남길 이유가 없고, 새로고침 복구만 필요하므로 sessionStorage 를 쓴다.
      storage: createJSONStorage(() => sessionStorage),
      partialize: (state) => ({
        meetingId: state.meetingId,
        entries: state.entries.filter((entry) => entry.kind === 'chat'),
        watermarks: state.watermarks,
      }),
    },
  ),
);

/** 요청자의 워터마크보다 새로운 메시지만 골라 최근 것부터 limit 개 돌려준다. */
export function selectBackfill(
  entries: MeetingChatEntry[],
  watermarks: Record<string, number>,
  limit: number,
): ChatEntry[] {
  const fresh = entries.filter(
    (entry): entry is ChatEntry =>
      entry.kind === 'chat' && entry.seq > (watermarks[entry.streamId] ?? -1),
  );
  return fresh.slice(-limit);
}
