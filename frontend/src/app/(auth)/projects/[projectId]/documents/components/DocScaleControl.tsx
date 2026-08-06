'use client';

import { Minus, Plus } from 'lucide-react';

import { Tooltip } from '@/components/common';
import {
  DOC_SCALE_DEFAULT,
  DOC_SCALE_MAX,
  DOC_SCALE_MIN,
  DOC_SCALE_STEP,
  useDocScaleStore,
} from '@/store/useDocScaleStore';

const BUTTON =
  'text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-7 w-7 items-center justify-center transition-colors disabled:opacity-40 disabled:hover:bg-transparent';

/**
 * 문서 본문 배율. **앱 전체가 아니라 문서 표면(.doc-surface)만** 바꾼다 —
 * 사이드바·헤더는 그대로 두고 읽는 글자만 키우는 게 목적이다(노션의 글꼴 크기와 같은 성격).
 * 값은 기기에 저장되어 다음 문서·다음 방문에도 이어진다.
 */
export function DocScaleControl() {
  const scale = useDocScaleStore((state) => state.scale);
  const setScale = useDocScaleStore((state) => state.setScale);

  return (
    <div className="border-border flex items-center overflow-hidden rounded-(--radius-sm) border">
      <Tooltip content="문서 글자 작게" position="bottom">
        <button
          type="button"
          className={BUTTON}
          onClick={() => setScale(scale - DOC_SCALE_STEP)}
          disabled={scale <= DOC_SCALE_MIN}
          aria-label="문서 글자 작게"
        >
          <Minus size={14} />
        </button>
      </Tooltip>

      <Tooltip content="100% 로 되돌리기" position="bottom">
        <button
          type="button"
          className="text-text-secondary hover:text-text-primary w-11 text-center text-xs tabular-nums transition-colors"
          onClick={() => setScale(DOC_SCALE_DEFAULT)}
          aria-label="문서 배율 초기화"
        >
          {Math.round(scale * 100)}%
        </button>
      </Tooltip>

      <Tooltip content="문서 글자 크게" position="bottom">
        <button
          type="button"
          className={BUTTON}
          onClick={() => setScale(scale + DOC_SCALE_STEP)}
          disabled={scale >= DOC_SCALE_MAX}
          aria-label="문서 글자 크게"
        >
          <Plus size={14} />
        </button>
      </Tooltip>
    </div>
  );
}
