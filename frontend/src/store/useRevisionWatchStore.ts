import { create } from 'zustand';

export interface WatchedRevisionJob {
  projectId: string;
  meetingId: string;
}

interface RevisionWatchState {
  /** 완료 알림을 기다리는 갱신 잡들. key = meetingId (회의당 잡은 하나만 돈다) */
  watched: Record<string, WatchedRevisionJob>;
  watch: (job: WatchedRevisionJob) => void;
  unwatch: (meetingId: string) => void;
}

/**
 * 갱신 잡은 문서당 1~2분 걸린다 — 사용자가 다른 페이지로 떠나도 전역 워처가
 * 이 목록을 보고 폴링을 이어가 완료를 알린다.
 * ponytail: 메모리 전용이라 새로고침하면 알림은 못 받는다(결과는 페이지에서 언제든 확인).
 * 새로고침까지 살리려면 zustand persist 로 올리면 된다.
 */
export const useRevisionWatchStore = create<RevisionWatchState>((set) => ({
  watched: {},
  watch: (job) =>
    set((state) => ({ watched: { ...state.watched, [job.meetingId]: job } })),
  unwatch: (meetingId) =>
    set((state) => {
      const { [meetingId]: _, ...rest } = state.watched;
      return { watched: rest };
    }),
}));
