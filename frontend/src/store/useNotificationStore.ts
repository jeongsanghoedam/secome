import { create } from 'zustand';
import { persist } from 'zustand/middleware';

/** 알림 하나. 긴 작업(회의록 생성·문서 갱신·대화 로그·AI 초안)의 결과가 여기 쌓인다. */
export interface NotificationItem {
  id: string;
  title: string;
  body?: string;
  /** 결과 화면 경로. 클릭하면 여기로 이동한다 */
  href?: string;
  /** epoch ms — 벨에서 시간순으로 채팅 알림과 섞는 기준 */
  createdAt: number;
  read: boolean;
  tone: 'success' | 'error';
}

/** 보관하는 최대 개수. 넘으면 오래된 것부터 버린다 */
const MAX_ITEMS = 30;

interface NotificationState {
  items: NotificationItem[];
  /** id 를 주면 같은 알림을 교체한다(같은 작업이 두 번 쌓이지 않게) */
  add: (item: Omit<NotificationItem, 'createdAt' | 'read'> & { createdAt?: number }) => void;
  markAllRead: () => void;
  remove: (id: string) => void;
  clear: () => void;
}

/**
 * 작업 완료 알림 보관소.
 *
 * 토스트는 3초 뒤 사라지고 사용자가 다른 탭에 있으면 아예 못 본다 — 그래서 긴 작업의
 * 결과는 여기에도 쌓아 벨에서 나중에 확인할 수 있게 한다. localStorage 에 저장하므로
 * 새로고침·재방문 후에도 남는다.
 *
 * 채팅 알림은 여기 넣지 않는다: 서버의 unreadCount 가 진실이고, 방을 읽으면 저절로
 * 사라지는 게 맞다. 벨이 두 소스를 합쳐 보여준다.
 */
export const useNotificationStore = create<NotificationState>()(
  persist(
    (set) => ({
      items: [],
      add: ({ createdAt, ...item }) =>
        set((state) => {
          const next: NotificationItem = {
            ...item,
            createdAt: createdAt ?? Date.now(),
            read: false,
          };
          const kept = state.items.filter((existing) => existing.id !== next.id);
          return { items: [...kept, next].slice(-MAX_ITEMS) };
        }),
      markAllRead: () =>
        set((state) => ({ items: state.items.map((item) => ({ ...item, read: true })) })),
      remove: (id) => set((state) => ({ items: state.items.filter((item) => item.id !== id) })),
      clear: () => set({ items: [] }),
    }),
    { name: 'secome-notifications' },
  ),
);

/** React 밖(뮤테이션 콜백·프로미스 연속)에서도 부를 수 있는 단축 함수 */
export const notify = {
  success: (item: Omit<NotificationItem, 'createdAt' | 'read' | 'tone'>) =>
    useNotificationStore.getState().add({ ...item, tone: 'success' }),
  error: (item: Omit<NotificationItem, 'createdAt' | 'read' | 'tone'>) =>
    useNotificationStore.getState().add({ ...item, tone: 'error' }),
};
