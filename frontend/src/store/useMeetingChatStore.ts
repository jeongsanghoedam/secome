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

/** 화면에 동시에 띄우는 팝업 최대 개수. 넘으면 오래된 것부터 밀려난다. */
const MAX_POPUPS = 3;

interface MeetingChatState {
  meetingId: string | null;
  entries: MeetingChatEntry[];
  /** streamId → 빠짐없이 받은 seq 의 최댓값. 동기화 요청 시 이 값을 넘긴다. */
  watermarks: Record<string, number>;
  /** id 중복 판정용. entries 에서 파생되므로 저장하지 않고 입장 시 다시 만든다. */
  seen: Record<string, true>;
  unreadCount: number;
  isOpen: boolean;
  /**
   * 패널이 열려 있어도 지금 대화 탭을 보고 있는지. 패널에 자료 탭(참고·문서·회의록)이
   * 생기면서 "열려 있다 = 읽고 있다"가 깨졌다 — 문서를 읽는 동안 온 메시지는 안 읽음이다.
   */
  isChatTabActive: boolean;
  /**
   * 패널이 닫힌 동안 도착한 메시지. 토글 버튼 위에 잠깐 쌓아 보여준다.
   * unreadCount 와 같은 조건으로 채워지므로 백필·내가 보낸 메시지는 들어오지 않는다.
   */
  popups: ChatEntry[];

  enterRoom: (meetingId: string) => void;
  receive: (entry: ChatEntry, countUnread: boolean) => void;
  receiveMany: (entries: ChatEntry[]) => void;
  addSystem: (actorId: string, action: SystemEntry['action']) => void;
  setOpen: (isOpen: boolean) => void;
  setChatTabActive: (active: boolean) => void;
  toggleOpen: () => void;
  dismissPopup: (id: string) => void;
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
      // 패널의 기본 탭이 대화다 — 패널이 열리는 순간부터 읽는 중으로 본다
      isChatTabActive: true,
      popups: [],

      // 다른 회의로 들어왔으면 이전 로그를 버린다. 같은 회의면 새로고침 복구로 보고 그대로 쓴다.
      enterRoom: (meetingId) =>
        set((state) => {
          if (state.meetingId !== meetingId) {
            return {
              meetingId,
              entries: [],
              watermarks: {},
              seen: {},
              unreadCount: 0,
              popups: [],
            };
          }
          const seen: Record<string, true> = {};
          for (const entry of state.entries) seen[entry.id] = true;
          return { seen, unreadCount: 0 };
        }),

      receive: (entry, countUnread) =>
        set((state) => {
          if (state.seen[entry.id]) return state;
          // 안 읽음 = 라이브 수신인데 대화를 보고 있지 않았다(닫혀 있거나 자료 탭에 있었다).
          const unread = countUnread && !(state.isOpen && state.isChatTabActive);
          // 팝업은 패널이 **닫혀** 있을 때만 띄운다 — 열려 있으면 탭의 점이 알려주므로
          // 스테이지 위에 말풍선까지 쌓을 이유가 없다.
          const missed = countUnread && !state.isOpen;
          return {
            ...applyChat(state, entry),
            unreadCount: unread ? state.unreadCount + 1 : state.unreadCount,
            popups: missed ? [...state.popups, entry].slice(-MAX_POPUPS) : state.popups,
          };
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

      // 패널을 열면 안 읽은 표시가 의미를 잃으므로 배지와 팝업을 함께 비운다.
      setOpen: (isOpen) => set(isOpen ? { isOpen, unreadCount: 0, popups: [] } : { isOpen }),

      // 대화 탭으로 돌아오면 읽은 것이다. 닫힌 동안에는 비우지 않는다 —
      // 자료 탭에 둔 채로 패널을 닫아도 그동안 쌓인 배지는 남아 있어야 한다.
      setChatTabActive: (active) =>
        set((state) =>
          active && state.isOpen
            ? { isChatTabActive: true, unreadCount: 0, popups: [] }
            : { isChatTabActive: active },
        ),
      toggleOpen: () =>
        set((state) =>
          state.isOpen ? { isOpen: false } : { isOpen: true, unreadCount: 0, popups: [] },
        ),

      dismissPopup: (id) =>
        set((state) => ({ popups: state.popups.filter((popup) => popup.id !== id) })),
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
