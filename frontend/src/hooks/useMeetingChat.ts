'use client';

import { RemoteParticipant, Room, RoomEvent, type TextStreamHandler } from 'livekit-client';
import { useCallback, useEffect, useRef, useState } from 'react';

import {
  CHAT_SYNC_TOPIC,
  CHAT_TOPIC,
  ChatPayload,
  MAX_BACKFILL_SIZE,
  MAX_BODY_LENGTH,
  RelayedMessage,
  SEND_INTERVAL_MS,
  SYNC_TIMEOUT_MS,
  chatPayloadSchema,
  createStreamNonce,
  decodePacket,
  syncPacketSchema,
  toMessageId,
  toStreamId,
} from '@/lib/meetingChatProtocol';
import { ChatEntry, selectBackfill, useMeetingChatStore } from '@/store/useMeetingChatStore';

export type SendResult = 'sent' | 'throttled' | 'failed';

/** 발신자는 LiveKit 이 알려준 identity 만 쓴다 (페이로드의 주장은 신뢰하지 않는다). */
function toEntry(senderId: string, payload: ChatPayload): ChatEntry {
  const streamId = toStreamId(senderId, payload.nonce);
  return {
    kind: 'chat',
    id: toMessageId(streamId, payload.seq),
    streamId,
    senderId,
    seq: payload.seq,
    body: payload.body,
    sentAt: payload.sentAt,
  };
}

function toRelayed(entry: ChatEntry): RelayedMessage {
  const [, nonce = ''] = entry.streamId.split('#');
  return {
    senderId: entry.senderId,
    nonce,
    seq: entry.seq,
    body: entry.body,
    sentAt: entry.sentAt,
  };
}

/** 로그를 가장 많이 갖고 있을 가능성이 높은 순서 — 먼저 들어온 사람부터. */
function pickDonors(room: Room): RemoteParticipant[] {
  return Array.from(room.remoteParticipants.values()).sort(
    (a, b) =>
      (a.joinedAt?.getTime() ?? 0) - (b.joinedAt?.getTime() ?? 0) ||
      a.identity.localeCompare(b.identity),
  );
}

/**
 * 회의 중 인스턴트 메시지. 입장 이후의 모든 처리는 LiveKit 데이터 채널 위에서만 일어나고
 * 백엔드는 관여하지 않는다.
 *
 * 접속 시점 이전 대화는 서버가 아니라 **먼저 접속해 있던 참가자**에게서 받아온다.
 * 내가 가진 스트림별 워터마크를 넘기면 상대가 그보다 새로운 것만 골라 보내주므로,
 * 첫 입장(워터마크 없음)과 재연결 후 델타 수신이 같은 경로로 처리된다.
 */
