import { useEffect, useState } from 'react';

// 회의 시작 5분 전부터 입장을 허용한다.
export function useCanJoin(startAt: string | undefined) {
  const [now, setNow] = useState(Date.now());

  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 10_000);
    return () => clearInterval(id);
  }, []);

  if (!startAt) return { canJoin: true, minutesLeft: 0 };

  const start = new Date(startAt).getTime();
  const diff = start - now;
  const minutesLeft = Math.ceil(diff / 60_000);
  const canJoin = diff <= 5 * 60_000;

  return { canJoin, minutesLeft };
}
