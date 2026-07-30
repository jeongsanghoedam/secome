import { z } from 'zod';

/**
 * 회의 중 인스턴트 메시지의 와이어 프로토콜.
 *
 * 백엔드는 회의 입장(토큰 발급)까지만 관여하고, 메시지는 LiveKit 데이터 채널로만 오간다.
 * 서버가 로그를 보관하지 않으므로 순서·중복·재동기화를 클라이언트가 스스로 맞춰야 한다.
 * 그래서 메시지 로그를 (streamId, seq) 키의 grow-only set 으로 다룬다 — 같은 메시지를
 * 몇 번 받아도 결과가 같으므로, 백필과 라이브 수신을 구분 없이 합칠 수 있다.
 */

export const CHAT_TOPIC = 'secome.chat';
export const CHAT_SYNC_TOPIC = 'secome.chat.sync';

/** 한 번에 보낼 수 있는 본문 길이 */
export const MAX_BODY_LENGTH = 2000;
/** 메모리에 유지하는 최대 항목 수 (넘으면 오래된 것부터 버린다) */
export const MAX_LOG_SIZE = 500;
/** 백필로 넘겨주는 최대 메시지 수 */
export const MAX_BACKFILL_SIZE = 200;
/** 동기화 응답을 기다리는 시간 */
export const SYNC_TIMEOUT_MS = 2000;
/** 연속 전송 최소 간격 */
export const SEND_INTERVAL_MS = 150;

/**
 * 접속 1회를 식별하는 난수. identity(memberId) 는 새로고침·재접속 후에도 같으므로,
 * seq 만으로 id 를 만들면 이전 접속의 메시지와 id 가 겹쳐서 중복으로 버려진다.
 * nonce 로 접속마다 seq 공간을 새로 열어 그 충돌을 없앤다.
 */
export function createStreamNonce(): string {
  return Math.random().toString(36).slice(2, 10);
}

export function toStreamId(senderId: string, nonce: string): string {
  return `${senderId}#${nonce}`;
}

export function toMessageId(streamId: string, seq: number): string {
  return `${streamId}:${seq}`;
}

/**
 * 메시지 1건. 발신자(identity)는 페이로드에 담지 않는다 —
 * LiveKit 이 스트림과 함께 넘겨주는 participantInfo.identity 만 신뢰한다.
 */
export const chatPayloadSchema = z.object({
  nonce: z.string().min(1).max(32),
  seq: z.number().int().nonnegative(),
  body: z.string().min(1).max(MAX_BODY_LENGTH),
  sentAt: z.number().int().positive(),
});
export type ChatPayload = z.infer<typeof chatPayloadSchema>;

/** 백필로 중계되는 메시지는 제3자가 쓴 것이므로 발신자를 페이로드에 담아야 한다. */
const relayedMessageSchema = chatPayloadSchema.extend({
  senderId: z.string().min(1).max(64),
});
export type RelayedMessage = z.infer<typeof relayedMessageSchema>;

/**
 * 동기화 요청: "내가 가진 스트림별 마지막 seq" 를 넘긴다.
 * 빈 워터마크 = 전체 백필(첫 입장), 값이 있으면 = 그보다 새로운 것만(재연결 델타).
 */
const syncRequestSchema = z.object({
  kind: z.literal('request'),
  watermarks: z.record(z.string(), z.number().int().nonnegative()),
});

/**
 * 동기화 응답. 중계자가 로그를 위조할 수 있다는 점은 서버 없는 백필의 구조적 한계다 —
 * 회의 참가자는 이미 같은 방에 초대된 사람들이라 이 수준의 신뢰를 전제한다.
 */
const syncResponseSchema = z.object({
  kind: z.literal('response'),
  messages: z.array(relayedMessageSchema).max(MAX_BACKFILL_SIZE),
});

export const syncPacketSchema = z.discriminatedUnion('kind', [
  syncRequestSchema,
  syncResponseSchema,
]);
export type SyncPacket = z.infer<typeof syncPacketSchema>;

/** JSON 파싱과 스키마 검증을 한 번에 — 깨진 패킷은 조용히 버린다. */
export function decodePacket<T extends z.ZodType>(schema: T, raw: string): z.infer<T> | null {
  try {
    const parsed = schema.safeParse(JSON.parse(raw));
    return parsed.success ? parsed.data : null;
  } catch {
    return null;
  }
}
