'use client';

import { useEffect, useRef } from 'react';

/** 실의 개수. 늘리면 촘촘해지지만 프레임당 경로가 그만큼 늘어난다 */
const THREAD_COUNT = 18;
/** 경로를 그리는 x 간격(px). 촘촘할수록 곡선이 매끄럽고 비싸다 */
const STEP_PX = 10;

/**
 * 배경 쓰레드 — 잉크색 실이 좌우로 흐르고, 커서 높이에 가까운 실만 크게 흔들린다.
 *
 * 캔버스로 그리는 이유: 실 18개 × 프레임마다 경로를 다시 그리는 일을 DOM 으로 하면
 * 리플로우가 따라온다. 색은 CSS 토큰을 읽어 쓴다 — 하드코딩하면 팔레트가 바뀔 때 여기만 남는다.
 */
export function ThreadsCanvas({ className = '' }: { className?: string }) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  /** 커서 위치(0~1). 렌더와 무관하게 매 프레임 읽으므로 ref 로 둔다 */
  const pointerRef = useRef({ y: 0.5, active: false });

  useEffect(() => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;

    const styles = getComputedStyle(document.documentElement);
    const lineColor = styles.getPropertyValue('--color-text-muted').trim() || '#a6a198';
    const accentColor = styles.getPropertyValue('--color-badge').trim() || '#5865f2';

    // 레티나에서 선이 뭉개지지 않게. 3배 이상은 비용만 늘고 눈에 보이지 않는다
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    let width = 0;
    let height = 0;

    const resize = () => {
      width = canvas.clientWidth;
      height = canvas.clientHeight;
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    const render = (time: number) => {
      ctx.clearRect(0, 0, width, height);
      const pointer = pointerRef.current;

      for (let index = 0; index < THREAD_COUNT; index += 1) {
        const progress = index / (THREAD_COUNT - 1);
        const baseY = height * (0.08 + progress * 0.84);
        // 커서와 같은 높이일 때 1, 멀어지면 0 으로 떨어진다(가우시안)
        const focus = pointer.active ? Math.exp(-((progress - pointer.y) ** 2) / 0.015) : 0;
        // 가운데 실이 가장 크게 흔들려 화면 중앙에 무게가 실린다
        const amplitude = height * (0.01 + 0.022 * Math.sin(progress * Math.PI)) * (1 + focus * 2);

        ctx.beginPath();
        for (let x = 0; x <= width; x += STEP_PX) {
          const phase = (x / Math.max(width, 1)) * 4.5 + time / 2600 + index * 0.42;
          // 파장이 다른 두 사인을 겹쳐 규칙적인 물결이 아니라 실처럼 보이게 한다
          const y = baseY + Math.sin(phase) * amplitude + Math.sin(phase * 0.47) * amplitude * 0.45;
          if (x === 0) ctx.moveTo(x, y);
          else ctx.lineTo(x, y);
        }
        ctx.strokeStyle = focus > 0.4 ? accentColor : lineColor;
        ctx.globalAlpha = 0.12 + focus * 0.3;
        ctx.lineWidth = 1;
        ctx.stroke();
      }
      ctx.globalAlpha = 1;
    };

    const observer = new ResizeObserver(resize);
    observer.observe(canvas);
    resize();

    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (reduceMotion) {
      // 정지 화면 한 장 — 배경의 결은 남기고 움직임만 뺀다
      render(0);
      return () => observer.disconnect();
    }

    let frame = 0;
    const loop = (time: number) => {
      render(time);
      frame = requestAnimationFrame(loop);
    };
    frame = requestAnimationFrame(loop);

    // 탭이 숨으면 그릴 이유가 없다(브라우저가 rAF 를 멈추지만 복귀 시 튀는 것도 막는다)
    const onVisibility = () => {
      cancelAnimationFrame(frame);
      if (!document.hidden) frame = requestAnimationFrame(loop);
    };
    const onPointerMove = (event: PointerEvent) => {
      const rect = canvas.getBoundingClientRect();
      pointerRef.current = {
        y: (event.clientY - rect.top) / Math.max(rect.height, 1),
        active: true,
      };
    };

    document.addEventListener('visibilitychange', onVisibility);
    window.addEventListener('pointermove', onPointerMove, { passive: true });

    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
      document.removeEventListener('visibilitychange', onVisibility);
      window.removeEventListener('pointermove', onPointerMove);
    };
  }, []);

  return <canvas ref={canvasRef} aria-hidden className={className} />;
}
