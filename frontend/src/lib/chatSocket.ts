import { Client, type StompSubscription } from '@stomp/stompjs';

import { getMemberIdFromToken } from '@/hooks/useMember';
import { API_BASE_PATH, requestReissue } from '@/lib/api';
import { isAccessTokenExpiring, readAccessTokenCookie } from '@/lib/auth';
import { useChatStore, type ChatMessage } from '@/store/useChatStore';

export const MAX_CONTENT_LENGTH = 2000;

/**
 * 로컬 `next dev` 의 rewrite 는 WebSocket 업그레이드를 프록시하지 못한다.
 * NEXT_PUBLIC_BACKEND_URL 이 있으면(로컬 개발) 백엔드로 직접 붙고,
 * 없으면(배포) Caddy 가 /api/ws 를 그대로 프록시하므로 같은 호스트를 쓴다.
 */
function resolveWsUrl(): string {
  const direct = process.env.NEXT_PUBLIC_BACKEND_URL;
  if (direct) return `${direct.replace(/^http/, 'ws')}/api/ws`;

  const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
  return `${scheme}://${window.location.host}${API_BASE_PATH}/api/ws`;
}

let client: Client | null = null;
/** roomId → 살아 있는 구독. 소켓이 끊기면 전부 무효라 (재)연결 시마다 비운다. */
const subscriptions = new Map<number, StompSubscription>();
/** CONNECTED 전에 ERROR 프레임 = 인증 문제. 다음 시도에서 쿠키가 멀쩡해 보여도 리이슈한다. */
let forceReissue = false;

export function startChatSocket(): void {
  if (client) return;

  const stompClient = new Client({
    brokerURL: resolveWsUrl(),
    reconnectDelay: 3000,

    // 매 (재)연결 시도마다 최신 토큰을 CONNECT 헤더에 싣는다.
    // AT 쿠키의 Max-Age = AT 수명이라, 쿠키가 없다 = 만료됐다.
    beforeConnect: async () => {
      let token = readAccessTokenCookie();
      if (!token || isAccessTokenExpiring(token) || forceReissue) {
        forceReissue = false;
        // api.ts 의 single-flight 리이슈를 그대로 쓴다 — RT 는 회전하므로
        // REST 쪽과 동시에 따로 리이슈하면 멀쩡한 세션이 로그아웃된다.
        if (await requestReissue()) token = readAccessTokenCookie();
      }
      if (!token) {
        // RT 까지 죽었다 — 재시도해도 소용없다. 재로그인은 REST 401 경로가 이끈다.
        void stompClient.deactivate();
        useChatStore.getState().setConnection('idle');
        return;
      }
      stompClient.connectHeaders = { Authorization: `Bearer ${token}` };
    },

    onConnect: () => {
      if (client !== stompClient) return; // stop() 이후 뒤늦게 도착한 이벤트
      subscriptions.clear();
      useChatStore.getState().setConnection('connected');
    },

    onWebSocketClose: () => {
      if (client !== stompClient) return;
      subscriptions.clear();
      const { connection, setConnection } = useChatStore.getState();
      if (connection === 'connected') setConnection('reconnecting');
    },

    onStompError: () => {
      // CONNECTED 후의 ERROR 는 목적지/권한 문제 — 이어지는 소켓 종료가 재연결을 이끌고,
      // 재연결 파이프라인이 서버 방 목록을 다시 받아 구독을 바로잡는다.
      if (!stompClient.connected) forceReissue = true;
    },
  });

  client = stompClient;
  useChatStore.getState().setConnection('connecting');
  stompClient.activate();
}

export function stopChatSocket(): void {
  const current = client;
  client = null;
  subscriptions.clear();
  useChatStore.getState().setConnection('idle');
  void current?.deactivate();
}

/**
 * 구독 목록을 서버가 준 방 목록과 일치시킨다 (diff 구독).
 * 비멤버 방 SUBSCRIBE 는 연결을 통째로 죽이므로, 호출부는 항상
 * 방금 조회한 서버 목록만 넘겨야 한다.
 */
export function setChatSubscriptions(roomIds: number[]): void {
  if (!client?.connected) return;

  const wanted = new Set(roomIds);
  for (const [roomId, subscription] of subscriptions) {
    if (wanted.has(roomId)) continue;
    subscription.unsubscribe();
    subscriptions.delete(roomId);
  }

  for (const roomId of roomIds) {
    if (subscriptions.has(roomId)) continue;
    subscriptions.set(
      roomId,
      client.subscribe(`/topic/chatrooms/${roomId}`, (frame) => {
        useChatStore
          .getState()
          .receive(JSON.parse(frame.body) as ChatMessage, getMemberIdFromToken());
      }),
    );
  }
}

/** 전송 성공 여부만 돌려준다. 서버는 잘못된 메시지를 조용히 버리므로 여기서 먼저 거른다. */
export function sendChatMessage(roomId: number, content: string): boolean {
  const body = content.trim();
  if (!client?.connected || !body || body.length > MAX_CONTENT_LENGTH) return false;

  client.publish({
    destination: `/app/chatrooms/${roomId}`,
    body: JSON.stringify({ content: body }),
  });
  return true;
}
