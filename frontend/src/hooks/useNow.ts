import { useEffect, useState } from 'react';

/**
 * 일정 간격으로 갱신되는 현재 시각(epoch ms).
 *
 * 시간이 흐르면서 바뀌어야 하는 표시(회의 상태 배지, 남은 시간)에 쓴다 — 서버 데이터가
 * 그대로면 리렌더가 없어서, 렌더 중에 Date.now() 를 읽는 것만으로는 화면이 멈춘다.
 */
export function useNow(intervalMs = 30_000): number {
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), intervalMs);
    return () => clearInterval(id);
  }, [intervalMs]);

  return now;
}
