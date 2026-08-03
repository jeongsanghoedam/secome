import { z } from 'zod';

/**
 * 세션 시작/종료의 실시간 전파.
 *
 * 채팅과 달리 페이로드는 권위가 아니다 — 신호를 받은 클라이언트는 내용을 믿지 않고
 * progress 쿼리를 invalidate 해서 서버에서 다시 가져온다. 패킷이 유실돼도
 * 폴링(refetchInterval)과 재연결 시 invalidate 가 따라잡는다.
 */
export const SESSION_SYNC_TOPIC = 'secome.session';

export const sessionSignalSchema = z.object({
  kind: z.enum(['started', 'ended']),
  sessionId: z.number().int().positive(),
});
export type SessionSignal = z.infer<typeof sessionSignalSchema>;
