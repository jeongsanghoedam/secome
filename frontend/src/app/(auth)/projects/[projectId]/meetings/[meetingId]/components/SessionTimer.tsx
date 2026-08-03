'use client';

import { useEffect, useState } from 'react';

function useNowTick(): number {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, []);
  return now;
}

function formatDuration(ms: number): string {
  const totalSec = Math.max(0, Math.floor(ms / 1000));
  const min = Math.floor(totalSec / 60);
  const sec = totalSec % 60;
  return `${String(min).padStart(2, '0')}:${String(sec).padStart(2, '0')}`;
}

/**
 * 진행 중인 세션의 경과 타이머. 시계는 서버 기준으로 보정한다 —
 * 사용자 PC 시계만 믿으면 시계가 밀려 있을 때 경과 시간이 음수로 찍힌다.
 * 계획 시간을 넘기면 바를 error 색으로 바꾸고 초과분을 보여준다.
 */
export function SessionTimer({
  startedAt,
  durationMinutes,
  serverOffsetMs,
}: {
  startedAt: string;
  durationMinutes: number;
  serverOffsetMs: number;
}) {
  const now = useNowTick();
  const durationMs = durationMinutes * 60_000;
  const elapsedMs = Math.max(0, now + serverOffsetMs - Date.parse(startedAt));
  const overtimeMs = elapsedMs - durationMs;
  const isOver = overtimeMs > 0;

  return (
    <div className="flex shrink-0 items-center gap-2">
      <div className="bg-bg-active h-1.5 w-28 overflow-hidden rounded-full">
        <div
          className={`h-full rounded-full transition-[width] duration-1000 ease-linear ${
            isOver ? 'bg-error' : 'bg-text-primary'
          }`}
          style={{ width: `${Math.min(1, elapsedMs / durationMs) * 100}%` }}
        />
      </div>
      {isOver ? (
        <span className="text-error text-xs font-medium tabular-nums">
          +{formatDuration(overtimeMs)} 초과
        </span>
      ) : (
        <span className="text-text-secondary text-xs tabular-nums">
          {formatDuration(elapsedMs)} / {durationMinutes}분
        </span>
      )}
    </div>
  );
}

/**
 * 브레이크 타임 경과 타이머. 마운트 시점(= 이 클라이언트가 브레이크를 인지한 순간)부터
 * 로컬로 센다 — 서버가 브레이크 시작 시각을 주지 않으므로 클라이언트 간 오차는 허용한다.
 */
export function BreakTimer() {
  const [since] = useState(() => Date.now());
  const now = useNowTick();

  return (
    <span className="text-text-secondary text-xs tabular-nums">{formatDuration(now - since)}</span>
  );
}
