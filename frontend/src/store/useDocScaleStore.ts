import { create } from 'zustand';
import { persist } from 'zustand/middleware';

/**
 * 문서 본문 배율의 범위.
 *
 * 앱 전체는 이미 110% 로 커져 있고, 이 배율은 **문서 표면에만** 그 위로 곱해진다.
 * 그래서 하한 쪽은 "작게"가 아니라 그 110% 를 되돌리는 여유다 — 90% 면 원래 크기,
 * 80% 면 긴 문서를 한 화면에 더 담는다.
 *
 * 하한에서 본문은 12.3px, 코드는 11.4px 이 된다(전역 110% 가 받쳐 준 값이다).
 * 캡션·메타 줄은 rem 이라 이 배율을 따라가지 않으니 하한 12px 을 그대로 지킨다.
 */
export const DOC_SCALE_MIN = 0.8;
export const DOC_SCALE_MAX = 1.5;
export const DOC_SCALE_STEP = 0.1;
/** 초기화 기준 — 하한과 다르다. 100% = 앱 배율 그대로 */
export const DOC_SCALE_DEFAULT = 1;

interface DocScaleState {
  scale: number;
  setScale: (scale: number) => void;
}

/** 0.1 씩 더하면 1.2000000000000002 가 된다 — 한 자리로 끊고 범위에 가둔다 */
function normalize(scale: number): number {
  return Math.min(DOC_SCALE_MAX, Math.max(DOC_SCALE_MIN, Math.round(scale * 10) / 10));
}

/**
 * 문서를 읽는 크기 — 사람마다 다르고 화면마다 다르다.
 * 그래서 계정(서버)이 아니라 **이 기기의 localStorage** 에 남긴다. 계정에 묶으면
 * 노트북과 27인치 모니터에 같은 배율이 강제된다.
 */
export const useDocScaleStore = create<DocScaleState>()(
  persist(
    (set) => ({
      scale: DOC_SCALE_DEFAULT,
      setScale: (scale) => set({ scale: normalize(scale) }),
    }),
    { name: 'secome-doc-scale' },
  ),
);
