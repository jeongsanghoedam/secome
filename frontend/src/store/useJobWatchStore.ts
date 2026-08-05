import { create } from 'zustand';
import { persist } from 'zustand/middleware';

/** 감시할 수 있는 긴 작업의 종류 */
export type JobType = 'revision' | 'minutes' | 'transcript';

export interface WatchedJob {
  /** `${type}:${meetingId}` — 같은 회의에 같은 종류의 잡은 하나만 돈다 */
  id: string;
  type: JobType;
  projectId: string;
  meetingId: string;
  /** 알림 제목에 쓰는 사람이 읽는 이름(회의 제목 등) */
  label?: string;
  /**
   * 감시를 시작한 시각(epoch ms). 워처는 **이 시각 이후에 받은 응답**으로만 완료를 판정한다 —
   * 캐시에 남아 있던 지난 라운드 결과를 보고 곧바로 "끝났다"고 알리면, 정작 진짜 완료는
   * 감시가 이미 해제돼 아무도 알리지 않는다(문서 갱신 '다시 추천받기'에서 실제로 그랬다).
   */
  since: number;
}

/** 이 시간을 넘긴 감시는 버린다 — 서버가 잡을 잃어버려도 폴링이 영원히 남지 않게 */
const MAX_WATCH_AGE_MS = 6 * 60 * 60_000;

interface JobWatchState {
  watched: Record<string, WatchedJob>;
  watch: (job: Omit<WatchedJob, 'id' | 'since'>) => void;
  unwatch: (id: string) => void;
  /** 오래된 감시를 걷어낸다 — 앱이 뜰 때 한 번 부른다 */
  prune: () => void;
}

export function jobId(type: JobType, meetingId: string): string {
  return `${type}:${meetingId}`;
}

/**
 * 긴 작업(문서 갱신 1~2분, AI 회의록 3분, 회의 대화 로그 STT)의 감시 목록.
 *
 * 전역 워처(JobWatcher)가 이 목록을 보고 폴링을 이어가므로, 사용자가 다른 페이지로
 * 떠나도 완료를 알 수 있다. localStorage 에 저장해 새로고침·재방문에도 감시가 살아남는다
 * — 예전 메모리 전용 구현은 새로고침하면 알림을 놓쳤다.
 */
export const useJobWatchStore = create<JobWatchState>()(
  persist(
    (set) => ({
      watched: {},
      watch: (job) =>
        set((state) => {
          const id = jobId(job.type, job.meetingId);
          return { watched: { ...state.watched, [id]: { ...job, id, since: Date.now() } } };
        }),
      unwatch: (id) =>
        set((state) => {
          const { [id]: _removed, ...rest } = state.watched;
          return { watched: rest };
        }),
      prune: () =>
        set((state) => ({
          watched: Object.fromEntries(
            Object.entries(state.watched).filter(
              ([, job]) => Date.now() - job.since < MAX_WATCH_AGE_MS,
            ),
          ),
        })),
    }),
    { name: 'secome-job-watch' },
  ),
);

/**
 * OS 알림 권한을 요청한다. 사용자의 클릭 제스처 안에서 불러야 브라우저가 받아준다 —
 * 작업을 시작하는 순간이 그 지점이다. 거부해도 토스트·벨 알림은 그대로 동작한다.
 */
export function requestNotificationPermission(): void {
  if (typeof window === 'undefined' || !('Notification' in window)) return;
  if (Notification.permission === 'default') void Notification.requestPermission();
}
