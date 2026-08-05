'use client';

import { SmilePlus } from 'lucide-react';
import { CSSProperties, useEffect, useRef, useState } from 'react';

import { Button } from '@/components/common';

/** 자주 쓰는 반응 6개 — 따봉·경례·하트는 고정 요청 */
const EMOJIS = ['👍', '🫡', '❤️', '😂', '🎉', '😮'];
/** 한 번에 솟아오르는 파티클 수 */
const PARTICLES_PER_BURST = 12;
/** 파티클 좌우 퍼짐 폭(px) */
const BURST_SPREAD = 64;
/** 파티클이 계속 새로 솟아나는 구간(ms) — 이 안에서 출발 시점이 흩어진다 */
const BURST_WINDOW_MS = 500;
/** 개별 파티클 상승 시간(ms) 하한·상한 */
const RISE_MIN_MS = 600;
const RISE_MAX_MS = 900;
/** 버스트 전체 수명 — 가장 늦게 출발한 파티클이 끝나고도 남는 여유를 둔다 */
const BURST_TOTAL_MS = BURST_WINDOW_MS + RISE_MAX_MS + 100;

/**
 * 이모지 딱 하나로만 이뤄진 메시지인지. ZWJ 조합(👩‍💻)·피부색(👍🏽)·VS16(❤️)까지
 * 한 개로 센다 — 그런 메시지는 크게(24px) 보여주고 파티클을 붙인다.
 */
const EMOJI_ONLY =
  /^\p{Extended_Pictographic}(?:\uFE0F|\p{Emoji_Modifier}|\u200D\p{Extended_Pictographic})*$/u;

export function isEmojiOnly(body: string): boolean {
  return EMOJI_ONLY.test(body);
}

/**
 * 이모지 파티클 — 같은 이모지가 부모 위치에서 솟아오른다. 부모는 relative 여야 한다.
 *
 * 애니메이션이 도는 동안에는 어떤 상태 변경도 하지 않는다 — 파티클을 개별 제거하면
 * 남은 파티클이 리렌더에 흔들린다. 렌더는 마운트 때 한 번뿐이고, 끝난 파티클은
 * fill-mode: both 가 투명(100% 키프레임)으로 붙잡아 두며, 전체 수명이 지나면
 * 타이머가 onDone 으로 통째로 내려달라고 알린다.
 */
export function EmojiBurst({
  emoji,
  className = 'left-8',
  onDone,
}: {
  emoji: string;
  /** 파티클 분출 지점(부모 기준 가로 위치). 기본은 채팅 행의 이모지 근처 */
  className?: string;
  onDone?: () => void;
}) {
  // 마운트 시 1회 생성 — 출발 시점을 0.5초 구간에 흩뿌리고 속도도 제각각이라
  // 한 번 터지고 끝이 아니라 계속 솟아나는 느낌이 난다
  const [particles] = useState(() =>
    Array.from({ length: PARTICLES_PER_BURST }, (_, i) => ({
      id: i,
      dx: Math.round((Math.random() - 0.5) * BURST_SPREAD),
      delayMs: Math.round(Math.random() * BURST_WINDOW_MS),
      durationMs: Math.round(RISE_MIN_MS + Math.random() * (RISE_MAX_MS - RISE_MIN_MS)),
    })),
  );

  // onDone 은 부모가 매 렌더 새로 만들 수 있다 — ref 로 최신 것만 들고 타이머는 한 번만 건다
  const onDoneRef = useRef(onDone);
  onDoneRef.current = onDone;
  useEffect(() => {
    const timer = setTimeout(() => onDoneRef.current?.(), BURST_TOTAL_MS);
    return () => clearTimeout(timer);
  }, []);

  return (
    <span aria-hidden className={`pointer-events-none absolute inset-y-0 ${className}`}>
      {particles.map((particle) => (
        <span
          key={particle.id}
          className="emoji-burst absolute bottom-0 left-0 text-lg"
          style={
            {
              '--burst-x': `${particle.dx}px`,
              animationDelay: `${particle.delayMs}ms`,
              animationDuration: `${particle.durationMs}ms`,
              // both 는 CSS 클래스에도 있지만 인라인으로 한 번 더 — dev 서버가 CSS 변경을
              // 놓쳐 backwards 로 남으면(실제 있었던 일) 끝난 파티클이 원위치에 되살아난다
              animationFillMode: 'both',
            } as CSSProperties
          }
        >
          {emoji}
        </span>
      ))}
    </span>
  );
}

/**
 * 메시지 입력창 옆 이모지 전송 버튼. 클릭하면 버튼 위로 말풍선 팝업이 뜨고,
 * 이모지를 고르면 즉시 전송된다. 파티클은 전송된 메시지 행에서 터진다(EmojiBurst).
 */
export function EmojiSendButton({
  onSend,
  disabled,
}: {
  onSend: (emoji: string) => void;
  disabled?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const rootRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const onMouseDown = (e: MouseEvent) => {
      if (!rootRef.current?.contains(e.target as Node)) setOpen(false);
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', onMouseDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onMouseDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [open]);

  const pick = (emoji: string) => {
    setOpen(false);
    onSend(emoji);
  };

  return (
    <div ref={rootRef} className="relative">
      {open && (
        <div className="bg-bg-primary border-border shadow-dropdown absolute right-0 bottom-[calc(100%+10px)] z-10 flex gap-0.5 rounded-full border px-2 py-1.5">
          {EMOJIS.map((emoji) => (
            <button
              key={emoji}
              type="button"
              onClick={() => pick(emoji)}
              aria-label={`${emoji} 보내기`}
              className="rounded-full p-1 text-lg leading-none transition-transform hover:scale-125"
            >
              {emoji}
            </button>
          ))}
          {/* 말풍선 꼬리 — 팝업과 같은 면·테두리를 45도 돌려 잇는다 */}
          <span className="bg-bg-primary border-border absolute right-4 -bottom-[6px] h-2.5 w-2.5 rotate-45 border-r border-b" />
        </div>
      )}

      <Button
        size="icon"
        variant="secondary"
        onClick={() => setOpen((prev) => !prev)}
        disabled={disabled}
        title="이모지 보내기"
      >
        <SmilePlus size={16} />
      </Button>
    </div>
  );
}