export function useMeetingChat(room: Room | null, connected: boolean, meetingId: string) {
  const enterRoom = useMeetingChatStore((state) => state.enterRoom);
  const receive = useMeetingChatStore((state) => state.receive);
  const receiveMany = useMeetingChatStore((state) => state.receiveMany);
  const addSystem = useMeetingChatStore((state) => state.addSystem);

  // 이 접속에서 발행하는 메시지의 seq 공간
  const nonceRef = useRef(createStreamNonce());
  const seqRef = useRef(0);
  const lastSentAtRef = useRef(0);
  // 응답을 기다리는 동기화 요청 (한 번에 하나)
  const pendingSyncRef = useRef<{ donor: string; settle: (received: boolean) => void } | null>(
    null,
  );

  const [canChat, setCanChat] = useState(false);
  const [isSyncing, setIsSyncing] = useState(false);

  useEffect(() => {
    enterRoom(meetingId);
  }, [meetingId, enterRoom]);

  // ── 수신: 메시지 · 동기화 패킷 ────────────────────────────────
  useEffect(() => {
    if (!room || !connected) return;

    // 토큰에 데이터 발행 권한이 없으면 입력을 막는다 (LiveKit 은 canPublish 를 상속하므로 보통 허용된다)
    setCanChat(room.localParticipant.permissions?.canPublishData !== false);

    const handleChat: TextStreamHandler = async (reader, info) => {
      try {
        const payload = decodePacket(chatPayloadSchema, await reader.readAll());
        if (payload) receive(toEntry(info.identity, payload), true);
      } catch {
        // 스트림이 중간에 끊긴 경우 — 해당 메시지만 버린다
      }
    };

    const handleSync: TextStreamHandler = async (reader, info) => {
      try {
        const packet = decodePacket(syncPacketSchema, await reader.readAll());
        if (!packet) return;

        if (packet.kind === 'request') {
          // 나에게만 온 요청이다 (요청자가 destinationIdentities 로 지목).
          const { entries } = useMeetingChatStore.getState();
          const messages = selectBackfill(entries, packet.watermarks, MAX_BACKFILL_SIZE).map(
            toRelayed,
          );
          // 줄 게 없어도 응답한다 — 요청자가 타임아웃까지 기다리지 않게.
          await room.localParticipant.sendText(JSON.stringify({ kind: 'response', messages }), {
            topic: CHAT_SYNC_TOPIC,
            destinationIdentities: [info.identity],
          });
          return;
        }

        // 내가 지목한 상대의 응답만 받는다
        const pending = pendingSyncRef.current;
        if (!pending || pending.donor !== info.identity) return;
        receiveMany(packet.messages.map((message) => toEntry(message.senderId, message)));
        pending.settle(true);
      } catch {
        // 응답을 못 읽었으면 타임아웃이 다음 후보로 넘긴다
      }
    };

    room.registerTextStreamHandler(CHAT_TOPIC, handleChat);
    room.registerTextStreamHandler(CHAT_SYNC_TOPIC, handleSync);

    return () => {
      room.unregisterTextStreamHandler(CHAT_TOPIC);
      room.unregisterTextStreamHandler(CHAT_SYNC_TOPIC);
    };
  }, [room, connected, receive, receiveMany]);

  // ── 입·퇴장 안내 (로컬 생성, 전송하지 않는다) ────────────────
  useEffect(() => {
    if (!room || !connected) return;

    const onJoin = (participant: RemoteParticipant) => addSystem(participant.identity, 'join');
    const onLeave = (participant: RemoteParticipant) => addSystem(participant.identity, 'leave');

    room.on(RoomEvent.ParticipantConnected, onJoin);
    room.on(RoomEvent.ParticipantDisconnected, onLeave);
    return () => {
      room.off(RoomEvent.ParticipantConnected, onJoin);
      room.off(RoomEvent.ParticipantDisconnected, onLeave);
    };
  }, [room, connected, addSystem]);

  // ── 동기화: 접속 직후 + 재연결 직후 ──────────────────────────
  useEffect(() => {
    if (!room || !connected) return;
    let cancelled = false;

    const requestFrom = (donor: string) =>
      new Promise<boolean>((resolve) => {
        const timer = setTimeout(() => {
          pendingSyncRef.current = null;
          resolve(false);
        }, SYNC_TIMEOUT_MS);

        const settle = (received: boolean) => {
          clearTimeout(timer);
          pendingSyncRef.current = null;
          resolve(received);
        };
        pendingSyncRef.current = { donor, settle };

        const request = {
          kind: 'request' as const,
          watermarks: useMeetingChatStore.getState().watermarks,
        };
        room.localParticipant
          .sendText(JSON.stringify(request), {
            topic: CHAT_SYNC_TOPIC,
            destinationIdentities: [donor],
          })
          .catch(() => settle(false));
      });

    const sync = async () => {
      const donors = pickDonors(room);
      if (!donors.length) return;

      setIsSyncing(true);
      for (const donor of donors) {
        if (cancelled) break;
        // 한 명이 응답하면 끝. 무응답이면 다음 후보로 넘어간다.
        if (await requestFrom(donor.identity)) break;
      }
      if (!cancelled) setIsSyncing(false);
    };

    void sync();
    const onReconnected = () => void sync();
    room.on(RoomEvent.Reconnected, onReconnected);

    return () => {
      cancelled = true;
      pendingSyncRef.current?.settle(false);
      room.off(RoomEvent.Reconnected, onReconnected);
    };
  }, [room, connected]);

  const send = useCallback(
    async (body: string): Promise<SendResult> => {
      const trimmed = body.trim().slice(0, MAX_BODY_LENGTH);
      if (!room || !connected || !trimmed) return 'failed';

      const now = Date.now();
      if (now - lastSentAtRef.current < SEND_INTERVAL_MS) return 'throttled';
      lastSentAtRef.current = now;

      const senderId = room.localParticipant.identity;
      const nonce = nonceRef.current;
      const seq = seqRef.current;
      seqRef.current += 1;

      const payload: ChatPayload = { nonce, seq, body: trimmed, sentAt: now };
      // LiveKit 은 자기가 보낸 데이터를 되돌려주지 않으므로 로컬에 먼저 넣는다.
      receive(toEntry(senderId, payload), false);

      try {
        await room.localParticipant.sendText(JSON.stringify(payload), { topic: CHAT_TOPIC });
        return 'sent';
      } catch {
        // 로컬 로그에는 남는다. 이후 들어오는 참가자에게는 백필로 전달된다.
        return 'failed';
      }
    },
    [room, connected, receive],
  );

  return { send, canChat, isSyncing };
}
