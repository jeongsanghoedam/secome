import { JOIN_WINDOW_MS } from '@/lib/meetingSchedule';

import { useNow } from './useNow';

// 회의 시작 5분 전부터 입장을 허용한다 — 기준값은 lib/meetingSchedule 이 들고,
// 사이드바 상태 배지와 회의 생성 하한이 같은 값을 본다.
export function useCanJoin(startAt: string | undefined) {
  const now = useNow(10_000);

  // 시작 시각을 아직 모르면(로딩·조회 실패) 막아 둔다. 열어 두면 로딩 사이에 버튼을 눌러
  // 아직 입장할 수 없는 회의로 들어가게 된다. minutesLeft 0 이라 안내 배너도 뜨지 않는다.
  if (!startAt) return { canJoin: false, minutesLeft: 0 };

  const start = new Date(startAt).getTime();
  const diff = start - now;
  const minutesLeft = Math.ceil(diff / 60_000);
  const canJoin = diff <= JOIN_WINDOW_MS;

  return { canJoin, minutesLeft };
}
