import { create } from 'zustand';
import { persist } from 'zustand/middleware';

/** 패널 기본·최소 너비(rem). 예전 고정 너비(w-80 = 20rem)와 같다 */
export const MIN_PANEL_REM = 20;
/** 리사이즈 상한 — 문서·회의록 본문을 읽을 만한 너비까지 열어 준다 (45rem = 720px) */
export const MAX_PANEL_REM = 45;

interface MeetingPanelState {
  /**
   * 우측 패널 너비(rem).
   *
   * px 가 아니라 rem 으로 저장한다 — 앱 배율이나 사용자의 브라우저 글꼴이 바뀌면 글자도
   * 같이 커지는데, px 로 굳혀 두면 한 줄에 담기는 글자 수만 줄어든다.
   */
  widthRem: number;
  setWidthRem: (rem: number) => void;
}

/**
 * 문서를 넓게 보려고 패널을 끌어 놓은 폭은 회의마다 다시 정할 일이 아니다 —
 * 기기에 남긴다(읽기 취향이라 계정이 아니라 localStorage).
 */
export const useMeetingPanelStore = create<MeetingPanelState>()(
  persist(
    (set) => ({
      widthRem: MIN_PANEL_REM,
      setWidthRem: (rem) =>
        set({ widthRem: Math.min(MAX_PANEL_REM, Math.max(MIN_PANEL_REM, rem)) }),
    }),
    { name: 'secome-meeting-panel' },
  ),
);
